"""Checks on the open-dataset questions before they go into the app.

- Answer accuracy: questions of a known shape (capital, currency, chemical symbol, author,
  painter) are checked against Wikidata. A question whose keyed answer disagrees with Wikidata,
  or where a wrong option is also correct, is dropped.
- Conflicts: the same question asked by two sources with different answers is dropped unless
  Wikidata settles it.
- Language: questions about English words (spelling, rhymes, synonyms, letters...) can't be
  translated without changing the question, so they are marked English-only.

Used by build_content.py; nothing here edits the source datasets.
"""
from __future__ import annotations

import re
from collections import defaultdict

_norm = lambda t: re.sub(r"[^a-z0-9]+", " ", (t or "").lower()).strip()


def _plain(t: str) -> str:
    t = _norm(t)
    return re.sub(r"^(the|a|an) ", "", t)


ENGLISH_ONLY = re.compile(
    r"\b(spell(s|ed|ing)?|spelt|letters?|rhym(e|es|ing)|synonyms?|antonyms?|pronounc\w*|abbreviat\w*|acronyms?|"
    r"stands? for|plural|anagrams?|grammar|nouns?|verbs?|adjectives?|adverbs?|prefix|suffix|syllables?|vowels?|"
    r"consonants?|palindromes?|idioms?|homophones?|homonyms?|word|words|phrase|slang|figure of speech|"
    r"crossword|initials)\b", re.I)


def english_dependent(q: dict) -> bool:
    text = q["questionEn"] + " " + " ".join(q.get(f"option{L}En") or "" for L in "ABCD")
    return bool(ENGLISH_ONLY.search(text)) or bool(re.search(r"['\"“‘][a-z]+['\"”’]", q["questionEn"]))


# Question shapes we can check, and the Wikidata table + columns that answer them.
SHAPES = [
    (re.compile(r"^(?:what|which)(?: city)? is the capital(?: city)? of (?:the )?(.+?)\s*\??$", re.I), "capital"),
    (re.compile(r"^the capital(?: city)? of (?:the )?(.+?) is\s*\??$", re.I), "capital"),
    (re.compile(r"^what is the (?:official |national )?currency (?:of|used in) (?:the )?(.+?)\s*\??$", re.I), "currency"),
    (re.compile(r"^which currency is used in (?:the )?(.+?)\s*\??$", re.I), "currency"),
    (re.compile(r"^what is the chemical symbol (?:for|of) (?:the element )?(.+?)\s*\??$", re.I), "symbol"),
    (re.compile(r"^who (?:wrote|is the author of) (?:the (?:novel|book|play|poem) )?['\"“‘]?(.+?)['\"”’]?\s*\??$", re.I), "author"),
    (re.compile(r"^who painted (?:the )?['\"“‘]?(.+?)['\"”’]?\s*\??$", re.I), "painter"),
]
TABLES = {"capital": [("country_capital", "capital"), ("indian_state_capital", "capital")],
          "currency": [("country_currency", "currency")],
          "symbol": [("element_symbol", "symbol")],
          "author": [("book_author", "author"), ("book_author_year", "author")],
          "painter": [("painting_artist", "artist")]}
ENTITY = {"capital", "currency", "author", "artist"}


def wikidata_index(raw: dict | None) -> dict:
    """(relation, subject) -> every answer Wikidata gives, as plain lowercase names."""
    index: dict = defaultdict(set)
    if not raw:
        return index
    labels = raw["labels"]
    for relation, sources in TABLES.items():
        for table, col in sources:
            for row in raw["tables"].get(table, []):
                subject = labels.get(row["item"], {}).get("en")
                value = row.get(col)
                if not subject or value is None:
                    continue
                answer = labels.get(value, {}).get("en") if col in ENTITY else value
                if answer:
                    index[(relation, _plain(subject))].add(_plain(answer) if col in ENTITY else answer.strip().lower())
    return index


def _matches(option: str, valid: set) -> bool:
    o = _plain(option)
    if o in valid or option.strip().lower() in valid:
        return True
    # "Indian rupee" vs "rupee", "New Delhi" vs "Delhi": accept one name inside the other.
    return any(len(v) > 3 and len(o) > 3 and (v in o.split() or o in v.split() or v in o or o in v) for v in valid)


def check_answer(q: dict, index: dict) -> str | None:
    """'ok', 'wrong' (keyed answer disagrees), 'ambiguous' (a wrong option is also right) or None."""
    if q.get("type") == "TRUE_FALSE" or not index:
        return None
    for pattern, relation in SHAPES:
        m = pattern.match(q["questionEn"].strip())
        if not m:
            continue
        valid = index.get((relation, _plain(m.group(1))))
        if not valid:
            return None
        opts = [q[f"option{L}En"] for L in "ABCD"]
        right = opts[q["correctOptionIndex"]]
        if not _matches(right, valid):
            return "wrong"
        if any(_matches(o, valid) and _plain(o) != _plain(right) for i, o in enumerate(opts) if i != q["correctOptionIndex"]):
            return "ambiguous"
        return "ok"
    return None


def validate(questions: list[dict], index: dict) -> tuple[list[dict], dict]:
    """Returns (questions kept, counts of what was dropped or marked, by reason)."""
    report = defaultdict(int)
    verdicts = {}
    for q in questions:
        v = check_answer(q, index)
        verdicts[q["id"]] = v
        if v:
            report[f"checked against Wikidata: {v}"] += 1
    # Same question, different answers.
    by_text = defaultdict(list)
    for q in questions:
        if q.get("type") != "TRUE_FALSE":
            by_text[_norm(q["questionEn"])].append(q)
    conflicted = set()
    answer = lambda g: _plain(g[f"option{'ABCD'[g['correctOptionIndex']]}En"])
    options = lambda g: {_plain(g[f"option{L}En"]) for L in "ABCD"}
    for group in by_text.values():
        if len(group) < 2:
            continue
        # A real disagreement: one source's answer is offered, and marked wrong, by another.
        # ("Which of these mountains is the highest?" over different mountains is not one.)
        generated = lambda g: g["id"].startswith("q_ds_wdr_")  # same template over different sets
        clash = {g["id"] for a in group for g in group
                 if g is not a and not (generated(a) and generated(g))
                 and answer(a) in options(g) and answer(a) != answer(g)}
        for g in group:
            if g["id"] in clash and verdicts[g["id"]] != "ok":
                conflicted.add(g["id"])
    kept = []
    for q in questions:
        if verdicts[q["id"]] in ("wrong", "ambiguous"):
            report[f"dropped: answer {verdicts[q['id']]} per Wikidata"] += 1
            continue
        if q["id"] in conflicted:
            report["dropped: sources disagree on the answer"] += 1
            continue
        if english_dependent(q):
            q["_englishOnly"] = True
            report["marked English-only (question about English words)"] += 1
        kept.append(q)
    return kept, dict(report)
