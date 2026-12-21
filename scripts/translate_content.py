#!/usr/bin/env python3
"""Machine translation of the English-only dataset content into Tamil, Telugu and Hindi.

Translations are kept in a translation memory, content_src/translations/<lang>.jsonl.gz, one
JSON line per English text: {"k": key, "en": text, "t": translation, "s": score}. "t" is empty
when the output failed the basic checks (script, numbers, length); such texts are not retried.
"s" is a chrF score (0-100) between the English source and a back-translation of "t" into
English by the reverse model: a low score means the meaning probably drifted. build_content.py
uses only translations scoring at least MIN_SCORE, and drops an item from the app unless it has
all four languages.

    translate_content.py extract <lang> OUT.json        texts still missing for <lang>
    translate_content.py translate <lang> IN.json OUT.jsonl --shard i/n --minutes m [--limit n]
    translate_content.py merge <lang> PART.jsonl...       add results to the memory

Models: AI4Bharat IndicTrans2 distilled 200M, en->indic and indic->en (MIT). Both are gated on
Hugging Face, so the workflow needs the HF_TOKEN secret of an account that accepted their terms.
"""
from __future__ import annotations

import glob
import gzip
import hashlib
import json
import re
import sys
import time
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MEMORY = ROOT / "content_src" / "translations"
FORWARD = "ai4bharat/indictrans2-en-indic-dist-200M"
BACKWARD = "ai4bharat/indictrans2-indic-en-dist-200M"
MIN_SCORE = 40
CODES = {"ta": "tam_Taml", "te": "tel_Telu", "hi": "hin_Deva"}
SCRIPT = {"ta": (0x0B80, 0x0BFF), "te": (0x0C00, 0x0C7F), "hi": (0x0900, 0x097F)}

# Numbers, years, codes and chemical formulas read the same in every language.
_PLAIN = re.compile(r"[\d\s.,:;%+\-–/()×=<>°₀-₉⁰-⁹]*")
_FORMULA = re.compile(r"([A-Z][a-z]?[0-9₀-₉()]*)+")


def key(text: str) -> str:
    return hashlib.sha1(text.encode("utf-8")).hexdigest()[:16]


def keep_as_is(text: str) -> bool:
    t = text.strip()
    if _PLAIN.fullmatch(t):
        return True
    # "NaCl", "CO₂", "Rh" stay; all-capital acronyms such as "USA" still get translated.
    return len(t) <= 12 and bool(_FORMULA.fullmatch(t)) and bool(re.search(r"[a-z0-9₀-₉]", t))


def load_memory(lang: str) -> dict[str, dict]:
    """key -> {"t": translation, "s": back-translation score}."""
    path = MEMORY / f"{lang}.jsonl.gz"
    if not path.exists():
        return {}
    with gzip.open(path, "rt", encoding="utf-8") as f:
        return {row["k"]: row for row in map(json.loads, f)}


def usable(entry: dict | None) -> str | None:
    if entry and entry.get("t") and entry.get("s", 0) >= MIN_SCORE:
        return entry["t"]
    return None


def save_memory(lang: str, memory: dict[str, dict]) -> None:
    MEMORY.mkdir(parents=True, exist_ok=True)
    with gzip.open(MEMORY / f"{lang}.jsonl.gz", "wt", encoding="utf-8", compresslevel=9) as f:
        for k in sorted(memory):
            f.write(json.dumps(memory[k], ensure_ascii=False, separators=(",", ":")) + "\n")


def texts_for(item: dict, lang: str) -> list[str]:
    """English texts an item needs before it can be shown in `lang`; [] if it has nothing to do."""
    L = lang.capitalize()
    if "| native:" in (item.get("sourceReference") or ""):
        return []
    if "questionEn" in item:
        if item.get(f"question{L}"):
            return []
        n = 2 if item.get("type") == "TRUE_FALSE" else 4
        out = [item["questionEn"]] + [item[f"option{c}En"] for c in "ABCD"[:n]]
        if item.get("explanationEn"):
            out.append(item["explanationEn"])
    else:
        if item.get(f"text{L}") or item["id"].startswith("fact_q_"):
            return []  # facts made from questions follow their question's translation
        out = [item["textEn"]]
    return [t for t in out if not keep_as_is(t)]


def extract(lang: str, out_path: str) -> None:
    """Reads build/translation_candidates.json, written by build_content.py: every dataset item
    that passed validation but still lacks a language."""
    memory = load_memory(lang)
    seen, pending = set(), []
    items = json.load(open(ROOT / "build" / "translation_candidates.json", encoding="utf-8"))
    # Questions first: a translated question also brings its information entry with it.
    items.sort(key=lambda it: "questionEn" not in it)
    for item in items:
        for t in texts_for(item, lang):
            k = key(t)
            if k not in memory and k not in seen:
                seen.add(k)
                pending.append(t)
    json.dump(pending, open(out_path, "w", encoding="utf-8"), ensure_ascii=False)
    print(f"{lang}: {len(pending)} texts to translate ({len(memory)} already in memory)")


def looks_right(src: str, out: str, lang: str) -> bool:
    if not out or not out.strip():
        return False
    lo, hi = SCRIPT[lang]
    letters = [c for c in out if c.isalpha()]
    if letters and sum(lo <= ord(c) <= hi for c in letters) / len(letters) < 0.5:
        return False  # mostly left in English or another script
    if sorted(re.findall(r"\d+", src)) != sorted(re.findall(r"\d+", out)):
        return False  # a number was dropped or changed
    ratio = len(out) / max(1, len(src))
    return 0.3 <= ratio <= 4.0


def chrf(ref: str, hyp: str, n: int = 6, beta: float = 2.0) -> float:
    """Character n-gram F-score (chrF), 0-100, spaces ignored, case-insensitive."""
    ref, hyp = re.sub(r"\s+", "", ref.lower()), re.sub(r"\s+", "", hyp.lower())
    precisions, recalls = [], []
    for k in range(1, n + 1):
        r = Counter(ref[i:i + k] for i in range(len(ref) - k + 1))
        h = Counter(hyp[i:i + k] for i in range(len(hyp) - k + 1))
        if not r or not h:
            continue
        overlap = sum((r & h).values())
        precisions.append(overlap / sum(h.values()))
        recalls.append(overlap / sum(r.values()))
    if not precisions:
        return 100.0 if ref == hyp else 0.0
    p, r = sum(precisions) / len(precisions), sum(recalls) / len(recalls)
    return 0.0 if p + r == 0 else 100 * (1 + beta ** 2) * p * r / (beta ** 2 * p + r)


class _Model:
    def __init__(self, name: str):
        import torch
        from transformers import AutoModelForSeq2SeqLM, AutoTokenizer
        self.torch = torch
        self.tok = AutoTokenizer.from_pretrained(name, trust_remote_code=True)
        self.model = AutoModelForSeq2SeqLM.from_pretrained(name, trust_remote_code=True).eval()

    def __call__(self, ip, texts: list[str], src: str, tgt: str, beams: int) -> list[str]:
        pre = ip.preprocess_batch(texts, src_lang=src, tgt_lang=tgt)
        enc = self.tok(pre, truncation=True, padding="longest", return_tensors="pt", return_attention_mask=True)
        with self.torch.inference_mode():
            gen = self.model.generate(**enc, use_cache=True, min_length=0, max_length=256, num_beams=beams)
        dec = self.tok.batch_decode(gen.tolist(), skip_special_tokens=True, clean_up_tokenization_spaces=True)
        return [t.strip() for t in ip.postprocess_batch(dec, lang=tgt)]


def translate(lang: str, in_path: str, out_path: str, shard: str, minutes: float, limit: int) -> None:
    try:
        from IndicTransToolkit.processor import IndicProcessor
    except ImportError:
        from IndicTransToolkit import IndicProcessor

    i, n = (int(x) for x in shard.split("/"))
    texts = [t for j, t in enumerate(json.load(open(in_path, encoding="utf-8"))) if j % n == i][:limit or None]
    texts.sort(key=len)  # similar lengths batch with less padding
    print(f"shard {shard}: {len(texts)} texts", flush=True)

    forward, backward = _Model(FORWARD), _Model(BACKWARD)
    ip = IndicProcessor(inference=True)
    tgt = CODES[lang]

    deadline = time.time() + minutes * 60
    done = good = 0
    started = time.time()
    with open(out_path, "w", encoding="utf-8") as out:
        for b in range(0, len(texts), 32):
            if time.time() > deadline:
                break
            batch = texts[b:b + 32]
            outs = forward(ip, batch, "eng_Latn", tgt, beams=3)
            ok = [looks_right(src, t, lang) for src, t in zip(batch, outs)]
            checked = [t for t, o in zip(outs, ok) if o]
            back = iter(backward(ip, checked, tgt, "eng_Latn", beams=1) if checked else [])
            for src, t, o in zip(batch, outs, ok):
                row = {"k": key(src), "en": src, "t": t if o else "", "s": 0}
                if o:
                    row["s"] = round(chrf(src, next(back)), 1)
                    good += row["s"] >= MIN_SCORE
                out.write(json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n")
            done += len(batch)
            if (b // 32) % 20 == 0:
                rate = done / max(1, time.time() - started)
                print(f"  {done}/{len(texts)} ({rate:.1f}/s, {good} usable)", flush=True)
    print(f"shard {shard}: translated {done}, {good} usable, in {(time.time() - started) / 60:.1f} min")


def merge(lang: str, parts: list[str]) -> None:
    memory = load_memory(lang)
    before = len(memory)
    for part in parts:
        with open(part, encoding="utf-8") as f:
            for row in map(json.loads, f):
                old = memory.get(row["k"])
                if old is None or (row["t"] and row.get("s", 0) > old.get("s", 0)):
                    memory[row["k"]] = row
    save_memory(lang, memory)
    print(f"{lang}: memory {before} -> {len(memory)} ({sum(1 for e in memory.values() if usable(e))} usable)")


def apply(items: list[dict], memories: dict[str, dict[str, dict]]) -> int:
    """Fills missing language fields from the memories. An item gets a language only when every
    text it needs is translated, and a question only when its options stay distinct."""
    filled = 0
    for item in items:
        for lang, memory in memories.items():
            if not _missing(item, lang):
                continue
            needed = texts_for(item, lang)
            t = {s: usable(memory.get(key(s))) for s in needed}
            if not all(t.values()):
                continue
            L = lang.capitalize()
            tr = lambda s: t.get(s, s)  # numbers and formulas stay as they are
            if "questionEn" in item:
                n = 2 if item.get("type") == "TRUE_FALSE" else 4
                opts = [tr(item[f"option{c}En"]) for c in "ABCD"[:n]]
                if len({o.strip().lower() for o in opts}) != n:
                    continue
                item[f"question{L}"] = tr(item["questionEn"])
                for c, o in zip("ABCD", opts):
                    item[f"option{c}{L}"] = o
                if item.get("explanationEn"):
                    item[f"explanation{L}"] = tr(item["explanationEn"])
            else:
                item[f"text{L}"] = tr(item["textEn"])
            item[f"status{L}"] = "machine_translated_unverified"
            filled += 1
    return filled


def _missing(item: dict, lang: str) -> bool:
    L = lang.capitalize()
    field = f"question{L}" if "questionEn" in item else f"text{L}"
    return not item.get(field) and "| native:" not in (item.get("sourceReference") or "") \
        and not item["id"].startswith("fact_q_")


def main(argv: list[str]) -> int:
    if len(argv) >= 3 and argv[0] == "extract":
        extract(argv[1], argv[2])
    elif len(argv) >= 4 and argv[0] == "translate":
        opts = dict(zip(argv[4::2], argv[5::2]))
        translate(argv[1], argv[2], argv[3], opts.get("--shard", "0/1"), float(opts.get("--minutes", "300")),
                  int(opts.get("--limit", "0")))
    elif len(argv) >= 3 and argv[0] == "merge":
        merge(argv[1], argv[2:])
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
