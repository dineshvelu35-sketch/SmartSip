"""
dataset_content.py
==================
Turns the raw downloads in content_src/datasets/ (see fetch_datasets.py) into SmartSip content.
Imported by build_content.py; stdlib only.

Facts from Wikidata are written from fixed sentence templates. A fact gets a Tamil, Telugu or
Hindi version only when Wikidata has a label in that language for every entity it mentions, so
no text is machine translated: the template sentences were written by hand, and the names come
from Wikidata's own human-entered labels. Questions from Open Trivia DB are English only and
appear only when the app language is English.
"""
from __future__ import annotations

import gzip
import hashlib
import json
import random
import re
from collections import defaultdict
from pathlib import Path

OTDB_SOURCE = "Open Trivia DB (opentdb.com), CC BY-SA 4.0"
WD_SOURCE = "Wikidata (wikidata.org), CC0"
INDIA = "Q668"

OTDB_CATEGORY = {
    "General Knowledge": "mixed_gk", "Science & Nature": "general_science", "Science: Computers": "computer_science",
    "Science: Mathematics": "general_science", "Mythology": "art_culture", "Sports": "sports",
    "Geography": "geography", "History": "world_history", "Politics": "world_gk", "Art": "art_culture",
    "Animals": "animals_birds", "Vehicles": "inventions_discoveries", "Science: Gadgets": "ai_tech",
}
OTDB_SKIP = re.compile(r"\b(all|none|both) of (the|these) (above|options)\b|^(all|none|both) of", re.I)


def _load(path: Path):
    if not path.exists():
        return None
    with gzip.open(path, "rt", encoding="utf-8") as f:
        return json.load(f)


# ------------------------------------------------------------------ Open Trivia DB
def opentdb_questions(datasets: Path) -> list[dict]:
    raw = _load(datasets / "opentdb.json.gz")
    if not raw:
        return []
    out, seen = [], set()
    norm = lambda t: re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
    for q in raw["questions"]:
        cat = OTDB_CATEGORY.get(q["category"])
        diff = {"easy": "EASY", "medium": "MEDIUM", "hard": "HARD"}.get(q["difficulty"])
        text = q["question"].strip()
        if not cat or not diff or not text:
            continue
        qid = "q_otdb_" + hashlib.sha1((text + "|" + q["correct"]).encode()).hexdigest()[:12]
        if qid in seen:
            continue  # the same question listed under two categories
        seen.add(qid)
        item = {"id": qid, "categoryId": cat, "difficulty": diff, "questionEn": text,
                "sourceReference": OTDB_SOURCE}
        if q["type"] == "boolean":
            item.update(type="TRUE_FALSE", optionAEn="True", optionBEn="False", optionCEn="", optionDEn="",
                        correctOptionIndex=0 if q["correct"] == "True" else 1)
        else:
            options = [q["correct"]] + q["incorrect"]
            # Options must still differ once punctuation is ignored ("1/2" vs "1-2" read the same).
            if len(options) != 4 or len({norm(o) for o in options}) != 4 or not all(norm(o) for o in options):
                continue
            if any(OTDB_SKIP.search(o) for o in options):
                continue  # "All of the above" stops making sense once options are shuffled
            random.Random(qid).shuffle(options)
            item.update(type="STANDARD_MCQ", correctOptionIndex=options.index(q["correct"]),
                        **{f"option{L}En": o.strip() for L, o in zip("ABCD", options)})
        out.append(item)
    return out


# ------------------------------------------------------------------ Wikidata
IUCN = {  # English status label -> (en, ta, te, hi), names as used on the IUCN Red List
    "least concern": ("Least Concern", "தீவாய்ப்பு கவலை குறைந்த இனம்", "తక్కువ ఆందోళన", "संकटमुक्त"),
    "near threatened": ("Near Threatened", "அச்சுறு நிலையை அண்மித்த இனம்", "దాదాపు ముప్పు", "संकट-निकट"),
    "vulnerable": ("Vulnerable", "அழிவாய்ப்பு இனம்", "ముప్పు పొంచి ఉన్న", "असुरक्षित"),
    "endangered": ("Endangered", "அருகிய இனம்", "అంతరించిపోతున్న", "संकटग्रस्त"),
    "critically endangered": ("Critically Endangered", "மிக அருகிய இனம்", "తీవ్రంగా అంతరించిపోతున్న", "गंभीर रूप से संकटग्रस्त"),
    "extinct in the wild": ("Extinct in the Wild", "காடுகளில் அற்றுவிட்ட இனம்", "అడవిలో అంతరించిపోయిన", "वन में विलुप्त"),
    "extinct": ("Extinct", "அற்றுவிட்ட இனம்", "అంతరించిపోయిన", "विलुप्त"),
}


def _num(x: float) -> str:
    return f"{int(round(x)):,}"


def _cap(s: str) -> str:
    return s[:1].upper() + s[1:] if s else s


# Each template: (category, needs, sentences). `needs` are the row columns that must have exactly
# one value per item. Sentences are format strings per language over {x} (the item) and the row's
# columns, with entity columns replaced by their labels. A language is produced only when every
# label it uses exists. Extra per-template logic lives in _prepare().
T = {
    "country_capital": ("countries_capitals_currencies", ["capital"], {
        "en": "The capital of {x} is {capital}.", "ta": "{x} நாட்டின் தலைநகரம் {capital}.",
        "te": "{x} దేశ రాజధాని {capital}.", "hi": "{x} की राजधानी {capital} है।"}),
    "country_currency": ("countries_capitals_currencies", ["currency"], {
        "en": "The currency of {x} is the {currency}.", "ta": "{x} நாட்டின் நாணயம் {currency}.",
        "te": "{x} దేశ కరెన్సీ {currency}.", "hi": "{x} की मुद्रा {currency} है।"}),
    "country_continent": ("countries_capitals_currencies", ["continent"], {
        "en": "{x} is a country in {continent}.", "ta": "{x} {continent} கண்டத்தில் உள்ள ஒரு நாடு.",
        "te": "{x} {continent} ఖండంలోని ఒక దేశం.", "hi": "{x} {continent} महाद्वीप का एक देश है।"}),
    "country_calling_code": ("countries_capitals_currencies", ["code"], {
        "en": "The international calling code of {x} is {code}.", "ta": "{x} நாட்டின் சர்வதேசத் தொலைபேசி அழைப்புக் குறியீடு {code}.",
        "te": "{x} దేశ అంతర్జాతీయ కాలింగ్ కోడ్ {code}.", "hi": "{x} का अंतरराष्ट्रीय कॉलिंग कोड {code} है।"}),
    "country_highest_point": ("geography", ["peak"], {
        "en": "The highest point in {x} is {peak}.", "ta": "{x} நாட்டின் மிக உயர்ந்த இடம் {peak}.",
        "te": "{x} దేశంలో ఎత్తైన ప్రదేశం {peak}.", "hi": "{x} का सबसे ऊँचा स्थान {peak} है।"}),
    "indian_state_capital": ("india_gk", ["capital"], {
        "en": "The capital of {x} is {capital}.", "ta": "{x} தலைநகரம்: {capital}.",
        "te": "{x} రాజధాని: {capital}.", "hi": "{x} की राजधानी {capital} है।"}),
    "india_district_state": ("india_gk", ["state"], {
        "en": "{x} is a district of {state}.", "ta": "{x}, {state} பகுதியில் உள்ள ஒரு மாவட்டம்.",
        "te": "{x}, {state} పరిధిలోని ఒక జిల్లా.", "hi": "{x} {state} का एक ज़िला है।"}),
    "india_national_park": ("environment_nature", ["state"], {
        "en": "{x} is a national park in {state}.", "ta": "{x}, {state} பகுதியில் உள்ள ஒரு தேசியப் பூங்கா.",
        "te": "{x}, {state} పరిధిలోని ఒక జాతీయ ఉద్యానవనం.", "hi": "{x} {state} में स्थित एक राष्ट्रीय उद्यान है।"}),
    "india_city_state": ("india_gk", ["state"], {
        "en": "{x} is a city in {state}.", "ta": "{x}, {state} பகுதியில் உள்ள ஒரு நகரம்.",
        "te": "{x}, {state} పరిధిలోని ఒక నగరం.", "hi": "{x} {state} का एक शहर है।"}),
    "city_country": ("world_gk", ["country"], {
        "en": "{x} is a city in {country}.", "ta": "{x}, {country} நாட்டில் உள்ள ஒரு நகரம்.",
        "te": "{x} {country} దేశంలోని ఒక నగరం.", "hi": "{x} {country} का एक शहर है।"}),
    "river_length": ("geography", ["km"], {
        "en": "The {x} is about {km} km long.", "ta": "{x}: நீளம் சுமார் {km} கி.மீ.",
        "te": "{x} పొడవు సుమారు {km} కి.మీ.", "hi": "{x} की लंबाई लगभग {km} किमी है।"}),
    "river_mouth": ("geography", ["mouth"], {
        "en": "The {x} flows into {mouth}.", "ta": "{x} கலக்கும் இடம்: {mouth}.",
        "te": "{x} కలిసే ప్రదేశం: {mouth}.", "hi": "{x} का जल {mouth} में जाकर मिलता है।"}),
    "mountain_elevation": ("geography", ["m"], {
        "en": "{x} rises to {m} metres above sea level.", "ta": "{x}: கடல் மட்டத்திலிருந்து உயரம் {m} மீட்டர்.",
        "te": "{x} సముద్ర మట్టం నుంచి ఎత్తు {m} మీటర్లు.", "hi": "{x} की समुद्र तल से ऊँचाई {m} मीटर है।"}),
    "lake_country": ("geography", ["country"], {
        "en": "{x} is a lake in {country}.", "ta": "{x}, {country} நாட்டில் உள்ள ஓர் ஏரி.",
        "te": "{x} {country} దేశంలోని ఒక సరస్సు.", "hi": "{x} {country} की एक झील है।"}),
    "island_area": ("geography", ["area"], {
        "en": "{x} has an area of about {area} square kilometres.", "ta": "{x}: பரப்பளவு சுமார் {area} சதுர கி.மீ.",
        "te": "{x} వైశాల్యం సుమారు {area} చదరపు కి.మీ.", "hi": "{x} का क्षेत्रफल लगभग {area} वर्ग किमी है।"}),
    "element_symbol": ("chemistry", ["symbol", "number"], {
        "en": "{x} has the chemical symbol {symbol} and atomic number {number}.", "ta": "{x} தனிமத்தின் குறியீடு {symbol}, அணு எண் {number}.",
        "te": "{x} మూలకం సంకేతం {symbol}, పరమాణు సంఖ్య {number}.", "hi": "{x} का रासायनिक प्रतीक {symbol} और परमाणु क्रमांक {number} है।"}),
    "element_discovery_by": ("chemistry", ["year", "by"], {
        "en": "{x} was discovered by {by} in {year}.", "ta": "{x} தனிமத்தை {year}இல் கண்டுபிடித்தவர் {by}.",
        "te": "{x} మూలకాన్ని {year}లో {by} కనుగొన్నారు.", "hi": "{x} की खोज {year} में {by} ने की थी।"}),
    "element_discovery": ("chemistry", ["year"], {
        "en": "{x} was discovered in {year}.", "ta": "{x} தனிமம் {year}இல் கண்டுபிடிக்கப்பட்டது.",
        "te": "{x} మూలకాన్ని {year}లో కనుగొన్నారు.", "hi": "{x} की खोज {year} में हुई थी।"}),
    "compound_formula": ("chemistry", ["formula"], {
        "en": "The chemical formula of {x} is {formula}.", "ta": "{x} சேர்மத்தின் வேதி வாய்பாடு {formula}.",
        "te": "{x} రసాయన ఫార్ములా {formula}.", "hi": "{x} का रासायनिक सूत्र {formula} है।"}),
    "nobel_laureate": ("awards_honours", ["prize", "year"], {
        "en": "{x} received the {prize} in {year}.", "ta": "{x} {year}ஆம் ஆண்டு {prize} பெற்றார்.",
        "te": "{x} {year}లో {prize} అందుకున్నారు.", "hi": "{x} को {year} में {prize} मिला।"}),
    "book_author_year": ("books_authors", ["author", "year"], {
        "en": "'{x}' was written by {author} and first published in {year}.", "ta": "'{x}' நூலை எழுதியவர் {author}; முதல் பதிப்பு {year}.",
        "te": "'{x}' రచయిత {author}; తొలి ప్రచురణ {year}.", "hi": "'{x}' के लेखक {author} हैं; यह पहली बार {year} में प्रकाशित हुई।"}),
    "book_author": ("books_authors", ["author"], {
        "en": "'{x}' was written by {author}.", "ta": "'{x}' நூலை எழுதியவர் {author}.",
        "te": "'{x}' రచయిత {author}.", "hi": "'{x}' के लेखक {author} हैं।"}),
    "painting_artist": ("art_culture", ["artist"], {
        "en": "The painting '{x}' is by {artist}.", "ta": "'{x}' ஓவியத்தை வரைந்தவர் {artist}.",
        "te": "'{x}' చిత్రాన్ని గీసినవారు {artist}.", "hi": "'{x}' चित्र {artist} ने बनाया था।"}),
    "unesco_site": ("world_gk", ["country", "year"], {
        "en": "{x} in {country} became a UNESCO World Heritage Site in {year}.", "ta": "{country} நாட்டில் உள்ள {x} {year}இல் யுனெஸ்கோ உலகப் பாரம்பரியச் சின்னமானது.",
        "te": "{country} దేశంలోని {x} {year}లో యునెస్కో ప్రపంచ వారసత్వ ప్రదేశంగా గుర్తింపు పొందింది.", "hi": "{country} स्थित {x} {year} में यूनेस्को विश्व धरोहर स्थल बना।"}),
    "person_birth": ("famous_personalities", ["place", "year"], {
        "en": "{x} was born in {place} in {year}.", "ta": "{x} {year}ஆம் ஆண்டு பிறந்தார்; பிறந்த இடம்: {place}.",
        "te": "{x} {year}లో జన్మించారు; జన్మస్థలం: {place}.", "hi": "{x} का जन्म {year} में {place} में हुआ था।"}),
    "spacecraft_launch": ("space_astronomy", ["year"], {
        "en": "The spacecraft {x} was launched in {year}.", "ta": "{x} விண்கலம் {year}இல் ஏவப்பட்டது.",
        "te": "{x} అంతరిక్ష నౌకను {year}లో ప్రయోగించారు.", "hi": "{x} अंतरिक्ष यान {year} में प्रक्षेपित किया गया।"}),
    "species_status": ("environment_nature", ["status"], {
        "en": "The IUCN Red List classifies {x} as {status}.", "ta": "IUCN செம்பட்டியலில் {x}: {status}.",
        "te": "IUCN రెడ్ లిస్ట్‌లో {x} స్థితి: {status}.", "hi": "IUCN रेड लिस्ट में {x} की स्थिति: {status}।"}),
    "olympic_host": ("sports", ["city"], {
        "en": "The {x} were held in {city}.", "ta": "{x} நடைபெற்ற நகரம் {city}.",
        "te": "{x} జరిగిన నగరం {city}.", "hi": "{x} {city} में आयोजित हुए थे।"}),
    "university_founded": ("world_gk", ["country", "year"], {
        "en": "{x} in {country} was founded in {year}.", "ta": "{country} நாட்டில் உள்ள {x} {year}இல் நிறுவப்பட்டது.",
        "te": "{country} దేశంలోని {x} స్థాపన సంవత్సరం {year}.", "hi": "{country} स्थित {x} की स्थापना {year} में हुई थी।"}),
    "battle_year": ("world_history", ["year"], {
        "en": "The {x} was fought in {year}.", "ta": "{x} {year}இல் நடைபெற்றது.",
        "te": "{x} {year}లో జరిగింది.", "hi": "{x} वर्ष {year} की घटना है।"}),
    "company_founded": ("economics", ["country", "year"], {
        "en": "{x}, a company from {country}, was founded in {year}.", "ta": "{country} நாட்டைச் சேர்ந்த {x} நிறுவனம் {year}இல் நிறுவப்பட்டது.",
        "te": "{country} దేశానికి చెందిన {x} సంస్థ స్థాపన సంవత్సరం {year}.", "hi": "{country} की कंपनी {x} की स्थापना {year} में हुई थी।"}),
    "building_height": ("world_gk", ["m"], {
        "en": "{x} is {m} metres tall.", "ta": "{x}: உயரம் {m} மீட்டர்.",
        "te": "{x} ఎత్తు {m} మీటర్లు.", "hi": "{x} की ऊँचाई {m} मीटर है।"}),
}
ENTITY_COLS = {"capital", "currency", "continent", "peak", "state", "country", "mouth", "by", "prize",
               "author", "artist", "place", "planet", "city"}
# Query name -> template(s). Some queries feed two templates depending on what the row has.
# Minimum Wikipedia sitelinks per template: a notability floor so the pack holds facts people
# would recognise, not every peak and stream in Wikidata.
MIN_SITELINKS = {"mountain_elevation": 20, "river_length": 15, "river_mouth": 15, "lake_country": 15,
                 "island_area": 20, "painting_artist": 12, "book_author": 15, "book_author_year": 12,
                 "spacecraft_launch": 15, "building_height": 12, "company_founded": 25, "battle_year": 15,
                 "city_country": 30, "species_status": 30, "person_birth": 45}
THE_PREFIXES = ("Republic of", "Democratic Republic", "United ", "Kingdom of", "Netherlands", "Philippines",
                "Bahamas", "Gambia", "Central African", "Czech Republic", "Dominican Republic", "Marshall Islands",
                "Solomon Islands", "Comoros", "Maldives", "Seychelles", "State of", "People's Republic",
                "Federated States", "Holy See")
COUNTRY_TEMPLATES = {"country_capital", "country_currency", "country_calling_code", "country_highest_point"}
QUERY_TEMPLATES = {"element_discovery": None, "book_author": None,
                   "moon_discovery": None, "mountain_elevation": "mountain_elevation", "island_area": "island_area",
                   "river_length": "river_length", "building_height": "building_height"}


def _prepare(query: str, row: dict) -> tuple[str, dict] | None:
    """Turns one query row into (template name, values), or None to skip it."""
    r = dict(row)
    year = r.get("year")
    if year is not None:
        try:
            y = int(float(year))
        except ValueError:
            return None
        if y <= 0 or y > 2026:
            return None  # BCE years and future dates read badly in a one-line fact
        r["year"] = str(y)
    if query == "element_discovery":
        return ("element_discovery_by" if r.get("by") else "element_discovery"), r
    if query == "book_author":
        return ("book_author_year" if r.get("year") else "book_author"), r
    if query == "moon_discovery":
        return None  # mostly minor-planet moons; not general knowledge
    if query == "element_symbol" and int(r.get("number", 999)) > 118:
        return None  # hypothetical elements beyond oganesson
    if query == "river_length":
        km = float(r.pop("metres")) / 1000
        if km < 20:
            return None
        r["km"] = _num(km)
    if query in ("mountain_elevation", "building_height"):
        m = float(r.pop("metres"))
        if m <= 0:
            return None
        r["m"] = _num(m)
    if query == "island_area":
        a = float(r.pop("km2"))
        if a < 1:
            return None
        r["area"] = _num(a)
    if query == "nobel_laureate":
        r["_variant"] = r["prize"]  # one fact per prize, for the rare double laureates
    return QUERY_TEMPLATES.get(query) or query, r


def wikidata_facts(datasets: Path, daily_count: int) -> tuple[list[dict], dict]:
    raw = _load(datasets / "wikidata.json.gz")
    if not raw:
        return [], {}
    labels = raw["labels"]

    def label(eid: str, lang: str):
        return labels.get(eid, {}).get(lang)

    # Group each query's rows by item, keep only single-valued columns.
    facts, stats = [], defaultdict(int)
    for query, rows in raw["tables"].items():
        by_item = defaultdict(list)
        for row in rows:
            prepared = _prepare(query, row)
            if prepared:
                by_item[(prepared[0], prepared[1]["item"], prepared[1].get("_variant"))].append(prepared[1])
        for (tname, item, variant), group in by_item.items():
            if tname not in T:
                continue
            category, needs, sentences = T[tname]
            values = {}
            ok = True
            for col in needs:
                distinct = {g.get(col) for g in group if g.get(col) is not None}
                if len(distinct) != 1:
                    ok = False
                    break
                values[col] = distinct.pop()
            if not ok:
                continue
            sl = max(int(g.get("sl", 0)) for g in group)
            if sl < MIN_SITELINKS.get(tname, 0):
                continue
            texts = {}
            for lang, fmt in sentences.items():
                names = {"x": label(item, lang)}
                if tname in COUNTRY_TEMPLATES and lang == "en" and names["x"] and names["x"].startswith(THE_PREFIXES):
                    names["x"] = "the " + names["x"]
                if tname == "species_status" and lang == "en" and names["x"] and names["x"][:1].islower():
                    names["x"] = "the " + names["x"]  # common names: "the tiger"; scientific names stay bare
                for col, v in values.items():
                    if col == "status":
                        key = (label(v, "en") or "").lower().replace(" species", "").strip()
                        names[col] = IUCN[key][("en", "ta", "te", "hi").index(lang)] if key in IUCN else None
                    elif col in ENTITY_COLS:
                        names[col] = label(v, lang)
                        if col == "country" and lang == "en" and names[col] and names[col].startswith(THE_PREFIXES):
                            names[col] = "the " + names[col]
                        if col == "mouth" and lang == "en" and names[col] and not names[col].startswith(("Lake ", "Lac ")):
                            names[col] = "the " + names[col]
                    else:
                        names[col] = v
                if any(n is None or n.startswith("Q") and n[1:].isdigit() for n in names.values()):
                    continue
                texts[lang] = _cap(fmt.format(**names))
            if "en" not in texts:
                continue
            if tname in ("unesco_site", "university_founded") and values.get("country") == INDIA:
                category = "india_gk"
            fid = f"fact_wd_{tname}_{item}" + (f"_{variant}" if variant else "")
            facts.append({
                "id": fid, "categoryId": category, "isDailyFact": False,
                "difficulty": "EASY" if sl >= 150 else "MEDIUM" if sl >= 60 else "HARD",
                "sourceReference": WD_SOURCE, "textEn": texts["en"],
                "textTa": texts.get("ta"), "textTe": texts.get("te"), "textHi": texts.get("hi"),
                "_sl": sl, "_template": tname,
            })
            stats[tname] += 1

    # Did You Know: the most notable facts that exist in all four languages, taken round-robin
    # across templates so consecutive days cover different subjects.
    pools = defaultdict(list)
    for f in facts:
        if f["textTa"] and f["textTe"] and f["textHi"]:
            pools[f["_template"]].append(f)
    for p in pools.values():
        p.sort(key=lambda f: (-f["_sl"], f["id"]))
    order = sorted(pools, key=lambda t: t)
    chosen, i = [], 0
    while len(chosen) < daily_count and any(pools.values()):
        t = order[i % len(order)]
        if pools[t]:
            chosen.append(pools[t].pop(0))
        i += 1
    chosen_ids = {f["id"] for f in chosen}
    for f in facts:
        f["isDailyFact"] = f["id"] in chosen_ids
    # Daily facts first, in round-robin order, so they follow the curated facts in the rotation.
    rank = {f["id"]: n for n, f in enumerate(chosen)}
    facts.sort(key=lambda f: (0, rank[f["id"]]) if f["id"] in rank else (1, f["id"]))
    for f in facts:
        f.pop("_sl"), f.pop("_template")
    return facts, dict(stats)
