# SmartSip content audit

Written by `scripts/build_content.py` on every build. Numbers are from the last build.

## Rules

- **Four languages or nothing.** Every question (with all options and the explanation) and every fact in the app reads in English, Tamil, Telugu and Hindi. Dataset items still missing a language wait in `build/translation_candidates.json` and are not shipped.
- **Translations** come from Wikidata labels and hand-written sentence templates where possible, otherwise from IndicTrans2. A machine translation is used only if it keeps every number, is in the right script, and translating it back to English scores at least 40 chrF against the source.
- **Answers** of capital, currency, chemical symbol, author and painter questions are checked against Wikidata; a question whose answer disagrees, or where a wrong option is also right, is dropped. The same question with different answers in two sources is dropped unless Wikidata settles it. Options that point at other options ("All of the above", "A and B") are dropped because options are shuffled.
- **Uniqueness**: exact repeats and questions with the same answer and mostly the same words are dropped.
- **Advanced** needs more than one remembered fact: comparing four close values, ordering four events within a few decades, multi-step problems (MMLU-Pro STEM sets, MMLU maths and statistics) or university and professional level subjects. Recalling one fact is Intermediate at most, however obscure.

## Questions in the app

| Source | Beginner | Intermediate | Advanced | Total |
|---|---:|---:|---:|---:|
| SmartSip aptitude generator | 0 | 0 | 2982 | 2982 |
| SmartSip curated | 211 | 310 | 0 | 521 |
| Wikidata | 816 | 2277 | 0 | 3093 |
| Wikidata reasoning | 0 | 686 | 41 | 727 |
| **All** | **1027** | **3273** | **3023** | **7323** |

## Waiting for translation

| Source | Beginner | Intermediate | Advanced | Total |
|---|---:|---:|---:|---:|
| AI2 ARC | 4773 | 2420 | 0 | 7193 |
| MMLU | 0 | 3070 | 1513 | 4583 |
| MMLU-Pro | 0 | 1943 | 1432 | 3375 |
| Open Trivia DB | 701 | 1427 | 0 | 2128 |
| OpenTriviaQA | 2367 | 17951 | 0 | 20318 |
| QASC | 0 | 7513 | 0 | 7513 |
| Wikidata | 420 | 17947 | 0 | 18367 |
| Wikidata reasoning | 0 | 1231 | 262 | 1493 |
| **All** | **8261** | **53502** | **3207** | **64970** |

## Checks

- checked against Wikidata: ambiguous: 6
- checked against Wikidata: ok: 4999
- checked against Wikidata: wrong: 5
- curated, checked against Wikidata: ok: 19
- dropped: answer ambiguous per Wikidata: 6
- dropped: answer wrong per Wikidata: 5
- dropped: sources disagree on the answer: 46
- marked English-only (question about English words): 1569
- Wikidata reasoning questions generated, chronology: 304
- Wikidata reasoning questions generated, compare: 113
- Wikidata reasoning questions generated, two-step capital: 1077
- Wikidata reasoning questions generated, two-step currency: 901

## Translation memory

- ta: 0 texts, 0 usable, 0 failed basic checks, median back-translation score 0
- te: 0 texts, 0 usable, 0 failed basic checks, median back-translation score 0
- hi: 0 texts, 0 usable, 0 failed basic checks, median back-translation score 0
