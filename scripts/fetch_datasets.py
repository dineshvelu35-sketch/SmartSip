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
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "content_src" / "datasets"
UA = "SmartSipContentBuilder/1.0 (https://github.com/dineshvelu35-sketch/SmartSip)"
LANGS = ("en", "ta", "te", "hi")


def get_json(url: str, data: bytes | None = None, retries: int = 4) -> dict:
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, data=data, headers={"User-Agent": UA, "Accept": "application/sparql-results+json, application/json"})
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
        total = get_json(f"https://opentdb.com/api_count.php?category={cat}")["category_question_count"]["total_question_count"]
        got = 0
        while got < total:
            time.sleep(5.5)  # the API allows one request per 5 seconds per IP
            # Asking for more than remain returns nothing (code 1), so ask for exactly the rest.
            amount = min(50, total - got)
            res = get_json(f"https://opentdb.com/api.php?amount={amount}&category={cat}&encode=base64&token={token}")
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
        print(f"OpenTDB {name}: {got} of {total}", flush=True)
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
    "indian_state_capital": "SELECT ?item ?sl ?capital WHERE { VALUES ?t { wd:Q131541 wd:Q467745 } ?item wdt:P31/wdt:P279* ?t; wdt:P36 ?capital; wikibase:sitelinks ?sl. FILTER NOT EXISTS { ?item wdt:P576 [] } }",
    "india_district_state": "SELECT ?item ?sl ?state WHERE { ?item wdt:P31/wdt:P279* wd:Q1149652; wdt:P131+ ?state; wikibase:sitelinks ?sl. VALUES ?t { wd:Q131541 wd:Q467745 } ?state wdt:P31 ?t. FILTER NOT EXISTS { ?item wdt:P576 [] } }",
    "india_national_park": "SELECT ?item ?sl ?state WHERE { ?item wdt:P31 wd:Q46169; wdt:P17 wd:Q668; wdt:P131+ ?state; wikibase:sitelinks ?sl. VALUES ?t { wd:Q131541 wd:Q467745 } ?state wdt:P31 ?t. }",
    "city_country": "SELECT ?item ?sl ?country WHERE { ?item wdt:P31 wd:Q515; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 25) }",
    "river_length": "SELECT ?item ?sl ?metres WHERE { ?item wdt:P31 wd:Q4022; wikibase:sitelinks ?sl; p:P2043/psn:P2043/wikibase:quantityAmount ?metres. FILTER(?sl >= 10) }",
    "river_mouth": "SELECT ?item ?sl ?mouth WHERE { ?item wdt:P31 wd:Q4022; wdt:P403 ?mouth; wikibase:sitelinks ?sl. FILTER(?sl >= 10) }",
    "mountain_elevation": "SELECT ?item ?sl ?metres ?country WHERE { VALUES ?t { wd:Q8502 wd:Q8072 } ?item wdt:P31 ?t; wikibase:sitelinks ?sl; p:P2044/psn:P2044/wikibase:quantityAmount ?metres. OPTIONAL { ?item wdt:P17 ?country } FILTER(?sl >= 6) }",
    "lake_country": "SELECT ?item ?sl ?country WHERE { ?item wdt:P31 wd:Q23397; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 10) }",
    "island_area": "SELECT ?item ?sl ?km2 ?country WHERE { ?item wdt:P31 wd:Q23442; wikibase:sitelinks ?sl; p:P2046/psn:P2046/wikibase:quantityAmount ?m2. BIND(?m2 / 1000000 AS ?km2) OPTIONAL { ?item wdt:P17 ?country } FILTER(?sl >= 15) }",
    "element_symbol": "SELECT ?item ?sl ?number ?symbol WHERE { ?item wdt:P31 wd:Q11344; wdt:P1086 ?number; wdt:P246 ?symbol; wikibase:sitelinks ?sl. }",
    "element_discovery": f"SELECT ?item ?sl ?year ?by WHERE {{ ?item wdt:P31 wd:Q11344; wikibase:sitelinks ?sl. {YEAR('year', 'P575')} OPTIONAL {{ ?item wdt:P61 ?by }} }}",
    "compound_formula": ("qlever", "SELECT ?item ?sl ?formula WHERE { ?item wdt:P274 ?formula; wikibase:sitelinks ?sl. FILTER(?sl >= 20) }"),
    "nobel_laureate": "SELECT ?item ?sl ?prize ?year WHERE { VALUES ?prize { wd:Q38104 wd:Q44585 wd:Q80061 wd:Q37922 wd:Q35637 wd:Q47170 } ?item wdt:P31 wd:Q5; p:P166 ?st; wikibase:sitelinks ?sl. ?st ps:P166 ?prize; pq:P585 ?t. BIND(YEAR(?t) AS ?year) }",
    "book_author": f"SELECT ?item ?sl ?author ?year WHERE {{ ?item wdt:P31 wd:Q7725634; wdt:P50 ?author; wikibase:sitelinks ?sl. FILTER(?sl >= 10) OPTIONAL {{ {YEAR('year', 'P577')} }} }}",
    "painting_artist": "SELECT ?item ?sl ?artist WHERE { ?item wdt:P31 wd:Q3305213; wdt:P170 ?artist; wikibase:sitelinks ?sl. FILTER(?sl >= 8) }",
    "unesco_site": "SELECT ?item ?sl ?country ?year WHERE { ?item p:P1435 ?st; wdt:P17 ?country; wikibase:sitelinks ?sl. ?st ps:P1435 wd:Q9259; pq:P580 ?t. BIND(YEAR(?t) AS ?year) }",
    # Too large for the Wikidata Query Service's 60-second limit; run on QLever (same data).
    "person_birth": ("qlever", f"SELECT ?item ?sl ?place ?year WHERE {{ ?item wdt:P31 wd:Q5; wikibase:sitelinks ?sl; wdt:P19 ?place. FILTER(?sl >= 40) {YEAR('year', 'P569')} }}"),
    "india_city_state": ("qlever", "SELECT ?item ?sl ?state WHERE { ?item wdt:P17 wd:Q668; wdt:P31/wdt:P279* wd:Q515; wdt:P131+ ?state; wikibase:sitelinks ?sl. VALUES ?t { wd:Q131541 wd:Q467745 } ?state wdt:P31 ?t. FILTER(?sl >= 8) }"),
    "moon_discovery": f"SELECT ?item ?sl ?planet ?by ?year WHERE {{ ?item wdt:P31 wd:Q2537; wdt:P397 ?planet; wikibase:sitelinks ?sl. OPTIONAL {{ ?item wdt:P61 ?by }} OPTIONAL {{ {YEAR('year', 'P575')} }} }}",
    "spacecraft_launch": f"SELECT ?item ?sl ?year WHERE {{ VALUES ?t {{ wd:Q40218 wd:Q26529 wd:Q2133344 wd:Q752783 }} ?item wdt:P31 ?t; wikibase:sitelinks ?sl. FILTER(?sl >= 12) {YEAR('year', 'P619')} }}",
    "species_status": "SELECT ?item ?sl ?status WHERE { ?item wdt:P105 wd:Q7432; wdt:P141 ?status; wikibase:sitelinks ?sl. FILTER(?sl >= 25) }",
    "olympic_host": "SELECT ?item ?sl ?city WHERE { VALUES ?t { wd:Q159821 wd:Q82414 } ?item wdt:P31 ?t; wdt:P276 ?city; wikibase:sitelinks ?sl. }",
    "university_founded": f"SELECT ?item ?sl ?country ?year WHERE {{ ?item wdt:P31 wd:Q3918; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 15) {YEAR('year', 'P571')} }}",
    "battle_year": f"SELECT ?item ?sl ?year WHERE {{ ?item wdt:P31 wd:Q178561; wikibase:sitelinks ?sl. FILTER(?sl >= 12) {YEAR('year', 'P585')} }}",
    "company_founded": f"SELECT ?item ?sl ?country ?year WHERE {{ VALUES ?t {{ wd:Q891723 wd:Q6881511 }} ?item wdt:P31 ?t; wdt:P17 ?country; wikibase:sitelinks ?sl. FILTER(?sl >= 20) {YEAR('year', 'P571')} }}",
    "building_height": "SELECT ?item ?sl ?metres ?city WHERE { ?item wdt:P31 wd:Q11303; wikibase:sitelinks ?sl; p:P2048/psn:P2048/wikibase:quantityAmount ?metres. OPTIONAL { ?item wdt:P131 ?city } FILTER(?sl >= 10) }",
}


QLEVER_PREFIXES = """PREFIX wd: <http://www.wikidata.org/entity/>
PREFIX wdt: <http://www.wikidata.org/prop/direct/>
PREFIX wikibase: <http://wikiba.se/ontology#>
PREFIX p: <http://www.wikidata.org/prop/>
PREFIX ps: <http://www.wikidata.org/prop/statement/>
PREFIX pq: <http://www.wikidata.org/prop/qualifier/>
PREFIX psv: <http://www.wikidata.org/prop/statement/value/>
PREFIX psn: <http://www.wikidata.org/prop/statement/value-normalized/>
"""


def qid(v: str) -> str | None:
    return v.rsplit("/", 1)[-1] if v.startswith("http://www.wikidata.org/entity/Q") else None


def fetch_wikidata(only: set[str] | None) -> None:
    all_ids: set[str] = set()
    tables: dict[str, list[dict]] = {}
    for name, query in QUERIES.items():
        if only and name not in only:
            continue
        endpoint = "wdqs"
        if isinstance(query, tuple):
            endpoint, query = query
        try:
            if endpoint == "qlever":
                url = "https://qlever.cs.uni-freiburg.de/api/wikidata?" + urllib.parse.urlencode({"query": QLEVER_PREFIXES + query})
            else:
                url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": query, "format": "json"})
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
    failed_label_batches = 0
    ids = sorted(all_ids)
    for i in range(0, len(ids), 50):
        chunk = ids[i:i + 50]
        url = "https://www.wikidata.org/w/api.php?" + urllib.parse.urlencode({
            "action": "wbgetentities", "ids": "|".join(chunk), "props": "labels",
            "languages": "|".join(LANGS), "format": "json", "maxlag": "5"})
        res = {}
        for attempt in range(6):
            try:
                res = get_json(url)
            except RuntimeError as e:
                print(f"labels {i}: FAILED ({e})", flush=True)
                break
            if "entities" in res:
                break
            # maxlag or another API error comes back as HTTP 200 with an "error" object.
            print(f"labels {i}: {res.get('error', {}).get('code', 'no entities')}, waiting", flush=True)
            time.sleep(5 * (attempt + 1))
        if "entities" not in res:
            failed_label_batches += 1
        for eid, ent in res.get("entities", {}).items():
            labels[eid] = {l: v["value"] for l, v in ent.get("labels", {}).items() if l in LANGS}
        if i % 5000 == 0:
            print(f"labels {i}/{len(ids)}", flush=True)
    save("wikidata", {"source": "Wikidata, https://www.wikidata.org, CC0", "fetched": time.strftime("%Y-%m-%d"),
                      "tables": tables, "labels": labels})
    print(f"Wikidata: {sum(len(t) for t in tables.values())} rows, {len(labels)} labelled entities, "
          f"{failed_label_batches} label batches failed", flush=True)
    if not labels:
        raise SystemExit("No labels fetched; not saving an unusable dataset")


# ---------------------------------------------------------------- answer fame
def fetch_answer_fame() -> None:
    """How many Wikipedia language editions cover each OpenTriviaQA answer: the source has no
    difficulty labels, and a widely covered answer is a well-known one. 50 titles per call."""
    path = OUT / "opentriviaqa.json.gz"
    with gzip.open(path, "rt", encoding="utf-8") as f:
        answers = sorted({r["answer"].strip() for r in json.load(f)["rows"] if 1 < len(r["answer"].strip()) < 80})
    fame = {}
    for i in range(0, len(answers), 50):
        chunk = [a[:1].upper() + a[1:] for a in answers[i:i + 50]]
        url = "https://www.wikidata.org/w/api.php?" + urllib.parse.urlencode({
            "action": "wbgetentities", "sites": "enwiki", "titles": "|".join(chunk), "props": "sitelinks",
            "format": "json", "maxlag": "5"})
        res = {}
        for attempt in range(5):
            try:
                res = get_json(url)
            except RuntimeError:
                break
            if "entities" in res:
                break
            time.sleep(5 * (attempt + 1))
        for ent in res.get("entities", {}).values():
            links = ent.get("sitelinks") or {}
            title = links.get("enwiki", {}).get("title")
            if title:
                fame[title.lower()] = len(links)
        if i % 5000 == 0:
            print(f"answer fame {i}/{len(answers)}", flush=True)
    save("answer_fame", {"source": "Wikidata sitelink counts, CC0", "fetched": time.strftime("%Y-%m-%d"), "fame": fame})
    print(f"answer fame: {len(fame)} of {len(answers)} answers matched", flush=True)


# ---------------------------------------------------------------- Hugging Face
# Read through the datasets-server rows API (100 rows per call), so no extra packages are
# needed. MILU is gated: it is fetched only when HF_TOKEN belongs to an account that has
# accepted its terms on huggingface.co.
HF_DATASETS = {
    "mmlu": ("cais/mmlu", {"all"}, {"test", "validation", "dev"}, "MIT"),
    "arc": ("allenai/ai2_arc", {"ARC-Easy", "ARC-Challenge"}, None, "CC BY-SA 4.0"),
    "qasc": ("allenai/qasc", None, {"train", "validation"}, "CC BY 4.0"),
    "milu": ("ai4bharat/MILU", None, None, "CC BY 4.0"),
    "mmlu_pro": ("TIGER-Lab/MMLU-Pro", None, {"test", "validation"}, "MIT"),
}
MILU_LANGS = ("english", "tamil", "telugu", "hindi")


def hf_get(url: str, token: str | None) -> dict:
    headers = {"User-Agent": UA}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    for attempt in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=120) as r:
                return json.loads(r.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            if e.code in (401, 403):
                raise PermissionError(f"{e.code} for {url[:100]}")
            print(f"  retry {attempt + 1}: {e}", flush=True)
        except Exception as e:
            print(f"  retry {attempt + 1}: {e}", flush=True)
        time.sleep(8 * (attempt + 1))
    raise RuntimeError(f"giving up on {url[:120]}")


def fetch_hf(name: str) -> None:
    import os
    dataset, configs, splits, licence = HF_DATASETS[name]
    token = os.environ.get("HF_TOKEN") or None
    q = urllib.parse.quote(dataset, safe="")
    try:
        info = hf_get(f"https://datasets-server.huggingface.co/splits?dataset={q}", token)
    except PermissionError as e:
        print(f"{name}: no access ({e}); skipped. Gated datasets need HF_TOKEN.", flush=True)
        return
    rows = []
    for sp in info.get("splits", []):
        cfg, split = sp["config"], sp["split"]
        if configs and cfg not in configs:
            continue
        if splits and split not in splits:
            continue
        if name == "milu" and not any(l in cfg.lower() for l in MILU_LANGS):
            continue
        offset, got = 0, 0
        while True:
            page = hf_get(f"https://datasets-server.huggingface.co/rows?dataset={q}&config={urllib.parse.quote(cfg)}"
                          f"&split={urllib.parse.quote(split)}&offset={offset}&length=100", token)
            batch = page.get("rows", [])
            for r in batch:
                row = r["row"]
                row["_config"], row["_split"] = cfg, split
                rows.append(row)
            got += len(batch)
            offset += 100
            if len(batch) < 100 or offset >= page.get("num_rows_total", 0):
                break
            time.sleep(0.3)
        print(f"{name} {cfg}/{split}: {got}", flush=True)
    save(name, {"source": f"{dataset} on Hugging Face, {licence}", "fetched": time.strftime("%Y-%m-%d"), "rows": rows})
    print(f"{name}: {len(rows)} rows", flush=True)


if __name__ == "__main__":
    args = sys.argv[1:]
    hf = [a for a in args if a in HF_DATASETS] + (list(HF_DATASETS) if "hf" in args else [])
    for name in dict.fromkeys(hf):
        fetch_hf(name)
    if "fame" in args:
        fetch_answer_fame()
    args = [a for a in args if a not in HF_DATASETS and a not in ("hf", "fame")]
    if (hf or "fame" in sys.argv[1:]) and not args:
        sys.exit(0)
    sys.argv[1:] = args

    which = set(sys.argv[1:])
    if not which or "opentdb" in which:
        fetch_opentdb()
    if not which or "wikidata" in which or which - {"opentdb"}:
        fetch_wikidata({w for w in which if w in QUERIES} or None)
