#!/usr/bin/env python3
"""Generates values-ta/te/hi/strings.xml from English strings.xml + scripts/ui_translations.py,
validates placeholders, and writes docs/translation_review_ui.csv for native-speaker review."""
import re, csv, sys, os
sys.path.insert(0, os.path.dirname(__file__))
from ui_translations import T, NEW_EN
from xml.sax.saxutils import escape

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
en_path = f"{root}/app/src/main/res/values/strings.xml"
src = open(en_path, encoding="utf-8").read()

def has_args(s): return re.search(r"%\d\$[sd]", s) is not None

# 1) normalise English: strings with a bare "%%" but no format args become formatted="false" with a single "%"
def fix_en(m):
    name, attrs, body = m.group(1), m.group(2) or "", m.group(3)
    if "%%" in body and not has_args(body) and 'formatted=' not in attrs:
        return f'<string name="{name}" formatted="false">{body.replace("%%", "%")}</string>'
    return m.group(0)
src = re.sub(r'<string name="([a-z0-9_]+)"([^>]*)>(.*?)</string>', fix_en, src, flags=re.S)

# 2) add new English keys if missing
# Apostrophes must be escaped in Android string resources (AAPT rejects a bare "'"), same as the
# ta/te/hi writer below already does -- NEW_EN holds plain English text, this is the one place
# that turns it into a valid resource.
for k, v in NEW_EN.items():
    if f'name="{k}"' not in src:
        escaped = escape(v).replace("'", "\\'")
        src = src.replace("</resources>", f'    <string name="{k}">{escaped}</string>\n</resources>')
open(en_path, "w", encoding="utf-8").write(src)

pairs = re.findall(r'<string name="([a-z0-9_]+)"([^>]*)>(.*?)</string>', src, flags=re.S)
en = {n: (a, b) for n, a, b in pairs}
unescape = lambda s: s.replace("\\'", "'").replace("&amp;", "&")

def ph(s): return sorted(re.findall(r"%\d\$[sd]", s))
errors = []
for lang_idx, code in enumerate(["ta", "te", "hi"]):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           "<!-- MACHINE-ASSISTED translation. Pending native-speaker review before public release. -->", "<resources>"]
    for name, (attrs, body) in en.items():
        if name not in T:
            continue  # untranslated identifiers (app_name, language_name_*) intentionally fall back to default
        tr = T[name][lang_idx]
        if ph(unescape(body)) != ph(tr):
            errors.append(f"{code}:{name}: placeholder mismatch")
        formatted_false = 'formatted="false"' in attrs
        if formatted_false:
            tr = tr.replace("%%", "%")
        t = escape(tr).replace("'", "\\'")
        out.append(f'    <string name="{name}"' + (' formatted="false"' if formatted_false else "") + f'>{t}</string>')
    out.append("</resources>")
    d = f"{root}/app/src/main/res/values-{code}"
    os.makedirs(d, exist_ok=True)
    open(f"{d}/strings.xml", "w", encoding="utf-8").write("\n".join(out) + "\n")

missing = [n for n in en if n not in T and n not in ("app_name",) and not n.startswith("language_name_")]
if missing: errors.append("untranslated keys: " + ", ".join(missing))
extra = [k for k in T if k not in en]
if extra: errors.append("translations for unknown keys: " + ", ".join(extra))

os.makedirs(f"{root}/docs", exist_ok=True)
with open(f"{root}/docs/translation_review_ui.csv", "w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["key", "english", "tamil", "telugu", "hindi", "status", "reviewer_notes"])
    for n, (a, b) in en.items():
        if n in T:
            w.writerow([n, unescape(b), *T[n], "machine_assisted_unverified", ""])
print("keys translated:", len([n for n in en if n in T]), "of", len(en))
if errors:
    print("ERRORS:\n  " + "\n  ".join(errors)); sys.exit(1)
print("UI strings generated for ta/te/hi; placeholders verified.")
