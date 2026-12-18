# 100cims

Offline, private Android app to track the [100 Cims challenge](https://www.feec.cat/activitats/100-cims/) of the
Federació d'Entitats Excursionistes de Catalunya (FEEC). Interface in Catalan and English.

Unofficial: this app is not made or endorsed by the FEEC, and ascents still have to be validated with them.

- **Mapa**: all 522 summits on a hiking map with relief, footpaths and tracks. Tap a summit to log an ascent.
- **Cims**: search by name or comarca, sort, and filter by climbed, to do and essential.
- **Progrés**: progress towards 100 to 500 summits, by year and by comarca. Export and import.

## Privacy

- The app has no Internet permission, so Android itself stops it from going online. It has no location permission either.
- Ascents live in one JSON file in the app's private storage. Cloud backup is off; direct phone-to-phone transfer is on.
- No analytics, accounts or Google Play Services.

Uninstalling the app deletes the ascents. Use **Progrés > ⋮ > Exporta les ascensions** to keep a copy.

## How progress is counted

Taken from the [FEEC rules](https://www.feec.cat/activitats/100-cims/normativa-i-funcionament/) in force since 1 January 2024:

- Ascents count from 1 July 2006. Climbing a summit again does not count twice.
- The first 100 must come from the 150 essential summits. Other summits climbed before 1 July 2019 count too.
- After that, every 100 summits on the list complete another stage, up to 5×100.

Not modelled: whether the FEEC has validated an ascent, the limit of 100 validated summits a year (shown as a note),
and the children's challenge. The logic is in `data/Progress.kt`.

## Build

Needs JDK 17 or newer, the Android SDK (platform 37.2) and, for the map, Python 3.11 and the
[`pmtiles`](https://github.com/protomaps/go-pmtiles) command line tool.

### Offline map

The two map files (about 150 MB) are over GitHub's file size limit, so build them once before the app:

```bash
python3 -m venv .venv && .venv/bin/pip install -r tools/requirements.txt
.venv/bin/python tools/build_map.py YYYYMMDD
```

Use a recent date from <https://maps.protomaps.com/builds>. Run it again to update the map.

### App

```bash
./gradlew testDebugUnitTest assembleDebug
```

### Summit list

`app/src/main/assets/summits.json` is checked in. `tools/fetch_summits.py` rebuilds it from feec.cat, pausing a
second between requests. Access restrictions are written by hand in `data/Summit.kt`; compare them with the
[FEEC page](https://www.feec.cat/activitats/100-cims/cims-amb-restriccions-dacces/) when updating.

## Sources

| What | Source | Licence |
| --- | --- | --- |
| Map data | [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, via [Protomaps](https://protomaps.com) | ODbL 1.0 |
| Relief | [Terrain Tiles](https://registry.opendata.aws/terrain-tiles/): EU-DEM (Copernicus), SRTM (NASA/USGS), ETOPO1 (NOAA) | [Attribution](https://github.com/tilezen/joerd/blob/master/docs/attribution.md) |
| Summit list | [FEEC](https://www.feec.cat/activitats/100-cims/) | No open licence stated |
| Map engine | [MapLibre Native](https://github.com/maplibre/maplibre-native) | BSD 2-Clause |
| UI and icons | Jetpack Compose, Material 3 Expressive, Material Symbols | Apache 2.0 |
| Fonts | Bricolage Grotesque, Noto Sans | OFL 1.1 |
