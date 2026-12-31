<div align="center">

<img src="docs/icona.svg" width="112" alt="Icona de 100cims">

# 100cims

**Segueix el teu repte dels 100 Cims, sense connexió i sense comptes.**

[![Darrera versió](https://img.shields.io/github/v/release/lemonade1921/100cims?label=versi%C3%B3&color=1F6B4F)](https://github.com/lemonade1921/100cims/releases/latest)
[![Compilació](https://img.shields.io/github/actions/workflow/status/lemonade1921/100cims/build.yml?branch=main&label=compilaci%C3%B3)](https://github.com/lemonade1921/100cims/actions/workflows/build.yml)
![Android 8.0 o posterior](https://img.shields.io/badge/Android-8.0%2B-1F6B4F)
![Sense permís d'Internet](https://img.shields.io/badge/perm%C3%ADs_d'Internet-cap-1F6B4F)

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/lemonade1921/100cims"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Afegeix 100cims a Obtainium" height="56"></a>

o [**baixa l'APK**](https://github.com/lemonade1921/100cims/releases/latest)

</div>

<p align="center">
  <img src="docs/captures/mapa.png" width="19%" alt="Mapa amb tots els cims">
  <img src="docs/captures/mapa-detall.png" width="19%" alt="Mapa de detall amb relleu i camins">
  <img src="docs/captures/cims.png" width="19%" alt="Llista de cims">
  <img src="docs/captures/progres.png" width="19%" alt="Progrés del repte">
  <img src="docs/captures/ajustos-fosc.png" width="19%" alt="Ajustos amb el tema fosc">
</p>

100cims és una aplicació d'Android per portar el compte del [repte dels 100 Cims](https://www.feec.cat/activitats/100-cims/)
de la Federació d'Entitats Excursionistes de Catalunya (FEEC).

> [!NOTE]
> Aplicació no oficial: la FEEC no l'ha feta ni l'avala. Les ascensions s'han de continuar validant a la FEEC.

## Funcions

- **Mapa.** Els 522 cims del llistat en un mapa excursionista amb relleu, camins i pistes. Toca un cim per registrar-hi
  una ascensió.
- **Cims.** Cerca per nom o comarca, ordena la llista i filtra els cims fets, pendents i essencials.
- **Progrés.** El camí dels 100 als 500 cims, amb les ascensions per any i per comarca.
- **Còpia de seguretat.** Exporta i importa les ascensions, o tria una carpeta perquè s'hi desi una còpia cada vegada
  que canviïn.
- **Aparença.** Tema clar o fosc, fons negre per a pantalles OLED i colors del fons de pantalla (Android 12 o posterior).

## Instal·lació

**Amb [Obtainium](https://github.com/ImranR98/Obtainium) (recomanat).** Des del telèfon, toca el botó *Obtainium* de
dalt. També pots afegir-hi `https://github.com/lemonade1921/100cims` a mà. Obtainium instal·la la darrera versió i
t'avisa quan n'hi ha una de nova.

**A mà.** Baixa l'APK de la [darrera versió](https://github.com/lemonade1921/100cims/releases/latest), obre'l i permet
la instal·lació d'aplicacions desconegudes si Android t'ho demana.

## Privadesa

- L'aplicació no té permís d'Internet: és el mateix Android qui li impedeix connectar-se. Tampoc no té permís d'ubicació.
- No hi ha comptes, anuncis ni estadístiques d'ús, i no necessita els serveis de Google Play.
- Les ascensions es desen només al dispositiu, i a la carpeta que triïs si actives la còpia automàtica.

Si desinstal·les l'aplicació, se n'esborren les ascensions. Abans, fes-ne una còpia a **Ajustos › Còpia de seguretat**.

## Com es compta el progrés

Segons la [normativa de la FEEC](https://www.feec.cat/activitats/100-cims/normativa-i-funcionament/) vigent des de l'1 de
gener de 2024:

- Compten les ascensions fetes a partir de l'1 de juliol de 2006. Repetir un cim no suma.
- Els primers 100 han de ser dels 150 cims essencials. També hi compten els altres cims fets abans de l'1 de juliol de 2019.
- Després, cada 100 cims del llistat completen una etapa més, fins a 5×100.

L'aplicació no sap si la FEEC ha validat una ascensió, i no inclou el repte infantil. El límit de 100 cims validats per
any hi surt només com a avís.

## Desenvolupament

Feta amb Kotlin, Jetpack Compose (Material 3 Expressive) i MapLibre Native. Calen el JDK 17 o posterior, l'SDK d'Android
(plataforma 37.2) i, per generar el mapa, Python 3.11 i l'eina [`pmtiles`](https://github.com/protomaps/go-pmtiles).

1. Genera el mapa una vegada. Els fitxers superen el límit de GitHub i per això no són al repositori. Fes servir una data
   recent de <https://maps.protomaps.com/builds>.

   ```bash
   python3 -m venv .venv && .venv/bin/pip install -r tools/requirements.txt
   .venv/bin/python tools/build_map.py AAAAMMDD
   ```

2. Passa les proves i compila l'aplicació.

   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

<details>
<summary><b>Publicar una versió</b></summary>

GitHub Actions compila cada canvi. Quan arriba a `main` una `versionName` nova, publica la versió amb l'APK signat i les
notes de `.github/notes/vX.Y.Z.md`. Cal augmentar també `versionCode`.

La clau de signatura no és al repositori. El flux la llegeix de dos secrets:

| Secret | Contingut |
| --- | --- |
| `KEYSTORE_BASE64` | El fitxer de la clau, codificat en base64. L'àlies ha de ser `100cims`. |
| `KEYSTORE_PASSWORD` | La contrasenya de la clau. |

Les captures d'aquesta pàgina es renoven amb el flux *Captures de pantalla*.

</details>

<details>
<summary><b>Actualitzar el llistat de cims</b></summary>

`tools/fetch_summits.py` torna a generar `app/src/main/assets/summits.json` a partir de feec.cat. Les restriccions d'accés
s'escriuen a mà a `data/Summit.kt`: compara-les amb la
[pàgina de la FEEC](https://www.feec.cat/activitats/100-cims/cims-amb-restriccions-dacces/).

</details>

## Fonts i llicències

| Què | Font | Llicència |
| --- | --- | --- |
| Mapa | Col·laboradors d'[OpenStreetMap](https://www.openstreetmap.org/copyright), via [Protomaps](https://protomaps.com) | ODbL 1.0 |
| Relleu | [Terrain Tiles](https://registry.opendata.aws/terrain-tiles/): EU-DEM (Copernicus), SRTM (NASA/USGS), ETOPO1 (NOAA) | [Atribució](https://github.com/tilezen/joerd/blob/master/docs/attribution.md) |
| Llistat de cims | [FEEC](https://www.feec.cat/activitats/100-cims/) | Sense llicència oberta declarada |
| Motor del mapa | [MapLibre Native](https://github.com/maplibre/maplibre-native) | BSD 2-Clause |
| Interfície i icones | Jetpack Compose, Material 3 Expressive, Material Symbols | Apache 2.0 |
| Lletres | Bricolage Grotesque, Noto Sans | OFL 1.1 |
