"""Download a small out-of-distribution test set from Wikimedia Commons categories."""
import json, os, sys, time, urllib.parse, urllib.request

OUT = sys.argv[1]
UA = {"User-Agent": "EcoLensEval/1.0 (research evaluation script)"}
PER_CAT = int(os.getenv("PER_CAT", "12"))
CATS = json.loads(os.environ["CATS_JSON"])

def api(params):
    q = urllib.parse.urlencode({**params, "format": "json"})
    req = urllib.request.Request("https://commons.wikimedia.org/w/api.php?" + q, headers=UA)
    return json.load(urllib.request.urlopen(req, timeout=30))

manifest = []
for label, cats in CATS.items():
    os.makedirs(os.path.join(OUT, label), exist_ok=True)
    for cat in cats:
        data = api({"action": "query", "generator": "categorymembers", "gcmtitle": "Category:" + cat,
                    "gcmtype": "file", "gcmlimit": 40, "prop": "imageinfo", "iiprop": "url|mime",
                    "iiurlwidth": 500})
        pages = sorted(data.get("query", {}).get("pages", {}).values(), key=lambda p: p["title"])
        n = 0
        for p in pages:
            info = (p.get("imageinfo") or [{}])[0]
            if info.get("mime") != "image/jpeg" or "thumburl" not in info:
                continue
            name = f"{cat.replace(' ', '_')}_{n}.jpg"
            path = os.path.join(OUT, label, name)
            try:
                req = urllib.request.Request(info["thumburl"], headers=UA)
                with urllib.request.urlopen(req, timeout=30) as r, open(path, "wb") as f:
                    f.write(r.read())
            except Exception as e:
                print("skip", p["title"], e); continue
            manifest.append({"label": label, "category": cat, "file": name, "source": info.get("descriptionurl")})
            n += 1
            time.sleep(1.0)
            if n >= PER_CAT:
                break
        print(label, cat, n)
json.dump(manifest, open(os.path.join(OUT, "manifest.json"), "w"), indent=1)
