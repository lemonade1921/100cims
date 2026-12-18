#!/usr/bin/env python3
"""Build the two offline map files bundled in the app.

  map.pmtiles      OpenStreetMap vector tiles (Protomaps daily build), z0-14, slimmed
  terrain.pmtiles  Terrarium elevation tiles (AWS Terrain Tiles), z5-11, rounded to 2 m

Needs the `pmtiles` command line tool and tools/requirements.txt:
  python3 tools/build_map.py 20261218      # a date listed on https://maps.protomaps.com/builds
"""
import concurrent.futures as cf
import gzip, io, json, math, pathlib, ssl, subprocess, sys, tempfile, urllib.request

import certifi
import numpy as np
from PIL import Image
from pmtiles.reader import MmapSource, Reader, all_tiles
from pmtiles.tile import Compression, TileType, zxy_to_tileid
from pmtiles.writer import Writer

HERE = pathlib.Path(__file__).resolve().parent
ASSETS = HERE.parent / "app/src/main/assets"
REGION = HERE / "region.geojson"

TLS = ssl.create_default_context(cafile=certifi.where())

# Everything the bundled styles read. Anything else is dropped to save space.
KEEP_LAYERS = {b"earth", b"landcover", b"landuse", b"water", b"roads", b"boundaries", b"places", b"pois"}
KEEP_KEYS = {b"kind", b"kind_detail", b"name", b"name:ca", b"min_zoom", b"population_rank",
             b"elevation", b"ref", b"shield_text"}
KEEP_POIS = {b"peak", b"alpine_hut", b"wilderness_hut", b"shelter", b"viewpoint", b"spring",
             b"drinking_water", b"parking", b"train_station", b"camp_site", b"information"}

KEEP_LANDUSE = {b"forest", b"wood", b"scrub", b"bare_rock", b"grassland", b"residential", b"glacier", b"beach",
                b"sand", b"scree", b"park", b"national_park", b"nature_reserve", b"protected_area"}
DROP_ROADS = {b"sidewalk", b"crossing", b"service", b"corridor"}


def wanted(layer, kind, detail, zoom):
    if layer == b"pois": return kind in KEEP_POIS
    if layer == b"landuse": return kind in KEEP_LANDUSE
    if layer == b"roads": return detail not in DROP_ROADS and (detail != b"track" or zoom >= 13)
    return True


# --- minimal protobuf reading and writing, enough for Mapbox Vector Tiles ---
def varint(b, i):
    r = s = 0
    while True:
        c = b[i]; i += 1
        r |= (c & 127) << s
        if c < 128:
            return r, i
        s += 7


def enc(n):
    out = bytearray()
    while n > 127:
        out.append(n & 127 | 128); n >>= 7
    out.append(n)
    return bytes(out)


def fields(b):
    i = 0
    while i < len(b):
        start = i
        key, i = varint(b, i)
        wire = key & 7
        if wire == 0:
            v, i = varint(b, i)
        elif wire == 2:
            n, i = varint(b, i); v = b[i:i + n]; i += n
        else:
            n = 8 if wire == 1 else 4; v = b[i:i + n]; i += n
        yield key >> 3, v, b[start:i]


def field(num, payload):
    return enc(num << 3 | 2) + enc(len(payload)) + payload


def string_value(v):
    return next((x for n, x, _ in fields(v) if n == 1), None)


def slim_layer(layer, zoom):
    keys, values, feats, rest, name = [], [], [], [], None
    for n, v, raw in fields(layer):
        if n == 1: name = v
        if n == 3: keys.append(v)
        elif n == 4: values.append(v)
        elif n == 2: feats.append(v)
        else: rest.append(raw)
    if name not in KEEP_LAYERS:
        return b""
    nk, nv, out = {}, {}, []
    for f in feats:
        tags, body, kind, detail = [], [], None, None
        for n, v, raw in fields(f):
            if n == 2:
                i, flat = 0, []
                while i < len(v):
                    x, i = varint(v, i); flat.append(x)
                for k, val in zip(flat[::2], flat[1::2]):
                    if keys[k] == b"kind": kind = string_value(values[val])
                    if keys[k] == b"kind_detail": detail = string_value(values[val])
                    if keys[k] in KEEP_KEYS:
                        tags += [nk.setdefault(keys[k], len(nk)), nv.setdefault(values[val], len(nv))]
            elif n != 1:          # feature ids are not used
                body.append(raw)
        if not wanted(name, kind, detail, zoom):
            continue
        out.append(field(2, field(2, b"".join(map(enc, tags))) + b"".join(body)))
    if not out:
        return b""
    return field(3, b"".join(rest) + b"".join(out) + b"".join(field(3, k) for k in nk)
                 + b"".join(field(4, v) for v in nv))


def slim_tile(item):
    (zoom, _, _), data = item
    tile = b"".join(slim_layer(v, zoom) for n, v, _ in fields(gzip.decompress(data)) if n == 3)
    return gzip.compress(tile, 9, mtime=0)


def build_vector(date):
    with tempfile.TemporaryDirectory() as tmp:
        raw = pathlib.Path(tmp) / "raw.pmtiles"
        subprocess.run(["pmtiles", "extract", f"https://build.protomaps.com/{date}.pmtiles", str(raw),
                        f"--region={REGION}", "--maxzoom=14"], check=True, stdout=subprocess.DEVNULL)
        with open(raw, "rb") as f, open(ASSETS / "map.pmtiles", "wb") as o:
            src = MmapSource(f)
            header, meta, w = Reader(src).header(), Reader(src).metadata(), Writer(o)
            tiles = list(all_tiles(src))
            with cf.ProcessPoolExecutor() as pool:
                done = pool.map(slim_tile, tiles, chunksize=64)
                for (zxy, _), data in zip(tiles, done):
                    w.write_tile(zxy_to_tileid(*zxy), data)
            layers = [l for l in meta.get("vector_layers", []) if l["id"].encode() in KEEP_LAYERS]
            w.finalize(header, {"name": "100cims basemap", "type": "baselayer", "vector_layers": layers,
                                "attribution": "© OpenStreetMap contributors (ODbL), Protomaps",
                                "source_build": date})


def bbox():
    pts = json.loads(REGION.read_text())["geometry"]["coordinates"][0]
    xs, ys = zip(*pts)
    return min(xs), min(ys), max(xs), max(ys)


def terrain_tile(zxy):
    url = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/%d/%d/%d.png" % zxy
    for attempt in range(4):
        try:
            data = urllib.request.urlopen(url, timeout=40, context=TLS).read()
            break
        except OSError:
            if attempt == 3: raise
    a = np.asarray(Image.open(io.BytesIO(data)).convert("RGB")).astype(np.float64)
    h = a[..., 0] * 256 + a[..., 1] + a[..., 2] / 256 - 32768
    h = (np.round(np.maximum(h, 0) / 2) * 2 + 32768).astype(np.uint16)
    rgb = np.stack([h >> 8, h & 255, h * 0], -1).astype(np.uint8)
    buf = io.BytesIO()
    Image.fromarray(rgb).save(buf, "PNG", optimize=True)
    return buf.getvalue()


def build_terrain():
    w0, s, e, n = bbox()
    todo = []
    for z in range(5, 12):
        k = 2 ** z
        tx = lambda lon: int((lon + 180) / 360 * k)
        ty = lambda lat: int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * k)
        todo += [(z, x, y) for x in range(tx(w0), tx(e) + 1) for y in range(ty(n), ty(s) + 1)]
    todo.sort(key=lambda t: zxy_to_tileid(*t))
    with open(ASSETS / "terrain.pmtiles", "wb") as o, cf.ThreadPoolExecutor(8) as pool:
        w = Writer(o)
        for zxy, data in zip(todo, pool.map(terrain_tile, todo)):
            w.write_tile(zxy_to_tileid(*zxy), data)
        e7 = lambda v: int(v * 1e7)
        w.finalize({"tile_type": TileType.PNG, "tile_compression": Compression.NONE,
                    "min_lon_e7": e7(w0), "min_lat_e7": e7(s), "max_lon_e7": e7(e), "max_lat_e7": e7(n),
                    "center_zoom": 8, "center_lon_e7": e7(1.7), "center_lat_e7": e7(41.8)},
                   {"name": "100cims terrain", "encoding": "terrarium",
                    "attribution": "Terrain Tiles: EU-DEM (Copernicus), SRTM (NASA/USGS), ETOPO1 (NOAA)"})


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    ASSETS.mkdir(parents=True, exist_ok=True)
    build_terrain()
    build_vector(sys.argv[1])
    for f in ("map.pmtiles", "terrain.pmtiles"):
        print(f, round((ASSETS / f).stat().st_size / 1e6, 1), "MB")
