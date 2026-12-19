#!/usr/bin/env python3
"""Machine translation of the English-only dataset content into Tamil, Telugu and Hindi.

Translations are kept in a translation memory, content_src/translations/<lang>.jsonl.gz, one
JSON line per English text: {"k": key(text), "t": translation}. An empty "t" means the output
failed the checks below; it is not retried. build_content.py reads these files and fills in the
missing language fields, so this script never edits the content itself.

    translate_content.py extract <lang> OUT.json        texts still missing for <lang>
    translate_content.py translate <lang> IN.json OUT.jsonl --shard i/n --minutes m
    translate_content.py merge <lang> PART.jsonl...       add results to the memory

The model is AI4Bharat IndicTrans2 (en-indic, distilled 200M, MIT licence). It is gated on
Hugging Face: the workflow passes HF_TOKEN.
"""
from __future__ import annotations

import glob
import gzip
import hashlib
import json
import re
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MEMORY = ROOT / "content_src" / "translations"
PACK = ROOT / "app" / "src" / "main" / "assets" / "content_datasets"
MODEL = "ai4bharat/indictrans2-en-indic-dist-200M"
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


def load_memory(lang: str) -> dict[str, str]:
    path = MEMORY / f"{lang}.jsonl.gz"
    if not path.exists():
        return {}
    with gzip.open(path, "rt", encoding="utf-8") as f:
        return {row["k"]: row["t"] for row in map(json.loads, f)}


def save_memory(lang: str, memory: dict[str, str]) -> None:
    MEMORY.mkdir(parents=True, exist_ok=True)
    with gzip.open(MEMORY / f"{lang}.jsonl.gz", "wt", encoding="utf-8", compresslevel=9) as f:
        for k in sorted(memory):
            f.write(json.dumps({"k": k, "t": memory[k]}, ensure_ascii=False, separators=(",", ":")) + "\n")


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
    memory = load_memory(lang)
    seen, pending = set(), []
    # Questions first: a translated question also brings its information entry with it.
    files = sorted(glob.glob(str(PACK / "questions_ds_*.json"))) + sorted(glob.glob(str(PACK / "facts_ds_*.json")))
    for path in files:
        for item in json.load(open(path, encoding="utf-8")):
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


def translate(lang: str, in_path: str, out_path: str, shard: str, minutes: float) -> None:
    import torch
    from transformers import AutoModelForSeq2SeqLM, AutoTokenizer
    try:
        from IndicTransToolkit.processor import IndicProcessor
    except ImportError:
        from IndicTransToolkit import IndicProcessor

    i, n = (int(x) for x in shard.split("/"))
    texts = [t for j, t in enumerate(json.load(open(in_path, encoding="utf-8"))) if j % n == i]
    texts.sort(key=len)  # similar lengths batch with less padding
    print(f"shard {shard}: {len(texts)} texts", flush=True)

    torch.set_num_threads(max(1, torch.get_num_threads()))
    tok = AutoTokenizer.from_pretrained(MODEL, trust_remote_code=True)
    model = AutoModelForSeq2SeqLM.from_pretrained(MODEL, trust_remote_code=True).eval()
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
            pre = ip.preprocess_batch(batch, src_lang="eng_Latn", tgt_lang=tgt)
            enc = tok(pre, truncation=True, padding="longest", return_tensors="pt", return_attention_mask=True)
            with torch.inference_mode():
                gen = model.generate(**enc, use_cache=True, min_length=0, max_length=256, num_beams=3)
            dec = tok.batch_decode(gen.tolist(), skip_special_tokens=True, clean_up_tokenization_spaces=True)
            for src, t in zip(batch, ip.postprocess_batch(dec, lang=tgt)):
                ok = looks_right(src, t, lang)
                good += ok
                out.write(json.dumps({"k": key(src), "t": t.strip() if ok else ""}, ensure_ascii=False) + "\n")
            done += len(batch)
            if (b // 32) % 20 == 0:
                rate = done / max(1, time.time() - started)
                print(f"  {done}/{len(texts)} ({rate:.1f}/s, {good} passed checks)", flush=True)
    print(f"shard {shard}: translated {done}, {good} passed checks, in {(time.time() - started) / 60:.1f} min")


def merge(lang: str, parts: list[str]) -> None:
    memory = load_memory(lang)
    before = len(memory)
    for part in parts:
        with open(part, encoding="utf-8") as f:
            for row in map(json.loads, f):
                if memory.get(row["k"]) in (None, ""):
                    memory[row["k"]] = row["t"]
    save_memory(lang, memory)
    print(f"{lang}: memory {before} -> {len(memory)} ({sum(1 for t in memory.values() if t)} usable)")


def apply(items: list[dict], memories: dict[str, dict[str, str]]) -> int:
    """Fills missing language fields from the memories. An item gets a language only when every
    text it needs is translated, and a question only when its options stay distinct."""
    filled = 0
    for item in items:
        for lang, memory in memories.items():
            if not _missing(item, lang):
                continue
            needed = texts_for(item, lang)
            t = {s: memory.get(key(s)) for s in needed}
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
        translate(argv[1], argv[2], argv[3], opts.get("--shard", "0/1"), float(opts.get("--minutes", "300")))
    elif len(argv) >= 3 and argv[0] == "merge":
        merge(argv[1], argv[2:])
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
