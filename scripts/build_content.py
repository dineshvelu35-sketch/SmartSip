#!/usr/bin/env python3
"""
build_content.py
=================
Merges the hand-authored staging files in content_src/*.json into the final,
flat-array JSON files that DatabaseSeeder.importJsonFile() expects under
app/src/main/assets/content/. Also programmatically generates mock_tests.json
by sampling from the merged question pool (rather than hand-curating question
IDs, which would be error-prone).

Run with: python3 -I scripts/build_content.py
(The -I flag is recommended since this reads files from a fresh checkout.)

This script is intentionally dependency-free (stdlib only) so it can run
anywhere, including inside GitHub Actions CI as a pre-build content-integrity
gate before Gradle even starts.

Exit code is non-zero if any validation check fails, so CI can fail fast on a
broken content pack rather than shipping a broken APK.
"""
from __future__ import annotations

import json
import random
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "content_src"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "content"
# Generated from content_src/datasets/*.json.gz on every build; not committed (see .gitignore).
DATASET_ASSETS = ROOT / "app" / "src" / "main" / "assets" / "content_datasets"
DAILY_DATASET_FACTS = 3650
DATASET_CHUNK = 5000

# Loaded by path: `python3 -I` leaves the script's own folder off sys.path.
import importlib.util as _ilu
from collections import defaultdict


def _load_sibling(name: str):
    spec = _ilu.spec_from_file_location(name, Path(__file__).resolve().parent / f"{name}.py")
    module = _ilu.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


dataset_content = _load_sibling("dataset_content")
BUILD = Path(__file__).resolve().parent.parent / "build"

VALID_DIFFICULTIES = {"EASY", "MEDIUM", "HARD"}
VALID_QUESTION_TYPES = {"STANDARD_MCQ", "TRUE_FALSE", "PICTURE_MCQ", "RAPID_FIRE"}
MONTH_DAY_RE = re.compile(r"^\d{2}-\d{2}$")

errors: list[str] = []
warnings: list[str] = []


def fail(msg: str) -> None:
    errors.append(msg)


def warn(msg: str) -> None:
    warnings.append(msg)


def load_json(path: Path):
    with path.open(encoding="utf-8") as f:
        return json.load(f)


def write_audit(shipped: list[dict], pending: list[dict], validation: dict, reasoning: dict, memories: dict, tc) -> None:
    """docs/content_audit.md: what ships, what waits for translation, and what the checks removed."""
    levels = ("EASY", "MEDIUM", "HARD")
    names = {"EASY": "Beginner", "MEDIUM": "Intermediate", "HARD": "Advanced"}

    def source(q: dict) -> str:
        ref = q.get("sourceReference") or ""
        if not dataset_content.is_dataset(q):
            return "SmartSip curated"
        if q["id"].startswith("q_ds_wdr_"):
            return "Wikidata reasoning"
        return ref.split(" (")[0]

    def table(items: list[dict]) -> list[str]:
        counts: dict = defaultdict(lambda: defaultdict(int))
        for q in items:
            if "questionEn" in q:
                counts[source(q)][q["difficulty"]] += 1
        rows = ["| Source | " + " | ".join(names[l] for l in levels) + " | Total |", "|---|" + "---:|" * 4]
        for src in sorted(counts):
            c = counts[src]
            rows.append(f"| {src} | " + " | ".join(str(c[l]) for l in levels) + f" | {sum(c.values())} |")
        tot = {l: sum(c[l] for c in counts.values()) for l in levels}
        rows.append("| **All** | " + " | ".join(f"**{tot[l]}**" for l in levels) + f" | **{sum(tot.values())}** |")
        return rows

    lines = [
        "# SmartSip content audit",
        "",
        "Written by `scripts/build_content.py` on every build. Numbers are from the last build.",
        "",
        "## Rules",
        "",
        "- **Four languages or nothing.** Every question (with all options and the explanation) and every fact in the "
        "app reads in English, Tamil, Telugu and Hindi. Dataset items still missing a language wait in "
        "`build/translation_candidates.json` and are not shipped.",
        "- **Translations** come from Wikidata labels and hand-written sentence templates where possible, otherwise "
        "from IndicTrans2. A machine translation is used only if it keeps every number, is in the right script, "
        f"and translating it back to English scores at least {tc.MIN_SCORE} chrF against the source.",
        "- **Answers** of capital, currency, chemical symbol, author and painter questions are checked against "
        "Wikidata; a question whose answer disagrees, or where a wrong option is also right, is dropped. The same "
        "question with different answers in two sources is dropped unless Wikidata settles it. Options that point "
        "at other options (\"All of the above\", \"A and B\") are dropped because options are shuffled.",
        "- **Uniqueness**: exact repeats and questions with the same answer and mostly the same words are dropped.",
        "- **Advanced** needs more than one remembered fact: comparing four close values, ordering four events "
        "within a few decades, multi-step problems (MMLU-Pro STEM sets, MMLU maths and statistics) or "
        "university and professional level subjects. Recalling one fact is Intermediate at most, however obscure.",
        "",
        "## Questions in the app",
        "",
        *table(shipped),
        "",
        "## Waiting for translation",
        "",
        *table(pending),
        "",
        "## Checks",
        "",
        *[f"- {k}: {v}" for k, v in sorted(validation.items())],
        *[f"- Wikidata reasoning questions generated, {k}: {v}" for k, v in sorted(reasoning.items())],
        "",
        "## Translation memory",
        "",
    ]
    for lang, memory in memories.items():
        scores = [e.get("s", 0) for e in memory.values() if e.get("t")]
        usable = sum(1 for e in memory.values() if tc.usable(e))
        failed = sum(1 for e in memory.values() if not e.get("t"))
        median = sorted(scores)[len(scores) // 2] if scores else 0
        lines.append(f"- {lang}: {len(memory)} texts, {usable} usable, {failed} failed basic checks, "
                     f"median back-translation score {median}")
    (ROOT / "docs").mkdir(exist_ok=True)
    (ROOT / "docs" / "content_audit.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("wrote docs/content_audit.md")


def main() -> int:
    ASSETS.mkdir(parents=True, exist_ok=True)

    # ---- 1. Categories (already final-shaped; just validate + pass through) ----
    categories_path = ASSETS / "categories.json"
    categories = load_json(categories_path)
    category_ids = {c["id"] for c in categories}
    if len(category_ids) != len(categories):
        fail("categories.json contains duplicate category ids")
    if len(categories) != 30:
        warn(f"Expected 30 categories (spec section 8), found {len(categories)}")

    # ---- 2. Merge facts + questions from all content_src/batch*.json ----
    batch_files = sorted(SRC.glob("batch*.json"))
    if not batch_files:
        fail("No content_src/batch*.json files found")

    all_facts: list[dict] = []
    all_questions: list[dict] = []
    seen_ids: set[str] = set()

    for bf in batch_files:
        data = load_json(bf)
        for fact in data.get("facts", []):
            if fact["id"] in seen_ids:
                fail(f"Duplicate id '{fact['id']}' (fact, in {bf.name})")
            seen_ids.add(fact["id"])
            if fact["categoryId"] not in category_ids:
                fail(f"Fact '{fact['id']}' references unknown categoryId '{fact['categoryId']}'")
            if not fact.get("textEn", "").strip():
                fail(f"Fact '{fact['id']}' has blank textEn")
            if fact.get("difficulty", "EASY") not in VALID_DIFFICULTIES:
                fail(f"Fact '{fact['id']}' has invalid difficulty '{fact.get('difficulty')}'")
            all_facts.append(fact)

        for q in data.get("questions", []):
            if q["id"] in seen_ids:
                fail(f"Duplicate id '{q['id']}' (question, in {bf.name})")
            seen_ids.add(q["id"])
            if q["categoryId"] not in category_ids:
                fail(f"Question '{q['id']}' references unknown categoryId '{q['categoryId']}'")
            qtype = q.get("type", "STANDARD_MCQ")
            if qtype not in VALID_QUESTION_TYPES:
                fail(f"Question '{q['id']}' has invalid type '{qtype}'")
            if q.get("difficulty", "EASY") not in VALID_DIFFICULTIES:
                fail(f"Question '{q['id']}' has invalid difficulty '{q.get('difficulty')}'")
            idx = q.get("correctOptionIndex")
            if not isinstance(idx, int) or not (0 <= idx <= 3):
                fail(f"Question '{q['id']}' has out-of-range correctOptionIndex {idx}")
            if not q.get("questionEn", "").strip():
                fail(f"Question '{q['id']}' has blank questionEn")
            if qtype == "TRUE_FALSE":
                if idx not in (0, 1):
                    fail(f"TRUE_FALSE question '{q['id']}' correctOptionIndex must be 0 or 1, got {idx}")
            else:
                for opt in ("optionAEn", "optionBEn", "optionCEn", "optionDEn"):
                    if not q.get(opt, "").strip():
                        fail(f"Question '{q['id']}' has blank {opt}")
            if qtype == "PICTURE_MCQ" and not q.get("imageAssetName", "").strip():
                fail(f"PICTURE_MCQ question '{q['id']}' has no imageAssetName")
            all_questions.append(q)


    # ---- 2a. Open dataset questions (see scripts/dataset_content.py) ----
    ds = SRC / "datasets"
    qasc_qs, qasc_facts = dataset_content.qasc_questions_and_facts(ds)
    wd_facts, wd_questions, wd_stats = dataset_content.wikidata_content(ds, DAILY_DATASET_FACTS)
    wdr_questions, wdr_facts, wdr_counts = dataset_content.reasoning_content(ds)
    wd_facts = wdr_facts + wd_facts
    aptitude_questions, aptitude_facts = _load_sibling("aptitude_content").aptitude_content()
    for problem in _load_sibling("check_aptitude").check(aptitude_questions):
        fail(f"Aptitude: {problem}")
    wd_facts = aptitude_facts + wd_facts
    dataset_q_lists = {
        "Aptitude (generated)": aptitude_questions,
        "Wikidata reasoning": wdr_questions,
        "Wikidata": wd_questions,
        "MMLU-Pro": dataset_content.mmlu_pro_questions(ds),
        "Open Trivia DB": dataset_content.opentdb_questions(ds),
        "OpenTriviaQA": dataset_content.opentriviaqa_questions(ds),
        "MMLU": dataset_content.mmlu_questions(ds),
        "AI2 ARC": dataset_content.arc_questions(ds),
        "QASC": qasc_qs,
        "AI4Bharat MILU": dataset_content.milu_questions(ds),
    }
    # Answer checks against Wikidata, conflicting sources, English-only wording (validate_content.py).
    validate_content = _load_sibling("validate_content")
    wd_index = validate_content.wikidata_index(dataset_content._load(ds / "wikidata.json.gz"))
    checked, validation_report = validate_content.validate([q for qs in dataset_q_lists.values() for q in qs], wd_index)
    for q in all_questions:  # our own questions: reported, not dropped, so a person decides
        verdict = validate_content.check_answer(q, wd_index)
        if verdict:
            validation_report[f"curated, checked against Wikidata: {verdict}"] = \
                validation_report.get(f"curated, checked against Wikidata: {verdict}", 0) + 1
            if verdict != "ok":
                warn(f"Curated question {q['id']} looks {verdict} per Wikidata: {q['questionEn']}")
    keep_ids = {q["id"] for q in checked}
    dataset_q_lists = {name: [q for q in qs if q["id"] in keep_ids] for name, qs in dataset_q_lists.items()}
    # Machine translations of English-only items (scripts/translate_content.py).
    translate_content = _load_sibling("translate_content")
    memories = {lang: translate_content.load_memory(lang) for lang in ("ta", "te", "hi")}
    translated = translate_content.apply([q for qs in dataset_q_lists.values() for q in qs], memories)
    translated += translate_content.apply(wd_facts + qasc_facts, memories)
    for name, qs in dataset_q_lists.items():
        for q in qs:
            if q["id"] in seen_ids:
                continue  # the same question listed twice in its source
            seen_ids.add(q["id"])
            all_questions.append(q)

    # ---- 2b. Quality gates: duplicates, option sanity, translation completeness ----
    import re as _re
    norm = lambda t: _re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
    seen_q, seen_f, dropped = set(), set(), []
    clean_q = []
    for q in all_questions:
        q.setdefault("type", "STANDARD_MCQ")
        # Generic wording ("Which of these mountains is the highest?") repeats with other options.
        options = "|".join(sorted(norm(q.get(f"option{L}En") or "") for L in "ABCD"))
        key = norm(q["questionEn"]) + "|" + str(q.get("imageAssetName", "")) + "|" + options
        if key in seen_q:
            dropped.append(("question", q["id"])); continue
        seen_q.add(key)
        if q["type"] != "TRUE_FALSE":
            opts = [norm(q[f"option{L}En"]) for L in "ABCD"]
            if len(set(opts)) != 4:
                fail(f"Question '{q['id']}' has duplicate answer options")
        for lang in ("Ta", "Te", "Hi"):
            if dataset_content.is_dataset(q):
                break  # dataset items are English (or single-language) only
            if not q.get(f"question{lang}", "").strip():
                fail(f"Question '{q['id']}' missing question{lang}")
            if not q.get(f"explanation{lang}", "").strip() and q.get("explanationEn"):
                fail(f"Question '{q['id']}' missing explanation{lang}")
            n = 2 if q["type"] == "TRUE_FALSE" else 4
            for L in "ABCD"[:n]:
                if not str(q.get(f"option{L}{lang}", "")).strip():
                    fail(f"Question '{q['id']}' missing option{L}{lang}")
            q.setdefault(f"status{lang}", "machine_assisted_unverified")
        clean_q.append(q)
    clean_f = []
    for f in all_facts:
        key = norm(f["textEn"])
        if key in seen_f:
            dropped.append(("fact", f["id"])); continue
        seen_f.add(key)
        for lang in ("Ta", "Te", "Hi"):
            if not f.get(f"text{lang}", "").strip():
                fail(f"Fact '{f['id']}' missing text{lang}")
            f.setdefault(f"status{lang}", "machine_assisted_unverified")
        clean_f.append(f)
    all_questions, all_facts = clean_q, clean_f

    # ---- 2c. Same fact, different wording (spec: no overlapping questions) ----
    # Two MCQs with the same correct answer whose question words overlap, or two True/False
    # statements that mostly share their words, test the same fact. The later one (in batch
    # order) is dropped. Pairs reviewed by hand as genuinely different facts are listed here.
    distinct_fact_pairs = {
        frozenset(("q_national_symbols_a10_06", "q_books_authors_a5_09")),   # song author vs novel author
        frozenset(("q_indian_history_a1_14", "q_ap_telangana_gk_a8_12")),    # Fatehpur Sikri vs Charminar
    }
    stop = set("the a an of in is was which what who whom to by for on at and or as with from that this "
               "its it be are were has have had does did do known called first name".split())

    def words(text: str) -> set:
        return {w for w in norm(text).split() if w not in stop and len(w) > 1}

    def correct_answer(q: dict):
        if q["type"] == "TRUE_FALSE":
            return None
        return norm(q[f"option{'ABCD'[q['correctOptionIndex']]}En"])

    # Indexed by (answer, word): only questions sharing a word with the same answer are compared,
    # which keeps this fast with tens of thousands of questions.
    from collections import defaultdict
    index: dict = defaultdict(list)
    kept_q = []
    for q in all_questions:
        w, ans = words(q["questionEn"]), correct_answer(q)
        group = "TF" if ans is None else ans
        generated = ("q_ds_wd", "q_reasoning_gen_")
        family = next((g for g in generated if q["id"].startswith(g)), None)
        threshold = 0.5 if ans is None else 0.3
        seen_peer, clash = set(), None
        for token in w:
            for pid, pw in index[(group, token)]:
                if pid in seen_peer or (family and pid.startswith(family)):
                    continue  # template questions about different items only look alike
                seen_peer.add(pid)
                if len(w & pw) / max(1, len(w | pw)) >= threshold and frozenset((pid, q["id"])) not in distinct_fact_pairs:
                    clash = pid
                    break
            if clash:
                break
        if clash is not None and not q.get("imageAssetName"):
            dropped.append(("question", q["id"]))
            continue
        for token in w:
            index[(group, token)].append((q["id"], w))
        kept_q.append(q)
    # Same wording, whatever the answer. QASC in particular asks one fact several ways ("What can
    # uneven heating of the earth's surface cause?" / "Uneven heating on the Earth's surface can
    # cause what?") with different keyed answers, which plays as a repeat and looks contradictory.
    # Questions made of symbols (formal logic, formulas) are left out: their words alone match.
    reworded: dict = defaultdict(list)
    kept_q2 = []
    generated = ("q_ds_wd_", "q_reasoning")
    question_words = stop | set("how when where why whose these those been can will would could should "
                                "following true false not doing done does".split())
    def stem(t: str) -> str:  # "babies" -> "baby", "deserts" -> "desert": enough for comparing answers
        return t[:-3] + "y" if t.endswith("ies") and len(t) > 4 else t[:-1] if t.endswith("s") and len(t) > 3 else t

    def answer_words(q: dict) -> set:
        if q["type"] == "TRUE_FALSE":
            return set()
        return {stem(t) for t in norm(q[f"option{'ABCD'[q['correctOptionIndex']]}En"]).split() if t not in question_words}

    def same_question(a: dict, aw: set, b: dict, bw: set) -> bool:
        # Identical words ask the same thing whatever the key says. Nearly identical words count
        # only when the answers also overlap ("damage to buildings" / "extensive damage") or a
        # True/False statement contains the other's answer: "Which noble gas is most abundant
        # in the air?" and "Which gas is most abundant in the air?" are different questions.
        if aw == bw:
            return True
        if len(aw & bw) / len(aw | bw) < 0.75:
            return False
        xa, xb = answer_words(a), answer_words(b)
        if xa and xb:
            return bool(xa & xb)
        statement, other = (a, xb) if a["type"] == "TRUE_FALSE" else (b, xa)
        return bool(other) and other <= {stem(t) for t in norm(statement["questionEn"]).split()}

    for q in kept_q:
        # Numbers stay in: "1, 4, 9, 16" and "2, 4, 8, 16" are different series.
        w = {t for t in norm(q["questionEn"]).split() if t not in question_words and (len(t) > 1 or t.isdigit())}
        symbolic = len(re.findall(r"[^\w\s.,?'\"()-]", q["questionEn"])) > 6
        family = next((g for g in generated if q["id"].startswith(g)), None)
        clash = None
        if len(w) >= 3 and not symbolic and not q.get("imageAssetName"):
            seen = set()
            for token in w:
                for pid, pw, peer in reworded[token]:
                    if pid in seen or (family and pid.startswith(family)):
                        continue
                    seen.add(pid)
                    if same_question(q, w, peer, pw):
                        clash = pid
                        break
                if clash:
                    break
        if clash:
            dropped.append(("question", q["id"]))
            continue
        if len(w) >= 3 and not symbolic:
            for token in w:
                if len(reworded[token]) < 400:  # very common words add nothing but time
                    reworded[token].append((q["id"], w, q))
        kept_q2.append(q)
    kept_q = kept_q2
    kept_f, fact_words = [], []
    for f in all_facts:
        w = words(f["textEn"])
        if any(len(w & pw) / max(1, len(w | pw)) >= 0.7 for pw in fact_words):
            dropped.append(("fact", f["id"]))
            continue
        fact_words.append(w)
        kept_f.append(f)
    all_questions, all_facts = kept_q, kept_f

    # Wikidata facts come from fixed templates, so exact-text duplicates are the only kind
    # possible (pairwise similarity over ~100k items would also be far too slow).
    question_facts = dataset_content.facts_from_questions(all_questions)
    learnclash = dataset_content.learnclash_facts(ds)
    translated += translate_content.apply(learnclash, memories)
    fact_sources = {"Wikidata": wd_facts, "QASC science facts": qasc_facts, "LearnClash": learnclash,
                    "From quiz questions": question_facts}
    seen_text = {norm(f["textEn"]) for f in all_facts}
    dataset_facts = []
    for f in wd_facts + qasc_facts + learnclash + question_facts:
        key = norm(f["textEn"])
        if key in seen_text or f["id"] in seen_ids:
            continue
        seen_text.add(key)
        seen_ids.add(f["id"])
        dataset_facts.append(f)
    # ---- 2d. Four languages or nothing ----
    # Every question and fact in the app must read fully in English, Tamil, Telugu and Hindi.
    # Dataset items still missing a language are listed for translate_content.py and left out.
    def complete(item: dict) -> bool:
        field = "question" if "questionEn" in item else "text"
        return all((item.get(f"{field}{L}") or "").strip() for L in ("Ta", "Te", "Hi"))

    BUILD.mkdir(exist_ok=True)
    candidates = [{k: v for k, v in it.items() if not k.startswith("_")}
                  for it in all_questions + dataset_facts
                  if dataset_content.is_dataset(it) and not complete(it) and not it.get("_englishOnly")
                  and not it["id"].startswith("fact_q_")]
    with (BUILD / "translation_candidates.json").open("w", encoding="utf-8") as fh:
        json.dump(candidates, fh, ensure_ascii=False, separators=(",", ":"))
    gate = defaultdict(int)
    for it in all_questions + dataset_facts:
        if dataset_content.is_dataset(it) and not complete(it):
            gate["English-only wording" if it.get("_englishOnly") else "not yet translated"] += 1
    all_questions = [q for q in all_questions if not dataset_content.is_dataset(q) or complete(q)]
    dataset_facts = [f for f in dataset_facts if complete(f)]
    for q in all_questions:
        q.pop("_englishOnly", None)
    print(f"Left out until translated: {dict(gate)} ({len(candidates)} listed in build/translation_candidates.json)")
    print(f"Machine translations applied: {translated} item-languages "
          f"(memory sizes: {', '.join(f'{k} {len(v)}' for k, v in memories.items())})")
    if dropped:
        print(f"NOTE: dropped {len(dropped)} duplicate items (exact or same fact)")

    # Did You Know rotation order: batch order, so facts added later are appended and never
    # reshuffle the days already in the current cycle (see ContentRepository.getDailyFactForDate).
    position = 0
    for f in all_facts + dataset_facts:
        if f.get("isDailyFact"):
            position += 1
            f["dayOfYear"] = position

    # ---- 3. Historical events ----
    he_path = SRC / "historical_events.json"
    all_events: list[dict] = []
    if he_path.exists():
        he_data = load_json(he_path)
        for ev in he_data.get("historicalEvents", []):
            if ev["id"] in seen_ids:
                fail(f"Duplicate id '{ev['id']}' (historical event)")
            seen_ids.add(ev["id"])
            if not MONTH_DAY_RE.match(ev.get("monthDay", "")):
                fail(f"Historical event '{ev['id']}' has invalid monthDay '{ev.get('monthDay')}' (expected MM-dd)")
            if ev.get("category") and ev["category"] not in category_ids:
                fail(f"Historical event '{ev['id']}' references unknown category '{ev['category']}'")
            if not ev.get("titleEn", "").strip() or not ev.get("descriptionEn", "").strip():
                fail(f"Historical event '{ev['id']}' has blank titleEn/descriptionEn")
            all_events.append(ev)
    else:
        warn("content_src/historical_events.json not found; skipping")

    # ---- 4. Word of the Day ----
    wod_files = sorted(SRC.glob("word_of_day*.json"))
    all_words: list[dict] = []
    if wod_files:
        wod_data = [w for wf in wod_files for w in load_json(wf)]
        for w in wod_data:
            for lang in ("Ta", "Te", "Hi"):
                w.setdefault(f"status{lang}", "machine_assisted_unverified")
            if w["id"] in seen_ids:
                fail(f"Duplicate id '{w['id']}' (word of day)")
            seen_ids.add(w["id"])
            for field in ("wordEn", "pronunciation", "meaningEn", "exampleEn", "meaningTa", "meaningTe", "meaningHi"):
                if not str(w.get(field, "")).strip():
                    fail(f"Word of day '{w['id']}' has blank {field}")
            all_words.append(w)
        spellings = [w["wordEn"].strip().lower() for w in all_words]
        for dup in sorted({x for x in spellings if spellings.count(x) > 1}):
            fail(f"Word of the Day '{dup}' appears more than once")
        if sorted(w["dayIndex"] for w in all_words) != list(range(1, len(all_words) + 1)):
            fail("Word of the Day dayIndex values must be exactly 1..N with no gaps or repeats")
    else:
        warn("content_src/word_of_day.json not found; skipping")

    if errors:
        print("VALIDATION FAILED before mock-test generation:")
        for e in errors:
            print("  -", e)
        return 1

    # ---- 5. Generate mock_tests.json by sampling the question pool ----
    # Mock tests draw only from STANDARD_MCQ and TRUE_FALSE questions (the
    # "traditional quiz" formats); RAPID_FIRE and PICTURE_MCQ stay exclusive
    # to their own dedicated quiz modes per spec section 7.
    mock_pool = [q for q in all_questions if q.get("type", "STANDARD_MCQ") in ("STANDARD_MCQ", "TRUE_FALSE")
                 and not dataset_content.is_dataset(q)]
    rng = random.Random(42)  # deterministic across rebuilds
    NUM_MOCK_TESTS = 20
    TEST_LENGTH = 10
    mock_tests = []
    if len(mock_pool) < TEST_LENGTH:
        warn(f"Only {len(mock_pool)} eligible questions for mock tests; reducing test length")
    length = min(TEST_LENGTH, len(mock_pool)) if mock_pool else 0
    difficulty_cycle = ["EASY", "MEDIUM", "HARD", "MIXED"]
    for i in range(1, NUM_MOCK_TESTS + 1):
        if length == 0:
            break
        sampled = rng.sample(mock_pool, length)
        mock_tests.append({
            "id": f"mock_test_{i:02d}",
            "titleEn": f"Mock Test {i}",
            "length": length,
            "difficulty": difficulty_cycle[(i - 1) % len(difficulty_cycle)],
            "questionIds": [q["id"] for q in sampled],
        })

    # ---- 6. Write final flat-array asset files ----
    def write_array(name: str, items: list[dict]) -> None:
        out_path = ASSETS / name
        with out_path.open("w", encoding="utf-8") as f:
            json.dump(items, f, ensure_ascii=False, indent=None, separators=(",", ":"))
        print(f"wrote {out_path.relative_to(ROOT)} ({len(items)} items)")

    write_array("facts.json", all_facts)
    curated_questions = [q for q in all_questions if not dataset_content.is_dataset(q)]
    dataset_questions = [q for q in all_questions if dataset_content.is_dataset(q)]
    write_array("questions.json", curated_questions)
    write_array("historical_events.json", all_events)
    write_array("word_of_day.json", all_words)
    write_array("mock_tests.json", mock_tests)
    DATASET_ASSETS.mkdir(parents=True, exist_ok=True)
    for old_chunk in DATASET_ASSETS.glob("*.json"):
        old_chunk.unlink()
    def write_chunks(prefix: str, items: list[dict]) -> None:
        for n in range(0, len(items), DATASET_CHUNK):
            chunk = [{k: v for k, v in it.items() if v is not None} for it in items[n:n + DATASET_CHUNK]]
            with (DATASET_ASSETS / f"{prefix}_{n // DATASET_CHUNK + 1:03d}.json").open("w", encoding="utf-8") as fh:
                json.dump(chunk, fh, ensure_ascii=False, separators=(",", ":"))
    # Fields the app's JSON models require (ContentJsonModels.kt); a missing one stops the import.
    for f in dataset_facts:
        f.setdefault("isDailyFact", False)
    required = {"facts": ("id", "categoryId", "isDailyFact", "textEn"),
                "questions": ("id", "categoryId", "correctOptionIndex", "questionEn",
                              "optionAEn", "optionBEn", "optionCEn", "optionDEn")}
    for kind, items in (("facts", all_facts + dataset_facts), ("questions", all_questions)):
        for it in items:
            missing = [k for k in required[kind] if it.get(k) is None]
            if missing:
                fail(f"{kind[:-1]} '{it.get('id')}' lacks {missing}")
    if errors:
        print("VALIDATION FAILED:")
        for e in errors:
            print("  -", e)
        return 1
    write_chunks("questions_ds", dataset_questions)
    write_chunks("facts_ds", dataset_facts)
    if dataset_facts or dataset_questions:
        import zlib
        crc = 0
        for chunk_file in sorted(DATASET_ASSETS.glob("*.json")):
            crc = zlib.crc32(chunk_file.read_bytes(), crc)
        # The app re-imports the pack whenever this checksum changes (DatabaseSeeder).
        (DATASET_ASSETS / "version.txt").write_text(str(crc & 0x7FFFFFFF))
    else:
        (DATASET_ASSETS / "version.txt").unlink(missing_ok=True)
    print(f"wrote {len(dataset_questions)} questions and {len(dataset_facts)} facts to {DATASET_ASSETS.relative_to(ROOT)}")
    # Items dropped as duplicates may already be on devices from an earlier pack; the seeder
    # deletes these ids so they leave the quiz and fact pools after an update.
    retired = {"questionIds": sorted(i for t, i in dropped if t == "question"),
               "factIds": sorted(i for t, i in dropped if t == "fact")}
    with (ASSETS / "retired.json").open("w", encoding="utf-8") as f:
        json.dump(retired, f, separators=(",", ":"))
    print(f"wrote retired.json ({len(retired['questionIds'])} questions, {len(retired['factIds'])} facts)")

    # ---- 7. Summary report ----
    def lang_coverage(items: list[dict], base_field: str) -> dict:
        total = len(items)
        cov = {}
        for lang, field in (("ta", f"{base_field}Ta"), ("te", f"{base_field}Te"), ("hi", f"{base_field}Hi")):
            present = sum(1 for it in items if (it.get(field) or "").strip())
            cov[lang] = f"{present}/{total}"
        return cov

    print("\n=== CONTENT BUILD SUMMARY ===")
    print(f"Categories           : {len(categories)}")
    print(f"Daily/extra facts    : {len(all_facts)}  (translation coverage: {lang_coverage(all_facts, 'text')})")
    print(f"Questions (total)    : {len(all_questions)}  (translation coverage: {lang_coverage(all_questions, 'question')})")
    by_type: dict[str, int] = {}
    for q in all_questions:
        t = q.get("type", "STANDARD_MCQ")
        by_type[t] = by_type.get(t, 0) + 1
    for t, c in sorted(by_type.items()):
        print(f"   - {t:14s}: {c}")
    by_diff: dict[str, int] = {}
    for q in all_questions:
        by_diff[q["difficulty"]] = by_diff.get(q["difficulty"], 0) + 1
    print(f"   by difficulty     : {dict(sorted(by_diff.items()))}")
    full = sum(1 for f in dataset_facts if f.get("textTa") and f.get("textTe") and f.get("textHi"))
    print(f"Wikidata facts       : {len(dataset_facts)}  (all four languages: {full}; daily: "
          f"{sum(1 for f in dataset_facts if f.get('isDailyFact'))})")
    for t, c in sorted(wd_stats.items()):
        print(f"   - {t:22s}: {c}")
    kept_ids = {q["id"] for q in all_questions}
    for name, qs in dataset_q_lists.items():
        print(f"Questions from {name:15s}: {sum(1 for q in qs if q['id'] in kept_ids)}")
    kept_f = {f["id"] for f in dataset_facts}
    for name, fs in fact_sources.items():
        print(f"Facts {name:24s}: {sum(1 for f in fs if f['id'] in kept_f)}")
    print(f"TOTAL facts          : {len(all_facts) + len(dataset_facts)}")
    print(f"Historical events    : {len(all_events)}")
    print(f"Word of the Day      : {len(all_words)}")
    print(f"Mock tests generated : {len(mock_tests)} x {length} questions each")
    cats_with_q = {q["categoryId"] for q in all_questions}
    missing_cat_q = category_ids - cats_with_q
    if missing_cat_q:
        warn(f"Categories with zero questions: {sorted(missing_cat_q)}")
    print(f"Categories with >=1 question: {len(cats_with_q)}/{len(category_ids)}")
    for it in all_questions + dataset_facts:
        if it.get("categoryId") not in category_ids:
            fail(f"'{it['id']}' has unknown category '{it.get('categoryId')}'")
    write_audit(all_questions, candidates, validation_report, wdr_counts, memories, translate_content)

    if warnings:
        print("\nWarnings:")
        for w in warnings:
            print("  -", w)

    print("\nAll content-pack validation checks passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
