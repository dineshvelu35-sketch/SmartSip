#!/usr/bin/env python3
"""
fetch_datasets.py
=================
Downloads the two open datasets SmartSip builds content from and saves them, compressed and
normalised, under content_src/datasets/. Run by .github/workflows/fetch-datasets.yml (the build
sandbox has no internet); stdlib only.

  - Open Trivia DB (https://opentdb.com, CC BY-SA 4.0): every verified question in the
    general-knowledge categories listed in OPENTDB_CATEGORIES.
  - Wikidata (https://www.wikidata.org, CC0): rows from the SPARQL queries in QUERIES, then the
    English, Tamil, Telugu and Hindi labels of every entity they mention.

scripts/build_content.py turns these raw files into app content; nothing here writes app assets.
"""
from __future__ import annotations

import base64
import gzip
import json
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "content_src" / "datasets"
UA = "SmartSipContentBuilder/1.0 (https://github.com/dineshvelu35-sketch/SmartSip)"
LANGS = ("en", "ta", "te", "hi")


def get_json(url: str, data: bytes | None = None, retries: int = 4) -> dict:
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, data=data, headers={"User-Agent": UA, "Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=120) as r:
                return json.loads(r.read().decode("utf-8"))
        except Exception as e:  # network hiccup or WDQS throttling: back off and retry
            print(f"  retry {attempt + 1} for {url[:90]}: {e}", flush=True)
            time.sleep(10 * (attempt + 1))
    raise RuntimeError(f"giving up on {url[:120]}")


def save(name: str, payload) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    with gzip.open(OUT / f"{name}.json.gz", "wt", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))


# ---------------------------------------------------------------- Open Trivia DB
OPENTDB_CATEGORIES = {
    9: "General Knowledge", 17: "Science & Nature", 18: "Science: Computers", 19: "Science: Mathematics",
    20: "Mythology", 21: "Sports", 22: "Geography", 23: "History", 24: "Politics", 25: "Art",
    27: "Animals", 28: "Vehicles", 30: "Science: Gadgets",
}


def fetch_opentdb() -> None:
    b64 = lambda s: base64.b64decode(s).decode("utf-8")
    questions = []
    for cat, name in OPENTDB_CATEGORIES.items():
        token = get_json("https://opentdb.com/api_token.php?command=request")["token"]
        got = 0
        while True:
            time.sleep(5.5)  # the API allows one request per 5 seconds per IP
            res = get_json(f"https://opentdb.com/api.php?amount=50&category={cat}&encode=base64&token={token}")
            code = res.get("response_code")
            if code == 5:
                time.sleep(6)
                continue
            if code != 0:
                break  # 4 = token has seen every question in this category
            for q in res["results"]:
                questions.append({
                    "category": name, "type": b64(q["type"]), "difficulty": b64(q["difficulty"]),
                    "question": b64(q["question"]), "correct": b64(q["correct_answer"]),
                    "incorrect": [b64(x) for x in q["incorrect_answers"]],
                })
                got += 1
            if len(res["results"]) < 50:
                break
        print(f"OpenTDB {name}: {got}", flush=True)
    save("opentdb", {"source": "Open Trivia DB, https://opentdb.com, CC BY-SA 4.0",
                     "fetched": time.strftime("%Y-%m-%d"), "questions": questions})
    print(f"OpenTDB total: {len(questions)}", flush=True)


# ---------------------------------------------------------------- Wikidata
# Each query returns ?item, ?sl (sitelink count, used as a notability signal) and value
# columns. Entity values come back as URIs; their labels are fetched afterwards. Dates are
# restricted to at least year precision so a "16th century" value is never shown as a year.
YEAR = lambda var, prop: (f"?item p:{prop}/psv:{prop} [wikibase:timeValue ?{var}_t; wikibase:timePrecision ?{var}_p]. "
                          f"FILTER(?{var}_p >= 9) BIND(YEAR(?{var}_t) AS ?{var})")
SOVEREIGN = "?item wdt:P31 wd:Q3624078; wikibase:sitelinks ?sl. FILTER NOT EXISTS { ?item wdt:P576 [] }"

QUERIES = {
    "country_capital": f"SELECT ?item ?sl ?capital WHERE {{ {SOVEREIGN} ?item wdt:P36 ?capital. }}",
    "country_currency": f"SELECT ?item ?sl ?currency WHERE {{ {SOVEREIGN} ?item wdt:P38 ?currency. }}",
    "country_continent": f"SELECT ?item ?sl ?continent WHERE {{ {SOVEREIGN} ?item wdt:P30 ?continent. }}",
    "country_calling_code": f"SELECT ?item ?sl ?code WHERE {{ {SOVEREIGN} ?item wdt:P474 ?code. }}",
    "country_highest_point": f"SELECT ?item ?sl ?peak WHERE {{ {SOVEREIGN} ?item wdt:P610 ?peak. }}",
    "indian_state_capital": "SELECT ?item ?sl ?capital WHERE { VALUES ?t { wd:Q131541 wd:Q467745 } ?item wdt:P31 ?t; wdt:P36 ?capital; wikibase:sitelinks ?sl. }",
    "india_district_state": "SELECT ?item ?sl ?state WHERE { ?item wdt:P31 wd:Q1149652; wdt:P131 ?state; wikibase:sitelinks ?sl. VALUES ?t { wd:Q131541 wd:Q467745 } ?state wdt:P31 ?t. FILTER NOT EXISTS { ?item wdt:P576 [] } }",
    "india_national_park": "SELECT ?item ?sl ?state WHERE { ?item wdt:P31 wd:Q46169; wdt:P17 wd:Q668; wdt:P131 ?state; wikibase:sitelinks ?sl. VALUES ?t { wd:Q131541 wd:Q467745 } ?state wdt:P31 ?t. }",
    "city_country": "SELECT ?item ?sl ?country WHERE { ?item wdt:P31 wd:Q515; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 40) }",
    "river_length": "SELECT ?item ?sl ?metres WHERE { ?item wdt:P31 wd:Q4022; wikibase:sitelinks ?sl; p:P2043/psn:P2043/wikibase:quantityAmount ?metres. FILTER(?sl >= 15) }",
    "river_mouth": "SELECT ?item ?sl ?mouth WHERE { ?item wdt:P31 wd:Q4022; wdt:P403 ?mouth; wikibase:sitelinks ?sl. FILTER(?sl >= 15) }",
    "mountain_elevation": "SELECT ?item ?sl ?metres ?country WHERE { VALUES ?t { wd:Q8502 wd:Q8072 } ?item wdt:P31 ?t; wikibase:sitelinks ?sl; p:P2044/psn:P2044/wikibase:quantityAmount ?metres. OPTIONAL { ?item wdt:P17 ?country } FILTER(?sl >= 10) }",
    "lake_country": "SELECT ?item ?sl ?country WHERE { ?item wdt:P31 wd:Q23397; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 15) }",
    "island_area": "SELECT ?item ?sl ?km2 ?country WHERE { ?item wdt:P31 wd:Q23442; wikibase:sitelinks ?sl; p:P2046/psn:P2046/wikibase:quantityAmount ?m2. BIND(?m2 / 1000000 AS ?km2) OPTIONAL { ?item wdt:P17 ?country } FILTER(?sl >= 25) }",
    "element_symbol": "SELECT ?item ?sl ?number ?symbol WHERE { ?item wdt:P31 wd:Q11344; wdt:P1086 ?number; wdt:P246 ?symbol; wikibase:sitelinks ?sl. }",
    "element_discovery": f"SELECT ?item ?sl ?year ?by WHERE {{ ?item wdt:P31 wd:Q11344; wikibase:sitelinks ?sl. {YEAR('year', 'P575')} OPTIONAL {{ ?item wdt:P61 ?by }} }}",
    "compound_formula": "SELECT ?item ?sl ?formula WHERE { ?item wdt:P31 wd:Q11173; wdt:P274 ?formula; wikibase:sitelinks ?sl. FILTER(?sl >= 25) }",
    "nobel_laureate": "SELECT ?item ?sl ?prize ?year WHERE { VALUES ?prize { wd:Q38104 wd:Q44585 wd:Q80061 wd:Q37922 wd:Q35637 wd:Q47170 } ?item wdt:P31 wd:Q5; p:P166 ?st; wikibase:sitelinks ?sl. ?st ps:P166 ?prize; pq:P585 ?t. BIND(YEAR(?t) AS ?year) }",
    "book_author": f"SELECT ?item ?sl ?author ?year WHERE {{ ?item wdt:P31 wd:Q7725634; wdt:P50 ?author; wikibase:sitelinks ?sl. FILTER(?sl >= 15) OPTIONAL {{ {YEAR('year', 'P577')} }} }}",
    "painting_artist": "SELECT ?item ?sl ?artist WHERE { ?item wdt:P31 wd:Q3305213; wdt:P170 ?artist; wikibase:sitelinks ?sl. FILTER(?sl >= 10) }",
    "unesco_site": "SELECT ?item ?sl ?country ?year WHERE { ?item p:P1435 ?st; wdt:P17 ?country; wikibase:sitelinks ?sl. ?st ps:P1435 wd:Q9259; pq:P580 ?t. BIND(YEAR(?t) AS ?year) }",
    # Split by notability so neither half hits the 60-second query limit.
    "person_birth": f"SELECT ?item ?sl ?place ?year WHERE {{ ?item wdt:P31 wd:Q5; wikibase:sitelinks ?sl; wdt:P19 ?place. FILTER(?sl >= 80) {YEAR('year', 'P569')} }}",
    "person_birth_2": f"SELECT ?item ?sl ?place ?year WHERE {{ ?item wdt:P31 wd:Q5; wikibase:sitelinks ?sl; wdt:P19 ?place. FILTER(?sl >= 50 && ?sl < 80) {YEAR('year', 'P569')} }}",
    "moon_discovery": f"SELECT ?item ?sl ?planet ?by ?year WHERE {{ ?item wdt:P31 wd:Q2537; wdt:P397 ?planet; wikibase:sitelinks ?sl. OPTIONAL {{ ?item wdt:P61 ?by }} OPTIONAL {{ {YEAR('year', 'P575')} }} }}",
    "spacecraft_launch": f"SELECT ?item ?sl ?year WHERE {{ ?item wdt:P31 wd:Q40218; wikibase:sitelinks ?sl. FILTER(?sl >= 12) {YEAR('year', 'P619')} }}",
    "species_status": "SELECT ?item ?sl ?status WHERE { ?item wdt:P105 wd:Q7432; wdt:P141 ?status; wikibase:sitelinks ?sl. FILTER(?sl >= 40) }",
    "olympic_host": "SELECT ?item ?sl ?city ?year WHERE { VALUES ?t { wd:Q159821 wd:Q82414 } ?item wdt:P31 ?t; wdt:P276 ?city; wikibase:sitelinks ?sl; wdt:P580 ?s. BIND(YEAR(?s) AS ?year) }",
    "university_founded": f"SELECT ?item ?sl ?country ?year WHERE {{ ?item wdt:P31 wd:Q3918; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 25) {YEAR('year', 'P571')} }}",
    "battle_year": f"SELECT ?item ?sl ?year WHERE {{ ?item wdt:P31 wd:Q178561; wikibase:sitelinks ?sl. FILTER(?sl >= 20) {YEAR('year', 'P585')} }}",
    "company_founded": f"SELECT ?item ?sl ?country ?year WHERE {{ VALUES ?t {{ wd:Q891723 wd:Q6881511 }} ?item wdt:P31 ?t; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 30) {YEAR('year', 'P571')} }}",
    "building_height": "SELECT ?item ?sl ?metres ?city WHERE { ?item wdt:P31 wd:Q11303; wikibase:sitelinks ?sl; p:P2048/psn:P2048/wikibase:quantityAmount ?metres. OPTIONAL { ?item wdt:P131 ?city } FILTER(?sl >= 15) }",
}


def qid(v: str) -> str | None:
    return v.rsplit("/", 1)[-1] if v.startswith("http://www.wikidata.org/entity/Q") else None


def fetch_wikidata(only: set[str] | None) -> None:
    all_ids: set[str] = set()
    tables: dict[str, list[dict]] = {}
    for name, query in QUERIES.items():
        if only and name not in only:
            continue
        url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": query, "format": "json"})
        try:
            res = get_json(url)
        except RuntimeError as e:
            print(f"Wikidata {name}: FAILED ({e})", flush=True)
            continue
        rows = []
        for b in res["results"]["bindings"]:
            row = {}
            for k, v in b.items():
                val = v["value"]
                if v["type"] == "uri":
                    val = qid(val)
                    if val is None:
                        continue
                    all_ids.add(val)
                row[k] = val
            if "item" in row:
                rows.append(row)
        tables[name] = rows
        print(f"Wikidata {name}: {len(rows)} rows", flush=True)
        time.sleep(2)

    labels: dict[str, dict[str, str]] = {}
    ids = sorted(all_ids)
    for i in range(0, len(ids), 50):
        chunk = ids[i:i + 50]
        url = "https://www.wikidata.org/w/api.php?" + urllib.parse.urlencode({
            "action": "wbgetentities", "ids": "|".join(chunk), "props": "labels",
            "languages": "|".join(LANGS), "format": "json", "maxlag": "5"})
        try:
            res = get_json(url)
        except RuntimeError as e:
            print(f"labels {i}: FAILED ({e})", flush=True)
            continue
        for eid, ent in res.get("entities", {}).items():
            labels[eid] = {l: v["value"] for l, v in ent.get("labels", {}).items() if l in LANGS}
        if i % 5000 == 0:
            print(f"labels {i}/{len(ids)}", flush=True)
    save("wikidata", {"source": "Wikidata, https://www.wikidata.org, CC0", "fetched": time.strftime("%Y-%m-%d"),
                      "tables": tables, "labels": labels})
    print(f"Wikidata: {sum(len(t) for t in tables.values())} rows, {len(labels)} labelled entities", flush=True)


if __name__ == "__main__":
    which = set(sys.argv[1:])
    if not which or "opentdb" in which:
        fetch_opentdb()
    if not which or "wikidata" in which or which - {"opentdb"}:
        fetch_wikidata({w for w in which if w in QUERIES} or None)
