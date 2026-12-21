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
from collections import Counter, defaultdict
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
# Options are shuffled on screen, so an option that points at other options by position or as a
# group ("All of the above", "A and B", "Both A and C") would stop making sense.
OTDB_SKIP = re.compile(r"\b(all|none|both|neither) of (the|these|them|those) ?(above|below|options|answers|choices)?\b"
                       r"|^(all|none|both|neither) of|\ball the above\b"
                       r"|^\(?[A-E]\)?(\s*(,|and|&|or)?\s*\(?[A-E]\)?)+(\s+only)?$"
                       r"|^(both|either|neither) [A-E] (and|or|nor) [A-E]\b", re.I)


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
        # Open Trivia DB "hard" is obscure recall, so Intermediate here; Advanced is kept for
        # questions that need reasoning or expert knowledge.
        diff = {"easy": "EASY", "medium": "MEDIUM", "hard": "MEDIUM"}.get(q["difficulty"])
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


# Quiz questions from the same rows, one per fact: (column asked for, kind, question per language).
# kind: "entity" takes distractors from the other items' labels, "year" from nearby years,
# "value" (symbols, formulas, codes) from the other items' values. Number-valued templates
# (lengths, heights, areas) are left as facts only: close numbers make poor options. Birthplaces
# are facts only too: a bare town name ("Milan" for Thomas Edison) reads as wrong without its country.
_IN_STATE = {"en": "In which state or union territory is {x}?", "ta": "{x} எந்த மாநிலம் / ஒன்றியப் பகுதியில் உள்ளது?",
             "te": "{x} ఏ రాష్ట్రం / కేంద్రపాలిత ప్రాంతంలో ఉంది?", "hi": "{x} किस राज्य / केंद्रशासित प्रदेश में है?"}
_IN_COUNTRY = {"en": "In which country is {x}?", "ta": "{x} எந்த நாட்டில் உள்ளது?",
               "te": "{x} ఏ దేశంలో ఉంది?", "hi": "{x} किस देश में है?"}
Q = {
    "country_capital": ("capital", "entity", {"en": "What is the capital of {x}?", "ta": "{x} நாட்டின் தலைநகரம் எது?",
                                              "te": "{x} దేశ రాజధాని ఏది?", "hi": "{x} की राजधानी क्या है?"}),
    "country_currency": ("currency", "entity", {"en": "Which currency is used in {x}?", "ta": "{x} நாட்டின் நாணயம் எது?",
                                                "te": "{x} దేశ కరెన్సీ ఏది?", "hi": "{x} की मुद्रा क्या है?"}),
    "country_continent": ("continent", "entity", {"en": "On which continent is {x}?", "ta": "{x} எந்தக் கண்டத்தில் உள்ளது?",
                                                  "te": "{x} ఏ ఖండంలో ఉంది?", "hi": "{x} किस महाद्वीप में है?"}),
    "country_calling_code": ("code", "value", {"en": "What is the international calling code of {x}?",
                                               "ta": "{x} நாட்டின் சர்வதேசத் தொலைபேசி அழைப்புக் குறியீடு எது?",
                                               "te": "{x} దేశ అంతర్జాతీయ కాలింగ్ కోడ్ ఏది?", "hi": "{x} का अंतरराष्ट्रीय कॉलिंग कोड क्या है?"}),
    "country_highest_point": ("peak", "entity", {"en": "What is the highest point in {x}?", "ta": "{x} நாட்டின் மிக உயர்ந்த இடம் எது?",
                                                 "te": "{x} దేశంలో ఎత్తైన ప్రదేశం ఏది?", "hi": "{x} का सबसे ऊँचा स्थान कौन-सा है?"}),
    "indian_state_capital": ("capital", "entity", {"en": "What is the capital of {x}?", "ta": "{x} தலைநகரம் எது?",
                                                   "te": "{x} రాజధాని ఏది?", "hi": "{x} की राजधानी क्या है?"}),
    "india_district_state": ("state", "entity", _IN_STATE),
    "india_national_park": ("state", "entity", _IN_STATE),
    "india_city_state": ("state", "entity", _IN_STATE),
    "city_country": ("country", "entity", {"en": "In which country is the city of {x}?", "ta": "{x} நகரம் எந்த நாட்டில் உள்ளது?",
                                           "te": "{x} నగరం ఏ దేశంలో ఉంది?", "hi": "{x} शहर किस देश में है?"}),
    "river_mouth": ("mouth", "entity", {"en": "Into which body of water does the {x} flow?", "ta": "{x} எங்கு கலக்கிறது?",
                                        "te": "{x} ఎక్కడ కలుస్తుంది?", "hi": "{x} किसमें जाकर मिलती है?"}),
    "lake_country": ("country", "entity", _IN_COUNTRY),
    "element_symbol": ("symbol", "value", {"en": "What is the chemical symbol of {x}?", "ta": "{x} தனிமத்தின் வேதிக் குறியீடு எது?",
                                           "te": "{x} మూలకం రసాయన సంకేతం ఏది?", "hi": "{x} का रासायनिक प्रतीक क्या है?"}),
    "element_discovery_by": ("by", "entity", {"en": "Who discovered {x}?", "ta": "{x} தனிமத்தைக் கண்டுபிடித்தவர் யார்?",
                                              "te": "{x} మూలకాన్ని ఎవరు కనుగొన్నారు?", "hi": "{x} की खोज किसने की?"}),
    "element_discovery": ("year", "year", {"en": "In which year was {x} discovered?", "ta": "{x} தனிமம் எந்த ஆண்டு கண்டுபிடிக்கப்பட்டது?",
                                           "te": "{x} మూలకాన్ని ఏ సంవత్సరంలో కనుగొన్నారు?", "hi": "{x} की खोज किस वर्ष हुई थी?"}),
    "compound_formula": ("formula", "value", {"en": "What is the chemical formula of {x}?", "ta": "{x} சேர்மத்தின் வேதி வாய்பாடு எது?",
                                              "te": "{x} రసాయన ఫార్ములా ఏది?", "hi": "{x} का रासायनिक सूत्र क्या है?"}),
    "nobel_laureate": ("prize", "entity", {"en": "Which prize did {x} receive in {year}?", "ta": "{x} {year}ஆம் ஆண்டு பெற்ற பரிசு எது?",
                                           "te": "{x} {year}లో అందుకున్న బహుమతి ఏది?", "hi": "{x} को {year} में कौन-सा पुरस्कार मिला?"}),
    "book_author_year": ("author", "entity", {"en": "Who wrote '{x}'?", "ta": "'{x}' நூலை எழுதியவர் யார்?",
                                              "te": "'{x}' రచయిత ఎవరు?", "hi": "'{x}' के लेखक कौन हैं?"}),
    "book_author": ("author", "entity", {"en": "Who wrote '{x}'?", "ta": "'{x}' நூலை எழுதியவர் யார்?",
                                         "te": "'{x}' రచయిత ఎవరు?", "hi": "'{x}' के लेखक कौन हैं?"}),
    "painting_artist": ("artist", "entity", {"en": "Who painted '{x}'?", "ta": "'{x}' ஓவியத்தை வரைந்தவர் யார்?",
                                             "te": "'{x}' చిత్రాన్ని గీసినది ఎవరు?", "hi": "'{x}' चित्र किसने बनाया?"}),
    "unesco_site": ("country", "entity", {"en": "In which country is the UNESCO World Heritage Site {x}?",
                                          "ta": "யுனெஸ்கோ உலகப் பாரம்பரியச் சின்னமான {x} எந்த நாட்டில் உள்ளது?",
                                          "te": "యునెస్కో ప్రపంచ వారసత్వ ప్రదేశం {x} ఏ దేశంలో ఉంది?",
                                          "hi": "यूनेस्को विश्व धरोहर स्थल {x} किस देश में है?"}),
    "spacecraft_launch": ("year", "year", {"en": "In which year was the spacecraft {x} launched?",
                                           "ta": "{x} விண்கலம் எந்த ஆண்டு ஏவப்பட்டது?",
                                           "te": "{x} అంతరిక్ష నౌకను ఏ సంవత్సరంలో ప్రయోగించారు?",
                                           "hi": "{x} अंतरिक्ष यान किस वर्ष प्रक्षेपित किया गया?"}),
    "species_status": ("status", "entity", {"en": "How does the IUCN Red List classify {x}?",
                                            "ta": "IUCN செம்பட்டியலில் {x} எந்த நிலையில் உள்ளது?",
                                            "te": "IUCN రెడ్ లిస్ట్‌లో {x} స్థితి ఏమిటి?", "hi": "IUCN रेड लिस्ट में {x} की स्थिति क्या है?"}),
    "olympic_host": ("city", "entity", {"en": "Which city hosted the {x}?", "ta": "{x} நடைபெற்ற நகரம் எது?",
                                        "te": "{x} జరిగిన నగరం ఏది?", "hi": "{x} किस शहर में आयोजित हुए थे?"}),
    "university_founded": ("country", "entity", _IN_COUNTRY),
    "battle_year": ("year", "year", {"en": "In which year was the {x} fought?", "ta": "{x} எந்த ஆண்டு நடைபெற்றது?",
                                     "te": "{x} ఏ సంవత్సరంలో జరిగింది?", "hi": "{x} किस वर्ष की घटना है?"}),
    "company_founded": ("country", "entity", {"en": "Which country is the company {x} from?", "ta": "{x} நிறுவனம் எந்த நாட்டைச் சேர்ந்தது?",
                                              "te": "{x} సంస్థ ఏ దేశానికి చెందినది?", "hi": "{x} कंपनी किस देश की है?"}),
}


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


def wikidata_content(datasets: Path, daily_count: int) -> tuple[list[dict], list[dict], dict]:
    """Facts and quiz questions from the Wikidata download: (facts, questions, facts per template)."""
    raw = _load(datasets / "wikidata.json.gz")
    if not raw:
        return [], [], {}
    labels = raw["labels"]

    def label(eid: str, lang: str):
        return labels.get(eid, {}).get(lang)

    # Group each query's rows by item, keep only single-valued columns.
    facts, stats, quiz_rows = [], defaultdict(int), []
    for query, rows in raw["tables"].items():
        by_item = defaultdict(list)
        for row in rows:
            prepared = _prepare(query, row)
            if prepared:
                by_item[(prepared[0], prepared[1]["item"], prepared[1].get("_variant"))].append(prepared[1])
        for (tname, item, variant), group in by_item.items():
            if tname not in T or tname == "river_length":
                continue  # river lengths in Wikidata are often for one section of the river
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
            texts, asked = {}, {}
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
                asked[lang] = names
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
            if tname in Q and _askable(tname, asked["en"], values):
                col, kind, _ = Q[tname]
                v = values[col]
                answers = {lang: (_option_label(names[col]) if kind == "entity" else v) for lang, names in asked.items()}
                quiz_rows.append((facts[-1], asked, answers, v))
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
    questions = _wikidata_questions(quiz_rows)
    for f in facts:
        f.pop("_sl"), f.pop("_template")
    return facts, questions, dict(stats)


_COMPOUND = re.compile(r"([A-Z][a-z]?[0-9₀-₉()]*){2,}")


def _askable(tname: str, names_en: dict, values: dict) -> bool:
    if tname == "species_status":
        return names_en["x"].startswith("the ")  # common names only; "Feijoa sellowiana" is a guess
    if tname == "compound_formula":
        return bool(_COMPOUND.fullmatch(values["formula"]))  # not bare elements like "Rh"
    return True


def _option_label(name: str) -> str:
    # Fact sentences add "the" before some country and river names; options don't need it.
    return name[4:] if name.startswith("the ") else name


def _wikidata_questions(rows: list) -> list[dict]:
    """One four-option question per fact that has a question template. A language is included
    only when the question, all four options and the explanation exist in it."""
    by_template = defaultdict(list)
    for row in rows:
        by_template[row[0]["_template"]].append(row)
    out = []
    for tname, group in by_template.items():
        col, kind, formats = Q[tname]
        # Distinct answers in this template, each with its labels per language.
        pool = {}
        for _, _, answers, v in group:
            pool.setdefault(v, answers)
        years = sorted({int(v) for v in pool}) if kind == "year" else []
        # "Hyderabad" is a city in India and in Pakistan: a subject whose English name points to
        # more than one answer can't be asked fairly.
        answers_by_subject = defaultdict(set)
        for _, asked, _, v in group:
            answers_by_subject[_norm(asked["en"]["x"])].add(v)
        for fact, asked, answers, v in group:
            if len(answers_by_subject[_norm(asked["en"]["x"])]) > 1:
                continue
            rnd = random.Random(fact["id"])
            if kind == "year":
                y = int(v)
                near = [c for c in years if 3 <= abs(c - y) <= 60] or [c for c in years if c != y]
                if len(near) < 3:
                    continue
                picks = [{lang: str(c) for lang in answers} for c in rnd.sample(near, 3)]
            else:
                others = [k for k in pool if k != v and _norm(pool[k].get("en", "")) != _norm(answers["en"])]
                if len(others) < 3:
                    continue
                rnd.shuffle(others)
                # Prefer distractors that exist in every language the question has.
                full = [k for k in others if all(pool[k].get(lang) for lang in answers)]
                chosen = (full if len(full) >= 3 else others)[:3]
                picks = [pool[k] for k in chosen]
            # One remembered fact is never Advanced, however obscure the subject.
            difficulty = "MEDIUM" if fact["difficulty"] == "HARD" else fact["difficulty"]
            q = _mcq("wd", fact["categoryId"], difficulty, formats["en"].format(**asked["en"]),
                     [answers["en"]] + [p["en"] for p in picks], answers["en"], WD_SOURCE, explanation=fact["textEn"])
            if not q:
                continue
            order = [q[f"option{L}En"] for L in "ABCD"]
            en_opts = [answers["en"]] + [p["en"] for p in picks]
            for lang in ("ta", "te", "hi"):
                L = lang.capitalize()
                if lang not in asked or not fact.get(f"text{L}"):
                    continue
                localized = dict(zip(en_opts, [answers[lang]] + [p.get(lang) for p in picks]))
                opts = [localized[o] for o in order]
                if not all(opts) or len({o.strip().lower() for o in opts}) != 4:
                    continue
                q[f"question{L}"] = _cap(formats[lang].format(**asked[lang]))
                for letter, o in zip("ABCD", opts):
                    q[f"option{letter}{L}"] = o
                q[f"explanation{L}"] = fact[f"text{L}"]
            out.append(q)
    return out


# ------------------------------------------------------------------ question datasets
OTQA_SOURCE = "OpenTriviaQA (github.com/uberspot/OpenTriviaQA), CC BY-SA 4.0"
MMLU_SOURCE = "MMLU (huggingface.co/datasets/cais/mmlu), MIT"
ARC_SOURCE = "AI2 ARC (huggingface.co/datasets/allenai/ai2_arc), CC BY-SA 4.0"
QASC_SOURCE = "QASC (huggingface.co/datasets/allenai/qasc), CC BY 4.0"
LEARNCLASH_SOURCE = "LearnClash Open Trivia (github.com/Pluxia-GmbH/learnclash-open-trivia), CC BY 4.0"
MILU_SOURCE = "AI4Bharat MILU (huggingface.co/datasets/ai4bharat/MILU), CC BY 4.0"
MMLU_PRO_SOURCE = "MMLU-Pro (huggingface.co/datasets/TIGER-Lab/MMLU-Pro), MIT"
APTITUDE_SOURCE = "SmartSip aptitude generator (answers computed)"  # scripts/aptitude_content.py
DATASET_SOURCES = (OTDB_SOURCE, WD_SOURCE, OTQA_SOURCE, MMLU_SOURCE, ARC_SOURCE, QASC_SOURCE, LEARNCLASH_SOURCE, MILU_SOURCE,
                   MMLU_PRO_SOURCE, APTITUDE_SOURCE)


def is_dataset(item: dict) -> bool:
    """English-only (or single-language) items from the open datasets; translations not required."""
    return (item.get("sourceReference") or "").split(" | ")[0] in DATASET_SOURCES


_norm = lambda t: re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
_unorm = lambda t: " ".join(re.findall(r"\w+", t.lower()))  # any script


def _mcq(prefix: str, category: str, difficulty: str, text: str, options: list[str], correct: str,
         source: str, explanation: str | None = None) -> dict | None:
    """Builds a 4-option question with a stable id and a deterministic option order."""
    text = " ".join(text.split())
    text = text[:1].upper() + text[1:]
    options = [" ".join(o.split()) for o in options]
    correct = " ".join(correct.split())
    if not text or len(text) > 300 or correct not in options or len(options) != 4:
        return None
    if len({_norm(o) for o in options}) != 4 or not all(_norm(o) for o in options) or any(len(o) > 120 for o in options):
        return None
    if any(OTDB_SKIP.search(o) for o in options):
        return None
    qid = f"q_ds_{prefix}_" + hashlib.sha1((text + "|" + correct).encode()).hexdigest()[:12]
    options = options[:]
    random.Random(qid).shuffle(options)
    q = {"id": qid, "categoryId": category, "difficulty": difficulty, "type": "STANDARD_MCQ",
         "questionEn": text, "correctOptionIndex": options.index(correct), "sourceReference": source,
         **{f"option{L}En": o for L, o in zip("ABCD", options)}}
    if explanation:
        q["explanationEn"] = explanation
    return q


def _tf(prefix: str, category: str, difficulty: str, text: str, truth: bool, source: str) -> dict:
    qid = f"q_ds_{prefix}_" + hashlib.sha1((text + "|" + str(truth)).encode()).hexdigest()[:12]
    return {"id": qid, "categoryId": category, "difficulty": difficulty, "type": "TRUE_FALSE", "questionEn": text,
            "optionAEn": "True", "optionBEn": "False", "optionCEn": "", "optionDEn": "",
            "correctOptionIndex": 0 if truth else 1, "sourceReference": source}


def answer_fame(datasets: Path) -> dict[str, int]:
    """Answer (lowercase) -> number of Wikipedia editions covering it: the answer lookups made by
    fetch_datasets.py (answer_fame.json.gz) plus the entities already in the Wikidata download."""
    fame: dict[str, int] = dict((_load(datasets / "answer_fame.json.gz") or {}).get("fame", {}))
    raw = _load(datasets / "wikidata.json.gz")
    if not raw:
        return fame
    for rows in raw["tables"].values():
        for r in rows:
            en = raw["labels"].get(r["item"], {}).get("en")
            if en:
                k = en.lower()
                fame[k] = max(fame.get(k, 0), int(r.get("sl", 0)))
    return fame


YEAR_QUESTION = re.compile(r"\b(in )?(what|which) year\b|\bwhen (was|did|were)\b", re.I)

OTQA_CATEGORY = {"general": "mixed_gk", "geography": "geography", "history": "world_history",
                 "science-technology": "general_science", "world": "world_gk", "animals": "animals_birds",
                 "humanities": "art_culture", "literature": "books_authors", "people": "famous_personalities",
                 "religion-faith": "art_culture", "for-kids": "mixed_gk", "sports": "sports"}


def opentriviaqa_questions(datasets: Path) -> list[dict]:
    raw = _load(datasets / "opentriviaqa.json.gz")
    if not raw:
        return []
    fame = answer_fame(datasets)
    out = []
    for r in raw["rows"]:
        cat = OTQA_CATEGORY.get(r["category"])
        if not cat:
            continue
        opts = r["options"]
        if len(opts) == 2 and {o.lower() for o in opts} == {"true", "false"}:
            out.append(_tf("otqa", cat, "EASY" if r["category"] == "for-kids" else "MEDIUM",
                           " ".join(r["question"].split()), r["answer"].lower() == "true", OTQA_SOURCE))
            continue
        # No difficulty in the source: children's questions are Beginner; otherwise the better
        # known the answer (Wikipedia language editions about it), the easier the question.
        if r["category"] == "for-kids":
            diff = "EASY"
        elif YEAR_QUESTION.search(r["question"]):
            diff = "MEDIUM"  # an exact year: hard to recall, but still recall
        else:
            f = fame.get(r["answer"].strip().lower())
            diff = "EASY" if f is not None and f >= 120 else "MEDIUM"
        q = _mcq("otqa", cat, diff, r["question"], opts, r["answer"], OTQA_SOURCE)
        if q:
            out.append(q)
    return out


# MMLU subjects that are general knowledge (no law, maths drills, medicine practice or passages).
MMLU_SUBJECTS = {
    "astronomy": ("space_astronomy", "HARD"), "high_school_biology": ("biology", "MEDIUM"),
    "college_biology": ("biology", "HARD"), "high_school_chemistry": ("chemistry", "MEDIUM"),
    "college_chemistry": ("chemistry", "HARD"), "high_school_physics": ("physics", "MEDIUM"),
    "conceptual_physics": ("physics", "MEDIUM"), "college_physics": ("physics", "HARD"),
    "high_school_computer_science": ("computer_science", "MEDIUM"), "college_computer_science": ("computer_science", "HARD"),
    "computer_security": ("computer_science", "HARD"), "machine_learning": ("ai_tech", "HARD"),
    "high_school_geography": ("geography", "MEDIUM"), "prehistory": ("world_history", "MEDIUM"),
    "world_religions": ("art_culture", "MEDIUM"), "global_facts": ("world_gk", "MEDIUM"),
    "miscellaneous": ("mixed_gk", "MEDIUM"), "nutrition": ("human_body", "MEDIUM"),
    "high_school_macroeconomics": ("economics", "MEDIUM"), "high_school_microeconomics": ("economics", "MEDIUM"),
    "electrical_engineering": ("physics", "HARD"),
    # University and professional level. Advanced = needs expertise or several steps of working;
    # subjects that are mostly recall (prehistory, global facts, marketing...) are Intermediate.
    "high_school_psychology": ("mixed_gk", "MEDIUM"), "professional_psychology": ("mixed_gk", "HARD"),
    "sociology": ("mixed_gk", "MEDIUM"), "philosophy": ("mixed_gk", "HARD"), "logical_fallacies": ("mixed_gk", "HARD"),
    "formal_logic": ("mixed_gk", "HARD"), "jurisprudence": ("mixed_gk", "HARD"), "international_law": ("world_gk", "HARD"),
    "high_school_government_and_politics": ("world_gk", "MEDIUM"), "us_foreign_policy": ("world_history", "MEDIUM"),
    "clinical_knowledge": ("human_body", "HARD"), "college_medicine": ("human_body", "HARD"), "human_aging": ("human_body", "MEDIUM"),
    "marketing": ("economics", "MEDIUM"), "management": ("economics", "MEDIUM"), "business_ethics": ("economics", "MEDIUM"),
    "professional_accounting": ("economics", "HARD"), "public_relations": ("economics", "MEDIUM"), "econometrics": ("economics", "HARD"),
    "high_school_mathematics": ("mixed_gk", "HARD"), "college_mathematics": ("mixed_gk", "HARD"),
    "high_school_statistics": ("mixed_gk", "HARD"), "abstract_algebra": ("mixed_gk", "HARD"),
}
# Formulas written in LaTeX don't render in plain text.
LATEX = re.compile(r"\\[a-z]+|\$")


def mmlu_questions(datasets: Path) -> list[dict]:
    raw = _load(datasets / "mmlu.json.gz")
    out = []
    for r in (raw or {}).get("rows", []):
        m = MMLU_SUBJECTS.get(r.get("subject"))
        ch = r.get("choices") or []
        if not m or len(ch) != 4 or not isinstance(r.get("answer"), int):
            continue
        if LATEX.search(r["question"]) or any(LATEX.search(str(c)) for c in ch):
            continue
        q = _mcq("mmlu", m[0], m[1], r["question"], [str(c) for c in ch], str(ch[r["answer"]]), MMLU_SOURCE)
        if q:
            out.append(q)
    return out


MMLU_PRO_CATEGORIES = {"biology": "biology", "business": "economics", "chemistry": "chemistry",
                       "computer science": "computer_science", "economics": "economics", "engineering": "physics",
                       "health": "human_body", "history": "world_history", "math": "mixed_gk", "other": "mixed_gk",
                       "philosophy": "mixed_gk", "physics": "physics", "psychology": "mixed_gk"}
# Left out: law (long US case scenarios) and anything from MMLU subjects we don't use.


def mmlu_pro_questions(datasets: Path) -> list[dict]:
    """MMLU-Pro: a reviewed rework of MMLU with ten options per question. We keep the answer and
    three of the wrong options; the level is that of the MMLU subject."""
    raw = _load(datasets / "mmlu_pro.json.gz")
    out = []
    for r in (raw or {}).get("rows", []):
        category = MMLU_PRO_CATEGORIES.get(r.get("category"))
        opts = [str(o).strip() for o in (r.get("options") or []) if str(o).strip()]
        idx = r.get("answer_index")
        if not category or not isinstance(idx, int) or not 0 <= idx < len(opts) or len(opts) < 4:
            continue
        text = r.get("question") or ""
        if LATEX.search(text) or any(LATEX.search(o) for o in opts):
            continue
        src = r.get("src") or ""
        # Only questions carried over from MMLU, with MMLU-Pro's harder wrong options. Its STEM
        # problem sets (stemez, theoremQA, scibench) are mostly calculator work, and the stemez
        # text has words run together ("witha tight piston").
        if not src.startswith("ori_mmlu-") or src[len("ori_mmlu-"):] not in MMLU_SUBJECTS:
            continue
        difficulty = MMLU_SUBJECTS[src[len("ori_mmlu-"):]][1]
        right = opts[idx]
        wrong = [o for i, o in enumerate(opts) if i != idx and _norm(o) != _norm(right)]
        rnd = random.Random(f"mmlupro{r.get('question_id')}")
        wrong = list(dict.fromkeys(wrong))
        if len(wrong) < 3:
            continue
        q = _mcq("mmlupro", category, difficulty, text, [right] + rnd.sample(wrong, 3), right, MMLU_PRO_SOURCE)
        if q:
            out.append(q)
    return out


def _labelled(choices: dict, key: str) -> tuple[list[str], str | None]:
    texts, labels = choices.get("text", []), choices.get("label", [])
    correct = texts[labels.index(key)] if key in labels else None
    return texts, correct


def arc_questions(datasets: Path) -> list[dict]:
    raw = _load(datasets / "arc.json.gz")
    out = []
    for r in (raw or {}).get("rows", []):
        texts, correct = _labelled(r.get("choices") or {}, r.get("answerKey"))
        if correct is None:
            continue
        diff = "EASY" if r.get("_config") == "ARC-Easy" else "MEDIUM"
        q = _mcq("arc", "general_science", diff, r["question"], texts, correct, ARC_SOURCE)
        if q:
            out.append(q)
    return out


def qasc_questions_and_facts(datasets: Path) -> tuple[list[dict], list[dict]]:
    raw = _load(datasets / "qasc.json.gz")
    qs, facts, seen = [], [], set()
    for r in (raw or {}).get("rows", []):
        texts, correct = _labelled(r.get("choices") or {}, r.get("answerKey"))
        if correct is not None and len(texts) >= 4:
            # QASC offers eight options; keep the answer and three fixed distractors.
            others = [t for t in texts if t != correct]
            random.Random(r.get("id", r["question"])).shuffle(others)
            q = _mcq("qasc", "general_science", "MEDIUM", r["question"], [correct] + others[:3], correct, QASC_SOURCE,
                     explanation=_sentence(r.get("combinedfact")))
            if q:
                qs.append(q)
        for key in ("fact1", "fact2", "combinedfact"):
            text = _sentence(r.get(key))
            if text and _norm(text) not in seen and len(text) >= 25:
                seen.add(_norm(text))
                facts.append({"id": "fact_ds_qasc_" + hashlib.sha1(text.encode()).hexdigest()[:12],
                              "categoryId": "general_science", "isDailyFact": False, "difficulty": "MEDIUM",
                              "sourceReference": QASC_SOURCE, "textEn": text})
    return qs, facts


def _sentence(s: str | None) -> str | None:
    s = " ".join((s or "").split()).strip()
    if not s:
        return None
    s = s[0].upper() + s[1:]
    return s if s[-1] in ".!?" else s + "."


LEARNCLASH_CATEGORY = {"Science": "general_science", "Geography": "geography", "History": "world_history",
                       "General Knowledge": "mixed_gk", "Sports": "sports", "Food & Drink": "everyday_science",
                       "Mythology": "art_culture", "Pop Culture": "mixed_gk"}


def learnclash_facts(datasets: Path) -> list[dict]:
    """Free-answer questions (no options), so they become information entries only."""
    raw = _load(datasets / "learnclash.json.gz")
    out = []
    for r in (raw or {}).get("rows", []):
        text = f"{r['question']} Answer: {r['answer']}. {r['explanation']}"
        out.append({"id": f"fact_ds_learnclash_{r['id']}", "categoryId": LEARNCLASH_CATEGORY.get(r["category"], "mixed_gk"),
                    "isDailyFact": False, "difficulty": "MEDIUM", "sourceReference": LEARNCLASH_SOURCE, "textEn": text})
    return out


MILU_LANG = {"english": None, "tamil": "Ta", "telugu": "Te", "hindi": "Hi"}


def milu_questions(datasets: Path) -> list[dict]:
    """MILU (gated; present only when it was fetched with an HF token). Tamil, Telugu and Hindi
    items are single-language: they are shown only in that language (see the '| native:' tag
    the app's English queries exclude)."""
    raw = _load(datasets / "milu.json.gz")
    out = []
    for r in (raw or {}).get("rows", []):
        lang = next((v for k, v in MILU_LANG.items() if k in str(r.get("language", r.get("_config", ""))).lower()), "?")
        if lang == "?":
            continue
        opts = [r.get(f"option{i}") for i in range(1, 5)]
        target = str(r.get("target", ""))
        if not all(opts) or not target.startswith("option"):
            continue
        correct = opts[int(target[-1]) - 1]
        domain = str(r.get("domain", ""))
        diff = "HARD" if any(d in domain for d in ("STEM", "Engineering", "Law")) else "MEDIUM"
        cat = "india_gk"
        src = MILU_SOURCE + (f" | native:{lang.lower()}" if lang else "")
        q = _mcq("milu", cat, diff, str(r["question"]), [str(o) for o in opts], str(correct), src)
        if not q:
            continue
        if lang:  # single-language item: same text in its language columns
            q[f"question{lang}"] = q["questionEn"]
            for L in "ABCD":
                q[f"option{L}{lang}"] = q[f"option{L}En"]
        out.append(q)
    return out


# ------------------------------------------------------------------ quiz -> information
ANSWER_WORD = {"En": "Answer", "Ta": "விடை", "Te": "జవాబు", "Hi": "उत्तर"}
TF_WORD = {"En": ("True", "False"), "Ta": ("சரி", "தவறு"), "Te": ("నిజం", "తప్పు"), "Hi": ("सही", "गलत")}
NEEDS_OPTIONS = re.compile(r"\b(which of (the following|these)|following|these)\b", re.I)


def facts_from_questions(questions: list[dict]) -> list[dict]:
    """Every quiz question is also kept as an information entry (question plus its answer), so
    whatever the quiz asks can also be read and searched."""
    out = []
    for q in questions:
        if q["id"].startswith("q_reasoning") or q.get("type") == "PICTURE_MCQ":
            continue
        if "| native:" in (q.get("sourceReference") or ""):
            continue  # single-language MILU items have no English text to show
        if q["id"].startswith(("q_ds_wd", "q_reasoning_gen_")):
            continue  # its fact (or, for aptitude, the method) is already in the pack
        fact = {"id": "fact_q_" + q["id"][2:], "categoryId": q["categoryId"], "isDailyFact": False,
                "difficulty": q.get("difficulty", "MEDIUM"), "sourceReference": q.get("sourceReference")}
        for lang in ("En", "Ta", "Te", "Hi"):
            text = q.get(f"question{lang}")
            if not text:
                continue
            if q.get("type") == "TRUE_FALSE":
                answer = TF_WORD[lang][q["correctOptionIndex"]]
            else:
                answer = q.get(f"option{'ABCD'[q['correctOptionIndex']]}{lang}")
                if not answer:
                    continue
                if NEEDS_OPTIONS.search(q["questionEn"]):
                    opts = [q.get(f"option{L}{lang}") for L in "ABCD"]
                    if all(opts):
                        text += " (" + ", ".join(opts) + ")"
            line = f"{text} {ANSWER_WORD[lang]}: {answer}."
            expl = q.get(f"explanation{lang}")
            fact[f"text{lang}"] = line + (f" {expl}" if expl else "")
        if fact.get("textEn"):
            out.append(fact)
    return out


# ---------------------------------------------------------------------------------------------
# Advanced questions: comparisons, chronology and two-step questions built from Wikidata.
#
# A single-fact recall question ("What is the capital of Bhutan?") is Intermediate at most, however
# obscure the subject. Advanced questions need more than one fact and a step of reasoning:
#   - compare four measured things (longest river, highest mountain...) whose values are close;
#   - order four dated events that fall within a few decades of each other;
#   - chain two facts (the capital of the country a city is in).
# Every entity needs a label in all four languages, so these questions are never English-only.
# ---------------------------------------------------------------------------------------------
LANGS = ("en", "ta", "te", "hi")

# table: (value column, unit per language, divisor, category, question per language, min sitelinks)
# River lengths are left out: Wikidata often holds the length of one section (the Madeira at
# 1,450 km instead of about 3,250 km), which would make the "longest" answer wrong.
MEASURES = {
    "mountain_elevation": ("metres", {"en": "m", "ta": "மீ.", "te": "మీ.", "hi": "मी"}, 1, "geography",
                           {"en": "Which of these mountains is the highest?", "ta": "இவற்றுள் மிக உயரமான மலை எது?",
                            "te": "వీటిలో అత్యంత ఎత్తైన పర్వతం ఏది?", "hi": "इनमें से सबसे ऊँचा पर्वत कौन-सा है?"}, 50),
    "island_area": ("km2", {"en": "km²", "ta": "ச.கி.மீ.", "te": "చ.కి.మీ.", "hi": "वर्ग किमी"}, 1, "geography",
                    {"en": "Which of these islands has the largest area?", "ta": "இவற்றுள் பரப்பளவில் மிகப் பெரிய தீவு எது?",
                     "te": "వీటిలో అత్యధిక విస్తీర్ణం గల ద్వీపం ఏది?", "hi": "इनमें से किस द्वीप का क्षेत्रफल सबसे अधिक है?"}, 60),
    "building_height": ("metres", {"en": "m", "ta": "மீ.", "te": "మీ.", "hi": "मी"}, 1, "world_gk",
                        {"en": "Which of these buildings is the tallest?", "ta": "இவற்றுள் மிக உயரமான கட்டடம் எது?",
                         "te": "వీటిలో అత్యంత ఎత్తైన భవనం ఏది?", "hi": "इनमें से सबसे ऊँची इमारत कौन-सी है?"}, 30),
}
MEASURE_FACT = {"en": "{list}. The {adj} is {ans}.", "ta": "{list}. இவற்றுள் {adj}: {ans}.",
                "te": "{list}. వీటిలో {adj}: {ans}.", "hi": "{list}। इनमें {adj}: {ans}।"}
MEASURE_ADJ = {
    "river_length": {"en": "longest", "ta": "மிக நீளமானது", "te": "అత్యంత పొడవైనది", "hi": "सबसे लंबी"},
    "mountain_elevation": {"en": "highest", "ta": "மிக உயரமானது", "te": "అత్యంత ఎత్తైనది", "hi": "सबसे ऊँचा"},
    "island_area": {"en": "largest", "ta": "மிகப் பெரியது", "te": "అతి పెద్దది", "hi": "सबसे बड़ा"},
    "building_height": {"en": "tallest", "ta": "மிக உயரமானது", "te": "అత్యంత ఎత్తైనది", "hi": "सबसे ऊँची"},
}

# table: (category, question per language, min sitelinks)
FIRSTS = {
    "battle_year": ("world_history", {"en": "Which of these battles was fought first?", "ta": "இவற்றுள் முதலில் நடைபெற்ற போர் எது?",
                                      "te": "వీటిలో మొదట జరిగిన యుద్ధం ఏది?", "hi": "इनमें से कौन-सा युद्ध सबसे पहले हुआ?"}, 60),
    "spacecraft_launch": ("space_astronomy", {"en": "Which of these spacecraft was launched first?",
                                              "ta": "இவற்றுள் முதலில் ஏவப்பட்ட விண்கலம் எது?",
                                              "te": "వీటిలో మొదట ప్రయోగించిన అంతరిక్ష నౌక ఏది?",
                                              "hi": "इनमें से कौन-सा अंतरिक्ष यान सबसे पहले प्रक्षेपित हुआ?"}, 25),
    "element_discovery": ("chemistry", {"en": "Which of these elements was discovered first?",
                                        "ta": "இவற்றுள் முதலில் கண்டுபிடிக்கப்பட்ட தனிமம் எது?",
                                        "te": "వీటిలో మొదట కనుగొన్న మూలకం ఏది?", "hi": "इनमें से किस तत्व की खोज सबसे पहले हुई?"}, 0),
    "university_founded": ("world_gk", {"en": "Which of these universities is the oldest?",
                                        "ta": "இவற்றுள் மிகப் பழமையான பல்கலைக்கழகம் எது?",
                                        "te": "వీటిలో అత్యంత పురాతన విశ్వవిద్యాలయం ఏది?",
                                        "hi": "इनमें से सबसे पुराना विश्वविद्यालय कौन-सा है?"}, 60),
    "company_founded": ("economics", {"en": "Which of these companies was founded first?",
                                      "ta": "இவற்றுள் முதலில் நிறுவப்பட்ட நிறுவனம் எது?",
                                      "te": "వీటిలో మొదట స్థాపించిన సంస్థ ఏది?", "hi": "इनमें से कौन-सी कंपनी सबसे पहले स्थापित हुई?"}, 60),
    "nobel_laureate": ("world_gk", {"en": "Which of these people received a Nobel Prize first?",
                                    "ta": "இவர்களுள் முதலில் நோபல் பரிசு பெற்றவர் யார்?",
                                    "te": "వీరిలో మొదట నోబెల్ బహుమతి పొందినది ఎవరు?",
                                    "hi": "इनमें से किसे सबसे पहले नोबेल पुरस्कार मिला?"}, 100),
}
FIRST_FACT = {"en": "{list}. The earliest is {ans}.", "ta": "{list}. இவற்றுள் முதலாவது: {ans}.",
              "te": "{list}. వీటిలో మొదటిది: {ans}.", "hi": "{list}। इनमें सबसे पहले: {ans}।"}

TWO_STEP = {
    "capital": ({"en": "What is the capital of the country in which {x} is located?",
                 "ta": "{x} அமைந்துள்ள நாட்டின் தலைநகரம் எது?", "te": "{x} ఉన్న దేశ రాజధాని ఏది?",
                 "hi": "{x} जिस देश में है, उसकी राजधानी क्या है?"},
                {"en": "{x} is in {country}, whose capital is {ans}.", "ta": "{x} {country} நாட்டில் உள்ளது; அதன் தலைநகரம் {ans}.",
                 "te": "{x} {country}లో ఉంది; దాని రాజధాని {ans}.", "hi": "{x} {country} में है, जिसकी राजधानी {ans} है।"}),
    "currency": ({"en": "Which currency is used in the country in which {x} is located?",
                  "ta": "{x} அமைந்துள்ள நாட்டின் நாணயம் எது?", "te": "{x} ఉన్న దేశ కరెన్సీ ఏది?",
                  "hi": "{x} जिस देश में है, वहाँ की मुद्रा क्या है?"},
                 {"en": "{x} is in {country}, whose currency is the {ans}.", "ta": "{x} {country} நாட்டில் உள்ளது; அதன் நாணயம் {ans}.",
                  "te": "{x} {country}లో ఉంది; దాని కరెన్సీ {ans}.", "hi": "{x} {country} में है, जिसकी मुद्रा {ans} है।"}),
}


def _fmt_num(v: float) -> str:
    return f"{v:,.0f}" if v >= 100 else f"{v:,.1f}"


def reasoning_content(datasets: Path) -> tuple[list[dict], list[dict], dict]:
    """(questions, facts, counts per kind) for the Advanced comparison, chronology and two-step questions."""
    raw = _load(datasets / "wikidata.json.gz")
    if not raw:
        return [], [], {}
    labels, tables = raw["labels"], raw["tables"]

    def names(eid: str) -> dict | None:
        """Labels per language; English required. Missing languages are filled by machine
        translation later (translate_content.py), or the item is left out of the app."""
        got = {lang: n for lang in LANGS if (n := labels.get(eid, {}).get(lang)) and not (n.startswith("Q") and n[1:].isdigit())}
        return got if "en" in got else None

    def single(table: str, col: str, floor: int) -> dict:
        """item -> (value, sitelinks, names) for items with exactly one value and labels in every language."""
        values, sl = defaultdict(set), {}
        for row in tables.get(table, []):
            if row.get(col) is not None:
                values[row["item"]].add(row[col])
                sl[row["item"]] = max(sl.get(row["item"], 0), int(row.get("sl", 0)))
        out = {}
        for item, vs in values.items():
            if len(vs) == 1 and sl[item] >= floor and (n := names(item)):
                out[item] = (next(iter(vs)), sl[item], n)
        # Two items sharing an English label can't be told apart in a question.
        seen = defaultdict(list)
        for item, (_, _, n) in out.items():
            seen[_norm(n["en"])].append(item)
        return {i: v for i, v in out.items() if len(seen[_norm(v[2]["en"])]) == 1}

    questions, facts, counts = [], [], defaultdict(int)

    def emit(kind: str, category: str, q_texts: dict, answer: dict, others: list[dict], fact_texts: dict,
             difficulty: str = "HARD"):
        fact_texts = {lang: t for lang, t in fact_texts.items() if t is not None}
        cap = lambda n: {**n, "en": n["en"][:1].upper() + n["en"][1:]}  # "technetium" as an option reads "Technetium"
        answer, others = cap(answer), [cap(o) for o in others]
        q = _mcq("wdr", category, difficulty, q_texts["en"], [answer["en"]] + [o["en"] for o in others], answer["en"],
                 WD_SOURCE, explanation=fact_texts["en"])
        if not q:
            return
        order = [q[f"option{L}En"] for L in "ABCD"]
        for lang in ("ta", "te", "hi"):
            if lang not in fact_texts or lang not in q_texts:
                continue  # some label missing: the whole item goes to machine translation
            localized = dict(zip([answer["en"]] + [o["en"] for o in others], [answer[lang]] + [o[lang] for o in others]))
            opts = [localized[o] for o in order]
            if len({_unorm(o) for o in opts}) != 4:
                continue
            L = lang.capitalize()
            q[f"question{L}"] = q_texts[lang]
            for letter, o in zip("ABCD", opts):
                q[f"option{letter}{L}"] = o
            q[f"explanation{L}"] = fact_texts[lang]
        questions.append(q)
        facts.append({"id": "fact_wdr_" + q["id"][len("q_ds_wdr_"):], "categoryId": category, "difficulty": difficulty,
                      "sourceReference": WD_SOURCE,
                      **{f"text{lang.capitalize()}": fact_texts[lang] for lang in fact_texts}})
        counts[kind] += 1

    # 1. Which is the longest / highest / largest / tallest of four, with close values.
    for table, (col, unit, div, category, q_texts, floor) in MEASURES.items():
        items = single(table, col, floor)
        ranked = sorted(((float(v) / div, n) for v, _, n in items.values()), key=lambda x: -x[0])
        rnd = random.Random(table)
        used = Counter()
        for i in range(len(ranked) - 3):
            top, rest = ranked[i], ranked[i + 1:i + 12]
            # The winner must lead by 5-30%: close enough to need real knowledge, far enough that
            # differences between sources can't flip the answer.
            min_gap = 1.05
            pool = [r for r in rest if min_gap <= top[0] / max(r[0], 1e-9) <= 1.3 and used[r[1]["en"]] < 2]
            if len(pool) < 3 or used[top[1]["en"]] >= 2:
                continue
            others = rnd.sample(pool, 3)
            group = [top] + others
            for g in group:
                used[g[1]["en"]] += 1
            langs = [lang for lang in LANGS if all(lang in g[1] for g in group)]
            listing = {lang: ", ".join(f"{n[lang]} ({_fmt_num(v)} {unit[lang]})" for v, n in sorted(group, key=lambda x: x[1]["en"]))
                       for lang in langs}
            fact_texts = {lang: MEASURE_FACT[lang].format(list=listing[lang], adj=MEASURE_ADJ[table][lang], ans=top[1][lang])
                          for lang in langs}
            emit("compare", category, q_texts, top[1], [o[1] for o in others], fact_texts)

    # 2. Which came first, among four events within a few decades of each other.
    for table, (category, q_texts, floor) in FIRSTS.items():
        items = single(table, "year", floor)
        dated = sorted(((int(v), n) for v, _, n in items.values() if str(v).lstrip("-").isdigit()), key=lambda x: x[0])
        rnd = random.Random(table)
        used = Counter()
        for i in range(len(dated) - 3):
            first = dated[i]
            # Within 40 years of each other, and the earliest at least 3 years ahead of the rest.
            pool = [d for d in dated[i + 1:i + 60] if 3 <= d[0] - first[0] <= 40 and used[d[1]["en"]] < 2]
            if len(pool) < 3 or used[first[1]["en"]] >= 2:
                continue
            others = rnd.sample(pool, 3)
            group = [first] + others
            for g in group:
                used[g[1]["en"]] += 1
            langs = [lang for lang in LANGS if all(lang in g[1] for g in group)]
            listing = {lang: ", ".join(f"{n[lang]} ({y})" for y, n in sorted(group, key=lambda x: x[1]["en"])) for lang in langs}
            fact_texts = {lang: FIRST_FACT[lang].format(list=listing[lang], ans=first[1][lang]) for lang in langs}
            emit("chronology", category, q_texts, first[1], [o[1] for o in others], fact_texts)

    # 3. Two steps: place -> country -> capital or currency.
    capital = {i: v for i, v in single("country_capital", "capital", 0).items()}
    currency = {i: v for i, v in single("country_currency", "currency", 0).items()}
    continent = {i: v[0] for i, v in single("country_continent", "continent", 0).items()}
    country_names = {i: n for i in set(capital) | set(currency) if (n := names(i))}
    target_names = {}
    for table in (capital, currency):
        for _, (v, _, _) in table.items():
            target_names[v] = names(v)
    capital_ids = {v for v, _, _ in capital.values()}
    for kind, table in (("capital", capital), ("currency", currency)):
        q_fmt, fact_fmt = TWO_STEP[kind]
        by_continent = defaultdict(set)
        for c, (v, _, _) in table.items():
            if target_names.get(v):
                by_continent[continent.get(c)].add(v)
        shared = Counter(v for v, _, _ in table.values())  # e.g. the euro: shared answers make easy guesses
        for source, floor in (("city_country", 60), ("unesco_site", 60)):
            places = single(source, "country", floor)
            for place, (country, _, pn) in places.items():
                if country not in table or country not in country_names:
                    continue
                ans = table[country][0]
                if kind == "capital" and place in capital_ids:
                    continue  # the place is itself a capital: one step, not two
                if kind == "currency" and shared[ans] > 3:
                    continue
                if not target_names.get(ans):
                    continue
                rnd = random.Random(place + kind)
                near = sorted(by_continent.get(continent.get(country), set()) - {ans})
                far = sorted({v for vs in by_continent.values() for v in vs} - {ans} - set(near))
                pool = near if len(near) >= 3 else near + far
                if len(pool) < 3:
                    continue
                others = [target_names[v] for v in rnd.sample(pool, 3)]
                cn = country_names[country]
                langs = [lang for lang in LANGS if all(lang in n for n in [pn, cn, target_names[ans]] + others)]
                q_texts = {lang: q_fmt[lang].format(x=pn[lang]) for lang in langs}
                fact_texts = {lang: fact_fmt[lang].format(x=pn[lang], country=cn[lang], ans=target_names[ans][lang]) for lang in langs}
                # Two steps, but both are usually well known: Intermediate, not Advanced.
                emit(f"two-step {kind}", "world_gk", q_texts, target_names[ans], others, fact_texts, "MEDIUM")
    return questions, facts, dict(counts)
