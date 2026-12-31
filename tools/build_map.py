#!/usr/bin/env python3
"""Build the two offline map files bundled in the app.

  map.pmtiles     OpenStreetMap vector tiles (Protomaps daily build), z0-14. Each zoom keeps only what
                  the style draws there, so phones do not decode data they never show.
  relief.pmtiles  Relief shading drawn in advance from elevation tiles (AWS Terrain Tiles), z4-10 at 512 px.
                  Black and white with transparency: the same images serve the light and the dark map.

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
KEEP_KEYS = {b"kind", b"kind_detail", b"name", b"name:ca", b"elevation", b"ref", b"shield_text"}
KEEP_LANDUSE = {b"forest", b"wood", b"scrub", b"bare_rock", b"grassland", b"residential", b"glacier", b"beach",
                b"sand", b"scree", b"park"}
RESERVES = {b"national_park", b"nature_reserve", b"protected_area"}
DROP_ROADS = {b"sidewalk", b"crossing", b"service", b"corridor"}

# First tile zoom at which map_style.json draws each kind. Keep both files in step.
ROADS_FROM = {b"highway": 6, b"major_road": 8, b"rail": 10, b"minor_road": 11, b"other": 11, b"path": 12}
WATER_LINES_FROM = {b"river": 8, b"canal": 8, b"stream": 12}
POIS_FROM = {b"peak": 12, b"alpine_hut": 12, b"wilderness_hut": 12, b"shelter": 12,
             b"spring": 14, b"drinking_water": 14, b"viewpoint": 14, b"camp_site": 14}
PLACES_FROM = {b"city": 6, b"town": 8, b"village": 10}
NEVER = 99
POINT, LINE = 1, 2


def wanted(layer, kind, detail, geometry, zoom):
    if layer == b"pois": return zoom >= POIS_FROM.get(kind, NEVER)
    if layer == b"landcover": return zoom < 9
    if layer == b"landuse": return kind in KEEP_LANDUSE or (kind in RESERVES and zoom >= 9)
    if layer == b"boundaries": return kind in (b"country", b"region")
    if layer == b"places": return kind == b"locality" and zoom >= PLACES_FROM.get(detail, 12)
    if layer == b"water":
        if geometry == LINE: return zoom >= WATER_LINES_FROM.get(kind, NEVER)
        return geometry != POINT or zoom >= 10
    if layer == b"roads":
        if detail in DROP_ROADS or (detail == b"track" and zoom < 13): return False
        return zoom >= ROADS_FROM.get(kind, NEVER)
    return True


def wanted_key(layer, key, zoom):
    """Road names are only drawn from zoom 14, and their numbers from 11."""
    if layer == b"roads" and key in (b"name", b"name:ca"): return zoom >= 14
    if layer == b"roads" and key in (b"ref", b"shield_text"): return zoom >= 11
    return key in KEEP_KEYS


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
        flat, body, kind, detail, geometry = [], [], None, None, None
        for n, v, raw in fields(f):
            if n == 2:
                i = 0
                while i < len(v):
                    x, i = varint(v, i); flat.append(x)
                for k, val in zip(flat[::2], flat[1::2]):
                    if keys[k] == b"kind": kind = string_value(values[val])
                    if keys[k] == b"kind_detail": detail = string_value(values[val])
            elif n != 1:          # feature ids are not used
                if n == 3: geometry = v
                body.append(raw)
        if not wanted(name, kind, detail, geometry, zoom):
            continue
        tags = []
        for k, val in zip(flat[::2], flat[1::2]):
            if wanted_key(name, keys[k], zoom):
                tags += [nk.setdefault(keys[k], len(nk)), nv.setdefault(values[val], len(nv))]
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


def elevation(zxy):
    """One 256 px Terrarium tile in metres. The sea floor counts as sea level."""
    url = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/%d/%d/%d.png" % zxy
    for attempt in range(4):
        try:
            data = urllib.request.urlopen(url, timeout=40, context=TLS).read()
            break
        except OSError:
            if attempt == 3: raise
    a = np.asarray(Image.open(io.BytesIO(data)).convert("RGB")).astype(np.float32)
    return np.maximum(a[..., 0] * 256 + a[..., 1] + a[..., 2] / 256 - 32768, 0)


LIGHT_FROM, LIGHT_HEIGHT = math.radians(335), math.radians(45)


def shade(h, zoom, top):
    """Shading of an elevation grid whose first row is `top` pixels from the north edge of the world."""
    size = 256 * 2 ** zoom
    rows = (top + np.arange(h.shape[0]) + 0.5) / size
    lat = np.arctan(np.sinh(math.pi * (1 - 2 * rows)))
    metres = (40075016.7 / size * np.cos(lat))[:, None]
    # Smaller scales flatten the mountains, so exaggerate them a little more the further out we are.
    lift = 1.3 * 2 ** ((11 - zoom) * 0.3)
    south, east = np.gradient(h)
    dx, dy = east / metres * lift, -south / metres * lift
    lx, ly = math.sin(LIGHT_FROM) * math.cos(LIGHT_HEIGHT), math.cos(LIGHT_FROM) * math.cos(LIGHT_HEIGHT)
    lz = math.sin(LIGHT_HEIGHT)
    light = (lz - dx * lx - dy * ly) / np.sqrt(1 + dx * dx + dy * dy) / lz - 1  # 0 on flat ground
    alpha = np.where(light < 0, -light * 0.62, light * 0.75).clip(0, 0.62)
    alpha = np.round(alpha * 255 / 6) * 6  # 6-step levels compress far better and look the same
    return np.stack([np.where(light < 0, 0, 255), alpha], -1).astype(np.uint8)


def png(pixels):
    buf = io.BytesIO()
    Image.fromarray(pixels, "LA").save(buf, "PNG", optimize=True)
    return buf.getvalue()


def build_relief():
    w0, s, e, n = bbox()
    out = {}
    for z in range(4, 11):  # a 512 px tile at zoom z is four 256 px elevation tiles at z + 1
        k = 2 ** z
        tx = lambda lon: int((lon + 180) / 360 * k)
        ty = lambda lat: int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * k)
        x0, x1, y0, y1 = tx(w0), tx(e), ty(n), ty(s)
        # One extra elevation tile on every side, so there are no seams at the edges.
        cols, rows = range(2 * x0 - 1, 2 * x1 + 3), range(2 * y0 - 1, 2 * y1 + 3)
        grid = np.zeros((len(rows) * 256, len(cols) * 256), np.float32)
        todo = [(z + 1, x, y) for y in rows for x in cols]
        with cf.ThreadPoolExecutor(16) as pool:
            for (_, x, y), h in zip(todo, pool.map(elevation, todo)):
                r, c = (y - rows[0]) * 256, (x - cols[0]) * 256
                grid[r:r + 256, c:c + 256] = h
        shaded = shade(grid, z + 1, rows[0] * 256)
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                r, c = 256 + (y - y0) * 512, 256 + (x - x0) * 512
                out[zxy_to_tileid(z, x, y)] = png(shaded[r:r + 512, c:c + 512])
    with open(ASSETS / "relief.pmtiles", "wb") as o:
        w = Writer(o)
        for tile_id in sorted(out):
            w.write_tile(tile_id, out[tile_id])
        e7 = lambda v: int(v * 1e7)
        w.finalize({"tile_type": TileType.PNG, "tile_compression": Compression.NONE,
                    "min_lon_e7": e7(w0), "min_lat_e7": e7(s), "max_lon_e7": e7(e), "max_lat_e7": e7(n),
                    "center_zoom": 8, "center_lon_e7": e7(1.7), "center_lat_e7": e7(41.8)},
                   {"name": "100cims relief",
                    "attribution": "Terrain Tiles: EU-DEM (Copernicus), SRTM (NASA/USGS), ETOPO1 (NOAA)"})


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    ASSETS.mkdir(parents=True, exist_ok=True)
    build_relief()
    build_vector(sys.argv[1])
    for f in ("map.pmtiles", "relief.pmtiles"):
        print(f, round((ASSETS / f).stat().st_size / 1e6, 1), "MB")
