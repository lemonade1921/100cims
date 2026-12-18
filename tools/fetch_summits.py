#!/usr/bin/env python3
"""Rebuild app/src/main/assets/summits.json from the public FEEC "100 Cims" pages.

Keeps only factual fields (name, comarca, altitude, coordinates, essential flag).
Photos and the names of people who logged ascents are never stored.
Needs tools/requirements.txt. Takes about 40 minutes: it pauses a second between requests, on purpose.
"""
import html, json, pathlib, re, ssl, sys, time, urllib.parse, urllib.request

import certifi

BASE = "https://www.feec.cat"
LIST = BASE + "/activitats/100-cims/"
AJAX = BASE + "/wp-admin/admin-ajax.php"
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/summits.json"
TLS = ssl.create_default_context(cafile=certifi.where())
EXPECTED, EXPECTED_ESSENTIAL = 522, 150


def get(url, data=None):
    body = urllib.parse.urlencode(data).encode() if data else None
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, body, {"User-Agent": "summit-list-builder/1.0"})
            with urllib.request.urlopen(req, timeout=40, context=TLS) as r:
                return r.read().decode("utf-8")
        except OSError as e:
            if attempt == 3:
                raise
            print("retry", url, e, file=sys.stderr)
            time.sleep(5 * (attempt + 1))


def listing(nonce, query):
    """slug -> (name, altitude, comarca), following the list's pagination."""
    found, page = {}, 1
    while True:
        t = get(AJAX, {"action": "load_100cims", "nonce": nonce, "cat": "", "term": "", "text": "",
                       "cims_query": query, "current_page": page})
        new = 0
        for slug, card in re.findall(r'(?s)<a class="[^"]*item-100cims[^"]*" href="[^"]*/cim/([^/"]+)/"(.*?)</a>', t):
            name = re.search(r"(?s)<h3[^>]*>(.*?)</h3>", card).group(1)
            alt = re.search(r"Altitud:\s*([\d.]+)", card)
            tags = re.findall(r"(?s)<h5[^>]*>(.*?)</h5>", card)
            if slug not in found:
                new += 1
            found[slug] = (html.unescape(name).strip(), alt and int(alt.group(1).replace(".", "")),
                           html.unescape(tags[-1]).strip())
        if not new:
            return found
        page += 1
        time.sleep(1)


def main():
    nonce = re.search(r'ajaxcustom = \{[^}]*"nonce":"([^"]+)"', get(LIST)).group(1)
    everything = listing(nonce, "cims_actius")
    essential = set(listing(nonce, "cims_essencials"))
    print(len(everything), "summits,", len(essential), "essential", flush=True)
    out = []
    for i, (slug, (name, alt, comarca)) in enumerate(sorted(everything.items())):
        page = get(f"{LIST}cim/{urllib.parse.quote(urllib.parse.unquote(slug))}/")
        m = re.search(r"L\.marker\(\[\s*(-?[\d.]+)\s*,\s*(-?[\d.]+)\s*\]", page)
        if not m:
            print("NO COORDINATES", slug, flush=True)
        out.append({"id": urllib.parse.unquote(slug), "name": name, "altitude": alt,
                    "comarques": [c.strip() for c in comarca.split(",") if c.strip()],
                    "lat": float(m.group(1)) if m else None, "lon": float(m.group(2)) if m else None,
                    "essential": slug in essential})
        if i % 50 == 0:
            print(i, flush=True)
        time.sleep(1)
    OUT.write_text("[\n" + ",\n".join(json.dumps(s, ensure_ascii=False) for s in out) + "\n]\n", "utf-8")
    print("wrote", len(out))
    if len(out) != EXPECTED or len(essential) != EXPECTED_ESSENTIAL:
        print("WARNING: counts changed; check the FEEC rules page and update the app's texts")


if __name__ == "__main__":
    main()
