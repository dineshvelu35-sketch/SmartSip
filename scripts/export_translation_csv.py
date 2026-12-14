#!/usr/bin/env python3
"""Exports all bundled content in 4 languages to an editable CSV for native-speaker review."""
import json, csv, os
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
a = f"{root}/app/src/main/assets/content"
rows = []
def add(kind, id_, field, en, ta, te, hi, st):
    rows.append([kind, id_, field, en, ta, te, hi, st, ""])
for c in json.load(open(f"{a}/categories.json", encoding="utf-8")):
    add("category", c["id"], "name", c["nameEn"], c.get("nameTa"), c.get("nameTe"), c.get("nameHi"), c.get("statusTa"))
for f in json.load(open(f"{a}/facts.json", encoding="utf-8")):
    add("fact", f["id"], "text", f["textEn"], f.get("textTa"), f.get("textTe"), f.get("textHi"), f.get("statusTa"))
    if f.get("explanationEn"): add("fact", f["id"], "explanation", f["explanationEn"], f.get("explanationTa"), f.get("explanationTe"), f.get("explanationHi"), f.get("statusTa"))
for q in json.load(open(f"{a}/questions.json", encoding="utf-8")):
    add("question", q["id"], "question", q["questionEn"], q.get("questionTa"), q.get("questionTe"), q.get("questionHi"), q.get("statusTa"))
    for L in "ABCD":
        if q.get(f"option{L}En"):
            add("question", q["id"], f"option{L}", q[f"option{L}En"], q.get(f"option{L}Ta"), q.get(f"option{L}Te"), q.get(f"option{L}Hi"), q.get("statusTa"))
    if q.get("explanationEn"): add("question", q["id"], "explanation", q["explanationEn"], q.get("explanationTa"), q.get("explanationTe"), q.get("explanationHi"), q.get("statusTa"))
for e in json.load(open(f"{a}/historical_events.json", encoding="utf-8")):
    add("event", e["id"], "title", e["titleEn"], e.get("titleTa"), e.get("titleTe"), e.get("titleHi"), e.get("statusTa"))
    add("event", e["id"], "description", e["descriptionEn"], e.get("descriptionTa"), e.get("descriptionTe"), e.get("descriptionHi"), e.get("statusTa"))
for w in json.load(open(f"{a}/word_of_day.json", encoding="utf-8")):
    add("word", w["id"], "meaning", w["meaningEn"], w.get("meaningTa"), w.get("meaningTe"), w.get("meaningHi"), w.get("statusTa"))
    add("word", w["id"], "example", w["exampleEn"], w.get("exampleTa"), w.get("exampleTe"), w.get("exampleHi"), w.get("statusTa"))
os.makedirs(f"{root}/docs", exist_ok=True)
with open(f"{root}/docs/translation_review_content.csv", "w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["kind", "id", "field", "english", "tamil", "telugu", "hindi", "status", "reviewer_notes"])
    w.writerows(rows)
print("rows:", len(rows))
