"""Aptitude and reasoning questions generated from templates, with every answer computed.

These are the multi-step problems of Indian competitive exams (percentages, time and work,
trains, clocks, calendars, interest, ages...). Each template is written by hand in English,
Tamil, Telugu and Hindi, and numbers are chosen so the answer is exact. Wrong options are the
results of the usual mistakes (averaging two speeds, forgetting the platform length...), so a
guess or a one-step shortcut lands on a wrong option.

Each template also gives one information entry that explains the method.
"""
from __future__ import annotations

import datetime as dt
import hashlib
import random
from fractions import Fraction

SOURCE = "SmartSip aptitude generator (answers computed)"
PER_TEMPLATE = 400
LANGS = ("en", "ta", "te", "hi")


def _num(x, places: int = 2) -> str:
    x = Fraction(x)
    if x.denominator == 1:
        return str(x.numerator)
    return f"{float(x):.{places}f}".rstrip("0").rstrip(".")


def _exact(x: Fraction, places: int = 2) -> bool:
    return (x * 10 ** places).denominator == 1


class _Builder:
    def __init__(self):
        self.questions, self.facts = [], []

    def add(self, template: str, difficulty: str, q: dict, options: dict, correct: int, expl: dict):
        """options: lang -> list of 4 strings, correct first; shuffled by a stable seed."""
        key = template + "|" + q["en"] + "|" + "|".join(options["en"])
        qid = "q_reasoning_gen_" + hashlib.sha1(key.encode()).hexdigest()[:12]
        if any(len({o.strip() for o in options[lang]}) != 4 for lang in LANGS):
            return False
        order = list(range(4))
        random.Random(qid).shuffle(order)
        item = {"id": qid, "categoryId": "mixed_gk", "difficulty": difficulty, "type": "STANDARD_MCQ",
                "correctOptionIndex": order.index(correct), "sourceReference": SOURCE}
        for lang in LANGS:
            L = lang.capitalize()
            item[f"question{L}"] = q[lang]
            for letter, i in zip("ABCD", order):
                item[f"option{letter}{L}"] = options[lang][i]
            item[f"explanation{L}"] = expl[lang]
        self.questions.append(item)
        return True

    def method(self, template: str, texts: dict):
        self.facts.append({"id": f"fact_reasoning_{template}", "categoryId": "mixed_gk", "sourceReference": SOURCE,
                           **{f"text{lang.capitalize()}": texts[lang] for lang in LANGS}})


def _same(values: list[str]) -> dict:
    return {lang: values for lang in LANGS}


def _unit(values: list, unit: dict) -> dict:
    return {lang: [f"{v} {unit[lang]}".strip() for v in values] for lang in LANGS}


def _distinct(answer, wrong: list, rnd: random.Random, near) -> list | None:
    """Three wrong values, all different from the answer and each other, topped up with `near`."""
    out = []
    for w in wrong + [near(rnd) for _ in range(20)]:
        if w is None or w == answer or w in out or (isinstance(w, Fraction) and w <= 0):
            continue
        out.append(w)
        if len(out) == 3:
            return out
    return None


# ------------------------------------------------------------------ 1. successive percentage change
def successive_change(b: _Builder, rnd: random.Random):
    up = {"en": "{x}% increase", "ta": "{x}% அதிகரிப்பு", "te": "{x}% పెరుగుదల", "hi": "{x}% वृद्धि"}
    down = {"en": "{x}% decrease", "ta": "{x}% குறைவு", "te": "{x}% తగ్గుదల", "hi": "{x}% कमी"}
    same = {"en": "No change", "ta": "மாற்றமில்லை", "te": "మార్పు లేదు", "hi": "कोई बदलाव नहीं"}

    def label(p: Fraction, lang: str) -> str:
        return same[lang] if p == 0 else (up if p > 0 else down)[lang].format(x=_num(abs(p)))

    b.method("successive_change", {
        "en": "Two percentage changes combine by multiplying: up a% then down b% gives (1 + a/100) × (1 - b/100). "
              "A rise and an equal fall always leave a net loss, because the fall is taken on the larger amount.",
        "ta": "இரண்டு சதவீத மாற்றங்களைப் பெருக்கி இணைக்க வேண்டும்: a% உயர்வு, பிறகு b% குறைவு என்றால் (1 + a/100) × (1 - b/100). "
              "சம அளவு உயர்வும் குறைவும் எப்போதும் நிகர இழப்பையே தரும், ஏனெனில் குறைவு பெரிய தொகையின் மீது கணக்கிடப்படுகிறது.",
        "te": "రెండు శాత మార్పులను గుణించి కలపాలి: a% పెరిగి, తర్వాత b% తగ్గితే (1 + a/100) × (1 - b/100). "
              "సమానమైన పెరుగుదల, తగ్గుదల ఎప్పుడూ నికర నష్టాన్నే ఇస్తాయి, ఎందుకంటే తగ్గుదల పెద్ద మొత్తంపై లెక్కించబడుతుంది.",
        "hi": "दो प्रतिशत परिवर्तनों को गुणा करके जोड़ा जाता है: a% वृद्धि के बाद b% कमी हो तो (1 + a/100) × (1 - b/100)। "
              "बराबर वृद्धि और कमी से हमेशा शुद्ध हानि होती है, क्योंकि कमी बड़ी राशि पर लगती है।",
    })
    q = {"en": "A price is increased by {a}% and then decreased by {b}%. What is the overall change?",
         "ta": "ஒரு பொருளின் விலை {a}% உயர்த்தப்பட்டு, பின்னர் {b}% குறைக்கப்படுகிறது. மொத்த மாற்றம் என்ன?",
         "te": "ఒక వస్తువు ధరను {a}% పెంచి, తర్వాత {b}% తగ్గించారు. మొత్తం మార్పు ఎంత?",
         "hi": "किसी वस्तु का मूल्य {a}% बढ़ाकर फिर {b}% घटाया जाता है। कुल परिवर्तन कितना है?"}
    e = {"en": "{f1} × {f2} = {prod}, so the overall change is a {res}.",
         "ta": "{f1} × {f2} = {prod}; எனவே மொத்த மாற்றம் {res}.",
         "te": "{f1} × {f2} = {prod}; కాబట్టి మొత్తం మార్పు {res}.",
         "hi": "{f1} × {f2} = {prod}, इसलिए कुल परिवर्तन {res} है।"}
    seen = set()
    for _ in range(PER_TEMPLATE * 20):
        if len(seen) >= PER_TEMPLATE:
            break
        a, c = rnd.choice(range(5, 65, 5)), rnd.choice(range(5, 65, 5))
        if (a, c) in seen:
            continue
        f1, f2 = 1 + Fraction(a, 100), 1 - Fraction(c, 100)
        p = (f1 * f2 - 1) * 100
        if not _exact(p) or p == 0:
            continue
        wrong = _distinct(p, [Fraction(a - c), -p, Fraction(a * c, 100), p + 1], rnd,
                          lambda r: p + r.choice([-3, -2, 2, 3]))
        if not wrong:
            continue
        values = [p] + wrong
        res = {lang: label(p, lang).lower() if lang == "en" else label(p, lang) for lang in LANGS}
        if b.add("successive_change", "HARD", {l: q[l].format(a=a, b=c) for l in LANGS},
                 {l: [label(v, l) for v in values] for l in LANGS}, 0,
                 {l: e[l].format(f1=_num(f1), f2=_num(f2), prod=_num(f1 * f2, 4), res=res[l]) for l in LANGS}):
            seen.add((a, c))


# ------------------------------------------------------------------ 2. time and work
def work_together(b: _Builder, rnd: random.Random):
    days = {"en": "days", "ta": "நாட்கள்", "te": "రోజులు", "hi": "दिन"}
    b.method("work_together", {
        "en": "Time and work: if A finishes a job in a days and B in b days, together they do 1/a + 1/b of it per day "
              "and need a × b ÷ (a + b) days. The answer is always less than the faster worker's time.",
        "ta": "நேரமும் வேலையும்: A ஒரு வேலையை a நாட்களிலும் B அதை b நாட்களிலும் முடித்தால், இருவரும் ஒரு நாளில் 1/a + 1/b பங்கு செய்வர்; "
              "தேவையான நாட்கள் a × b ÷ (a + b). இது எப்போதும் வேகமானவரின் நேரத்தை விடக் குறைவு.",
        "te": "కాలం, పని: A ఒక పనిని a రోజుల్లో, B దాన్ని b రోజుల్లో పూర్తి చేస్తే, ఇద్దరూ రోజుకు 1/a + 1/b భాగం చేస్తారు; "
              "కావలసిన రోజులు a × b ÷ (a + b). ఇది ఎప్పుడూ వేగంగా చేసేవారి సమయం కంటే తక్కువ.",
        "hi": "समय और कार्य: यदि A किसी काम को a दिनों में और B उसे b दिनों में पूरा करता है, तो दोनों मिलकर एक दिन में 1/a + 1/b काम करते हैं "
              "और उन्हें a × b ÷ (a + b) दिन लगते हैं। यह हमेशा तेज़ काम करने वाले के समय से कम होता है।",
    })
    q = {"en": "A can finish a job in {a} days and B in {b} days. Working together, how many days will they take?",
         "ta": "A ஒரு வேலையை {a} நாட்களிலும், B அதை {b} நாட்களிலும் முடிப்பர். இருவரும் சேர்ந்து செய்தால் எத்தனை நாட்களில் முடிப்பர்?",
         "te": "A ఒక పనిని {a} రోజుల్లో, B దాన్ని {b} రోజుల్లో పూర్తి చేస్తారు. ఇద్దరూ కలిసి చేస్తే ఎన్ని రోజుల్లో పూర్తవుతుంది?",
         "hi": "A किसी काम को {a} दिनों में और B उसे {b} दिनों में पूरा करता है। दोनों मिलकर कितने दिनों में पूरा करेंगे?"}
    e = {"en": "{a} × {b} ÷ ({a} + {b}) = {t} days.", "ta": "{a} × {b} ÷ ({a} + {b}) = {t} நாட்கள்.",
         "te": "{a} × {b} ÷ ({a} + {b}) = {t} రోజులు.", "hi": "{a} × {b} ÷ ({a} + {b}) = {t} दिन।"}
    pairs = [(x, y) for x in range(4, 61) for y in range(x + 1, 91) if _exact(Fraction(x * y, x + y), 1)]
    rnd.shuffle(pairs)
    for x, y in pairs[:PER_TEMPLATE]:
        t = Fraction(x * y, x + y)
        wrong = _distinct(t, [Fraction(x + y, 2), Fraction(y - x), t + 1, Fraction(x + y, 4)], rnd,
                          lambda r: t + r.choice([-2, -1, 2, 3]))
        if wrong:
            b.add("work_together", "HARD", {l: q[l].format(a=x, b=y) for l in LANGS},
                  _unit([_num(v) for v in [t] + wrong], days), 0,
                  {l: e[l].format(a=x, b=y, t=_num(t)) for l in LANGS})


# ------------------------------------------------------------------ 3. train and platform
def train_platform(b: _Builder, rnd: random.Random):
    sec = {"en": "seconds", "ta": "விநாடிகள்", "te": "సెకన్లు", "hi": "सेकंड"}
    b.method("train_platform", {
        "en": "A train crossing a platform covers its own length plus the platform's. Convert km/h to m/s by multiplying "
              "by 5/18, then time = (train + platform) ÷ speed.",
        "ta": "நடைமேடையைக் கடக்கும் ரயில் தன் நீளத்தோடு நடைமேடையின் நீளத்தையும் கடக்கிறது. கி.மீ/மணியை 5/18 ஆல் பெருக்கி மீ/விநாடி ஆக்கி, "
              "நேரம் = (ரயில் + நடைமேடை) ÷ வேகம்.",
        "te": "ప్లాట్‌ఫారమ్‌ను దాటే రైలు తన పొడవుతో పాటు ప్లాట్‌ఫారమ్ పొడవునూ దాటుతుంది. కి.మీ./గం.ను 5/18తో గుణించి మీ./సె. చేసి, "
              "సమయం = (రైలు + ప్లాట్‌ఫారమ్) ÷ వేగం.",
        "hi": "प्लेटफ़ॉर्म पार करती रेलगाड़ी अपनी लंबाई के साथ प्लेटफ़ॉर्म की लंबाई भी तय करती है। किमी/घंटा को 5/18 से गुणा करके मी/से बनाएँ, "
              "फिर समय = (रेलगाड़ी + प्लेटफ़ॉर्म) ÷ गति।",
    })
    q = {"en": "A train {L} m long, running at {v} km/h, crosses a platform {P} m long. How long does it take?",
         "ta": "{L} மீ நீளமுள்ள ரயில் மணிக்கு {v} கி.மீ வேகத்தில் சென்று, {P} மீ நீளமுள்ள நடைமேடையைக் கடக்கிறது. இதற்கு எவ்வளவு நேரம் ஆகும்?",
         "te": "{L} మీ. పొడవున్న రైలు గంటకు {v} కి.మీ. వేగంతో {P} మీ. పొడవున్న ప్లాట్‌ఫారమ్‌ను దాటుతుంది. దీనికి ఎంత సమయం పడుతుంది?",
         "hi": "{L} मी लंबी रेलगाड़ी {v} किमी/घंटा की गति से {P} मी लंबे प्लेटफ़ॉर्म को पार करती है। इसमें कितना समय लगेगा?"}
    e = {"en": "{v} km/h = {ms} m/s. ({L} + {P}) ÷ {ms} = {t} seconds.",
         "ta": "{v} கி.மீ/மணி = {ms} மீ/விநாடி. ({L} + {P}) ÷ {ms} = {t} விநாடிகள்.",
         "te": "{v} కి.మీ./గం. = {ms} మీ./సె. ({L} + {P}) ÷ {ms} = {t} సెకన్లు.",
         "hi": "{v} किमी/घंटा = {ms} मी/से। ({L} + {P}) ÷ {ms} = {t} सेकंड।"}
    seen = set()
    for _ in range(PER_TEMPLATE * 40):
        if len(seen) >= PER_TEMPLATE:
            break
        v = rnd.choice(range(36, 145, 18))  # multiples of 18 give whole m/s
        L, P = rnd.choice(range(100, 501, 10)), rnd.choice(range(100, 801, 10))
        ms = Fraction(v * 5, 18)
        t = (L + P) / ms
        if (L, P, v) in seen or t.denominator != 1:
            continue
        wrong = _distinct(t, [L / ms, P / ms, Fraction(L + P, v)], rnd, lambda r: t + r.choice([-6, -4, 4, 6]))
        wrong = [w for w in (wrong or []) if Fraction(w).denominator == 1 or _exact(Fraction(w), 1)]
        if len(wrong) < 3:
            continue
        if b.add("train_platform", "HARD", {l: q[l].format(L=L, v=v, P=P) for l in LANGS},
                 _unit([_num(x) for x in [t] + wrong[:3]], sec), 0,
                 {l: e[l].format(v=v, ms=_num(ms), L=L, P=P, t=_num(t)) for l in LANGS}):
            seen.add((L, P, v))


# ------------------------------------------------------------------ 4. clock angle
def clock_angle(b: _Builder, rnd: random.Random):
    b.method("clock_angle", {
        "en": "Clock angle: at h hours m minutes the minute hand is at 6m degrees and the hour hand at 30h + 0.5m degrees. "
              "The angle is |30h - 5.5m|; if it is over 180°, subtract it from 360°.",
        "ta": "கடிகாரக் கோணம்: h மணி m நிமிடத்தில் நிமிட முள் 6m பாகையிலும், மணி முள் 30h + 0.5m பாகையிலும் இருக்கும். "
              "கோணம் |30h - 5.5m|; அது 180°-ஐ விட அதிகமானால் 360°-இலிருந்து கழிக்கவும்.",
        "te": "గడియార కోణం: h గంటల m నిమిషాలకు నిమిషాల ముల్లు 6m డిగ్రీల వద్ద, గంట ముల్లు 30h + 0.5m డిగ్రీల వద్ద ఉంటాయి. "
              "కోణం |30h - 5.5m|; అది 180° కంటే ఎక్కువైతే 360° నుంచి తీసివేయాలి.",
        "hi": "घड़ी का कोण: h घंटे m मिनट पर मिनट की सुई 6m अंश पर और घंटे की सुई 30h + 0.5m अंश पर होती है। "
              "कोण |30h - 5.5m| है; यदि यह 180° से अधिक हो तो इसे 360° में से घटाएँ।",
    })
    q = {"en": "What is the smaller angle between the hour and minute hands of a clock at {t}?",
         "ta": "{t} மணிக்குக் கடிகாரத்தின் மணி முள்ளுக்கும் நிமிட முள்ளுக்கும் இடையிலான சிறிய கோணம் எவ்வளவு?",
         "te": "{t} గంటలకు గడియారంలో గంట ముల్లు, నిమిషాల ముల్లు మధ్య చిన్న కోణం ఎంత?",
         "hi": "{t} बजे घड़ी की घंटे और मिनट की सुइयों के बीच छोटा कोण कितना है?"}
    e = {"en": "|30 × {h} - 5.5 × {m}| = {raw}°{fix}, so the angle is {ans}°.",
         "ta": "|30 × {h} - 5.5 × {m}| = {raw}°{fix}; எனவே கோணம் {ans}°.",
         "te": "|30 × {h} - 5.5 × {m}| = {raw}°{fix}; కాబట్టి కోణం {ans}°.",
         "hi": "|30 × {h} - 5.5 × {m}| = {raw}°{fix}, इसलिए कोण {ans}° है।"}
    times = [(h, m) for h in range(1, 13) for m in range(1, 60) if m % 5 != 0 or m in (10, 20, 25, 35, 40, 50, 55)]
    rnd.shuffle(times)
    made = 0
    for h, m in times:
        if made >= PER_TEMPLATE:
            break
        raw = abs(Fraction(30 * (h % 12)) - Fraction(11, 2) * m)
        ans = 360 - raw if raw > 180 else raw
        naive = abs(30 * (h % 12) - 6 * m)
        naive = 360 - naive if naive > 180 else naive
        wrong = _distinct(ans, [Fraction(naive), ans + 15, abs(ans - 15) or None, Fraction(abs(30 * (h % 12) - 5 * m))], rnd,
                          lambda r: ans + r.choice([-10, -5, 5, 10]))
        if not wrong:
            continue
        fix = {"en": f", and 360 - {_num(raw)} = {_num(ans)}" if raw > 180 else "", "ta": f"; 360 - {_num(raw)} = {_num(ans)}" if raw > 180 else "",
               "te": f"; 360 - {_num(raw)} = {_num(ans)}" if raw > 180 else "", "hi": f"; 360 - {_num(raw)} = {_num(ans)}" if raw > 180 else ""}
        t = f"{h}:{m:02d}"
        if b.add("clock_angle", "HARD", {l: q[l].format(t=t) for l in LANGS},
                 _same([f"{_num(v)}°" for v in [ans] + wrong]), 0,
                 {l: e[l].format(h=h % 12, m=m, raw=_num(raw), fix=fix[l], ans=_num(ans)) for l in LANGS}):
            made += 1


# ------------------------------------------------------------------ 5. calendar
MONTHS = {
    "en": "January February March April May June July August September October November December".split(),
    "ta": "ஜனவரி பிப்ரவரி மார்ச் ஏப்ரல் மே ஜூன் ஜூலை ஆகஸ்ட் செப்டம்பர் அக்டோபர் நவம்பர் டிசம்பர்".split(),
    "te": "జనవరి ఫిబ్రవరి మార్చి ఏప్రిల్ మే జూన్ జూలై ఆగస్టు సెప్టెంబర్ అక్టోబర్ నవంబర్ డిసెంబర్".split(),
    "hi": "जनवरी फ़रवरी मार्च अप्रैल मई जून जुलाई अगस्त सितंबर अक्टूबर नवंबर दिसंबर".split(),
}
WEEKDAYS = {
    "en": "Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split(),
    "ta": "திங்கட்கிழமை செவ்வாய்க்கிழமை புதன்கிழமை வியாழக்கிழமை வெள்ளிக்கிழமை சனிக்கிழமை ஞாயிற்றுக்கிழமை".split(),
    "te": "సోమవారం మంగళవారం బుధవారం గురువారం శుక్రవారం శనివారం ఆదివారం".split(),
    "hi": "सोमवार मंगलवार बुधवार गुरुवार शुक्रवार शनिवार रविवार".split(),
}


def _date(d: dt.date, lang: str) -> str:
    m = MONTHS[lang][d.month - 1]
    return f"{d.day} {m} {d.year}" if lang in ("en", "hi") else f"{d.year} {m} {d.day}"


def calendar_day(b: _Builder, rnd: random.Random):
    b.method("calendar_day", {
        "en": "Calendar: count the days between the two dates and take the remainder after dividing by 7 (the odd days). "
              "Move forward that many weekdays. Remember February has 29 days in a leap year.",
        "ta": "நாள்காட்டி: இரண்டு தேதிகளுக்கு இடையிலான நாட்களை எண்ணி, 7-ஆல் வகுத்த மீதியைக் (ஒற்றை நாட்கள்) காணவும். "
              "அத்தனை கிழமைகள் முன்னோக்கி நகரவும். லீப் ஆண்டில் பிப்ரவரிக்கு 29 நாட்கள் என்பதை நினைவில் கொள்ளவும்.",
        "te": "క్యాలెండర్: రెండు తేదీల మధ్య రోజులను లెక్కించి, 7తో భాగించగా వచ్చే శేషం (బేసి రోజులు) కనుగొనాలి. "
              "అన్ని వారాలు ముందుకు జరపాలి. లీపు సంవత్సరంలో ఫిబ్రవరికి 29 రోజులు అని గుర్తుంచుకోండి.",
        "hi": "कैलेंडर: दोनों तिथियों के बीच के दिन गिनें और 7 से भाग देकर शेषफल (विषम दिन) निकालें। "
              "उतने दिन आगे बढ़ें। याद रखें, लीप वर्ष में फ़रवरी में 29 दिन होते हैं।",
    })
    q = {"en": "{d1} is a {w1}. What day of the week is {d2}?",
         "ta": "{d1} {w1} ஆகும். அப்படியானால் {d2} எந்தக் கிழமை?",
         "te": "{d1} {w1}. అయితే {d2} ఏ వారం?",
         "hi": "{d1} को {w1} है। तो {d2} को कौन-सा दिन होगा?"}
    e = {"en": "There are {n} days between the dates; {n} = 7 × {wk} + {odd}, so move {odd} days on from {w1}: {w2}.",
         "ta": "இரண்டு தேதிகளுக்கு இடையே {n} நாட்கள்; {n} = 7 × {wk} + {odd}. எனவே {w1}-இலிருந்து {odd} நாட்கள் முன்னே: {w2}.",
         "te": "రెండు తేదీల మధ్య {n} రోజులు; {n} = 7 × {wk} + {odd}. కాబట్టి {w1} నుంచి {odd} రోజులు ముందుకు: {w2}.",
         "hi": "दोनों तिथियों के बीच {n} दिन हैं; {n} = 7 × {wk} + {odd}, इसलिए {w1} से {odd} दिन आगे: {w2}।"}
    made, seen = 0, set()
    while made < PER_TEMPLATE and len(seen) < PER_TEMPLATE * 5:
        y = rnd.randint(1990, 2035)
        d1 = dt.date(y, rnd.randint(1, 4), rnd.randint(1, 28))
        d2 = d1 + dt.timedelta(days=rnd.randint(40, 300))
        if (d1, d2) in seen:
            continue
        seen.add((d1, d2))
        n = (d2 - d1).days
        a = d2.weekday()
        if n % 7 == 0:
            continue
        # Wrong: off by one either way (a missed leap day or month length), and the start weekday.
        wrong = [(a - 1) % 7, (a + 1) % 7, d1.weekday() if d1.weekday() != a else (a + 2) % 7]
        if len({a, *wrong}) != 4:
            continue
        w1 = {l: WEEKDAYS[l][d1.weekday()] for l in LANGS}
        if b.add("calendar_day", "HARD", {l: q[l].format(d1=_date(d1, l), w1=w1[l], d2=_date(d2, l)) for l in LANGS},
                 {l: [WEEKDAYS[l][i] for i in [a] + wrong] for l in LANGS}, 0,
                 {l: e[l].format(n=n, wk=n // 7, odd=n % 7, w1=w1[l], w2=WEEKDAYS[l][a]) for l in LANGS}):
            made += 1


# ------------------------------------------------------------------ 6. compound vs simple interest
def interest_difference(b: _Builder, rnd: random.Random):
    b.method("interest_difference", {
        "en": "For 2 years, compound interest exceeds simple interest by P × (r/100)², the interest earned on the first "
              "year's interest.",
        "ta": "2 ஆண்டுகளுக்குக் கூட்டு வட்டி தனி வட்டியை விட P × (r/100)² அதிகம்; இது முதல் ஆண்டு வட்டிக்குக் கிடைக்கும் வட்டி.",
        "te": "2 సంవత్సరాలకు చక్రవడ్డీ సాధారణ వడ్డీ కంటే P × (r/100)² ఎక్కువ; ఇది మొదటి సంవత్సరపు వడ్డీపై వచ్చే వడ్డీ.",
        "hi": "2 वर्षों के लिए चक्रवृद्धि ब्याज साधारण ब्याज से P × (r/100)² अधिक होता है, जो पहले वर्ष के ब्याज पर मिला ब्याज है।",
    })
    q = {"en": "What is the difference between compound interest and simple interest on ₹{P} at {r}% a year for 2 years?",
         "ta": "₹{P}க்கு ஆண்டுக்கு {r}% வட்டியில் 2 ஆண்டுகளுக்கான கூட்டு வட்டிக்கும் தனி வட்டிக்கும் உள்ள வேறுபாடு எவ்வளவு?",
         "te": "₹{P}పై సంవత్సరానికి {r}% వడ్డీ రేటుతో 2 సంవత్సరాలకు చక్రవడ్డీకి, సాధారణ వడ్డీకి మధ్య తేడా ఎంత?",
         "hi": "₹{P} पर {r}% वार्षिक दर से 2 वर्ष के चक्रवृद्धि ब्याज और साधारण ब्याज का अंतर कितना है?"}
    e = {"en": "{P} × ({r}/100)² = ₹{d}.", "ta": "{P} × ({r}/100)² = ₹{d}.", "te": "{P} × ({r}/100)² = ₹{d}.", "hi": "{P} × ({r}/100)² = ₹{d}।"}
    seen = set()
    for _ in range(PER_TEMPLATE * 30):
        if len(seen) >= PER_TEMPLATE:
            break
        P, r = rnd.choice(range(1000, 50001, 500)), rnd.choice([4, 5, 6, 8, 10, 12, 15, 20])
        d = Fraction(P * r * r, 10000)
        if (P, r) in seen or d.denominator != 1:
            continue
        wrong = _distinct(d, [Fraction(P * r, 100), 2 * d, Fraction(P * r * r, 1000), d / 2], rnd,
                          lambda x: d + x.choice([-50, -20, 20, 50]))
        if wrong and all(Fraction(w).denominator == 1 for w in wrong):
            if b.add("interest_difference", "HARD", {l: q[l].format(P=f"{P:,}", r=r) for l in LANGS},
                     _same([f"₹{_num(v)}" for v in [d] + wrong]), 0,
                     {l: e[l].format(P=f"{P:,}", r=r, d=_num(d)) for l in LANGS}):
                seen.add((P, r))


# ------------------------------------------------------------------ 7. marked price and discount
def markup_discount(b: _Builder, rnd: random.Random):
    b.method("markup_discount", {
        "en": "Marking up by m% and then discounting by d% gives a profit of (1 + m/100) × (1 - d/100) - 1. "
              "It is less than m - d, because the discount is taken on the higher marked price.",
        "ta": "m% அதிகமாக விலை குறித்து d% தள்ளுபடி தந்தால் லாபம் (1 + m/100) × (1 - d/100) - 1. "
              "இது m - d-ஐ விடக் குறைவு, ஏனெனில் தள்ளுபடி அதிகமான குறித்த விலையின் மீது கணக்கிடப்படுகிறது.",
        "te": "m% ఎక్కువగా ధర నిర్ణయించి d% తగ్గింపు ఇస్తే లాభం (1 + m/100) × (1 - d/100) - 1. "
              "ఇది m - d కంటే తక్కువ, ఎందుకంటే తగ్గింపు ఎక్కువ ముద్రిత ధరపై లెక్కించబడుతుంది.",
        "hi": "क्रय मूल्य से m% अधिक अंकित करके d% छूट देने पर लाभ (1 + m/100) × (1 - d/100) - 1 होता है। "
              "यह m - d से कम होता है, क्योंकि छूट अधिक अंकित मूल्य पर दी जाती है।",
    })
    q = {"en": "A shopkeeper marks an item {m}% above the cost price and gives a {d}% discount. What is the profit percentage?",
         "ta": "ஒரு கடைக்காரர் அடக்க விலையை விட {m}% அதிகமாக விலை குறித்து, {d}% தள்ளுபடி தருகிறார். லாப சதவீதம் என்ன?",
         "te": "ఒక దుకాణదారు కొన్న ధర కంటే {m}% ఎక్కువగా ధర నిర్ణయించి, {d}% తగ్గింపు ఇస్తాడు. లాభ శాతం ఎంత?",
         "hi": "एक दुकानदार क्रय मूल्य से {m}% अधिक मूल्य अंकित करके {d}% छूट देता है। लाभ प्रतिशत कितना है?"}
    e = {"en": "{f1} × {f2} = {prod}, a profit of {p}%.", "ta": "{f1} × {f2} = {prod}; லாபம் {p}%.",
         "te": "{f1} × {f2} = {prod}; లాభం {p}%.", "hi": "{f1} × {f2} = {prod}, यानी {p}% लाभ।"}
    seen = set()
    for _ in range(PER_TEMPLATE * 30):
        if len(seen) >= PER_TEMPLATE:
            break
        m, d = rnd.choice(range(10, 81, 5)), rnd.choice(range(5, 41, 5))
        f1, f2 = 1 + Fraction(m, 100), 1 - Fraction(d, 100)
        p = (f1 * f2 - 1) * 100
        if (m, d) in seen or p <= 0 or not _exact(p):
            continue
        wrong = _distinct(p, [Fraction(m - d), Fraction(m * d, 100), p + 2, Fraction(m + d, 2)], rnd,
                          lambda r: p + r.choice([-3, -1, 1, 3]))
        if wrong:
            if b.add("markup_discount", "HARD", {l: q[l].format(m=m, d=d) for l in LANGS},
                     _same([f"{_num(v)}%" for v in [p] + wrong]), 0,
                     {l: e[l].format(f1=_num(f1), f2=_num(f2), prod=_num(f1 * f2, 4), p=_num(p)) for l in LANGS}):
                seen.add((m, d))


# ------------------------------------------------------------------ 8. ages from two ratios
def ages_ratio(b: _Builder, rnd: random.Random):
    years = {"en": "years", "ta": "ஆண்டுகள்", "te": "సంవత్సరాలు", "hi": "वर्ष"}
    b.method("ages_ratio", {
        "en": "Ages in a ratio: write them as p·x and q·x. Adding t years to both must give the new ratio r : s, "
              "so (p·x + t) × s = (q·x + t) × r. Solve for x.",
        "ta": "விகித வயதுகள்: அவற்றை p·x, q·x என எழுதவும். இருவருக்கும் t ஆண்டுகள் கூட்டினால் புதிய விகிதம் r : s; "
              "ஆகவே (p·x + t) × s = (q·x + t) × r. இதிலிருந்து x காணவும்.",
        "te": "నిష్పత్తిలో వయస్సులు: వాటిని p·x, q·xగా రాయండి. ఇద్దరికీ t సంవత్సరాలు కలిపితే కొత్త నిష్పత్తి r : s; "
              "కాబట్టి (p·x + t) × s = (q·x + t) × r. దీని నుంచి x కనుగొనండి.",
        "hi": "अनुपात में आयु: उन्हें p·x और q·x लिखें। दोनों में t वर्ष जोड़ने पर नया अनुपात r : s होता है, "
              "इसलिए (p·x + t) × s = (q·x + t) × r। इससे x निकालें।",
    })
    q = {"en": "The ages of A and B are in the ratio {p}:{q}. In {t} years the ratio will be {r}:{s}. How old is A now?",
         "ta": "A, B ஆகியோரின் வயது விகிதம் {p}:{q}. {t} ஆண்டுகளுக்குப் பிறகு இந்த விகிதம் {r}:{s} ஆகும். A-இன் தற்போதைய வயது என்ன?",
         "te": "A, B ల వయస్సుల నిష్పత్తి {p}:{q}. {t} సంవత్సరాల తర్వాత ఆ నిష్పత్తి {r}:{s} అవుతుంది. A ప్రస్తుత వయస్సు ఎంత?",
         "hi": "A और B की आयु का अनुपात {p}:{q} है। {t} वर्ष बाद यह अनुपात {r}:{s} हो जाएगा। A की वर्तमान आयु कितनी है?"}
    e = {"en": "({p}x + {t}) × {s} = ({q}x + {t}) × {r} gives x = {x}, so A is {p} × {x} = {a} years old.",
         "ta": "({p}x + {t}) × {s} = ({q}x + {t}) × {r} என்பதிலிருந்து x = {x}; எனவே A-இன் வயது {p} × {x} = {a} ஆண்டுகள்.",
         "te": "({p}x + {t}) × {s} = ({q}x + {t}) × {r} నుంచి x = {x}; కాబట్టి A వయస్సు {p} × {x} = {a} సంవత్సరాలు.",
         "hi": "({p}x + {t}) × {s} = ({q}x + {t}) × {r} से x = {x}, इसलिए A की आयु {p} × {x} = {a} वर्ष है।"}
    from math import gcd
    seen = set()
    for _ in range(PER_TEMPLATE * 60):
        if len(seen) >= PER_TEMPLATE:
            break
        p, qq = rnd.randint(1, 9), rnd.randint(1, 9)
        x, t = rnd.randint(2, 12), rnd.randint(2, 20)
        if p == qq or gcd(p, qq) != 1:
            continue
        A, B = p * x, qq * x
        g = gcd(A + t, B + t)
        r, s = (A + t) // g, (B + t) // g
        if (p, qq, x, t) in seen or max(r, s) > 30 or A > 90 or B > 90 or (r, s) == (p, qq):
            continue
        wrong = _distinct(A, [B, A + t, p * (x + 1), B + t], rnd, lambda z: A + z.choice([-4, -2, 2, 4]))
        if wrong:
            if b.add("ages_ratio", "HARD", {l: q[l].format(p=p, q=qq, t=t, r=r, s=s) for l in LANGS},
                     _unit([str(v) for v in [A] + wrong], years), 0,
                     {l: e[l].format(p=p, q=qq, t=t, r=r, s=s, x=x, a=A) for l in LANGS}):
                seen.add((p, qq, x, t))


# ------------------------------------------------------------------ 9. boats and streams
def boat_stream(b: _Builder, rnd: random.Random):
    kmh = {"en": "km/h", "ta": "கி.மீ/மணி", "te": "కి.మీ./గం.", "hi": "किमी/घंटा"}
    b.method("boat_stream", {
        "en": "Boats and streams: downstream speed = boat + stream, upstream speed = boat - stream. "
              "So the stream's speed is half their difference, and the boat's speed half their sum.",
        "ta": "படகும் நீரோட்டமும்: நீரோட்டத் திசை வேகம் = படகு + நீரோட்டம்; எதிர்த் திசை வேகம் = படகு - நீரோட்டம். "
              "எனவே நீரோட்ட வேகம் இவற்றின் வேறுபாட்டில் பாதி; படகின் வேகம் கூட்டுத்தொகையில் பாதி.",
        "te": "పడవ, ప్రవాహం: ప్రవాహ దిశ వేగం = పడవ + ప్రవాహం; వ్యతిరేక దిశ వేగం = పడవ - ప్రవాహం. "
              "కాబట్టి ప్రవాహ వేగం వాటి తేడాలో సగం, పడవ వేగం వాటి మొత్తంలో సగం.",
        "hi": "नाव और धारा: धारा के साथ गति = नाव + धारा, धारा के विपरीत गति = नाव - धारा। "
              "इसलिए धारा की गति इनके अंतर की आधी और नाव की गति इनके योग की आधी होती है।",
    })
    q = {"en": "A boat goes {d} km downstream in {t1} hours and returns the same distance upstream in {t2} hours. "
               "What is the speed of the stream?",
         "ta": "ஒரு படகு நீரோட்டத்தின் திசையில் {d} கி.மீ தூரத்தை {t1} மணி நேரத்திலும், எதிர்த் திசையில் அதே தூரத்தை "
               "{t2} மணி நேரத்திலும் கடக்கிறது. நீரோட்டத்தின் வேகம் என்ன?",
         "te": "ఒక పడవ ప్రవాహ దిశలో {d} కి.మీ. దూరాన్ని {t1} గంటల్లో, వ్యతిరేక దిశలో అదే దూరాన్ని {t2} గంటల్లో "
               "ప్రయాణిస్తుంది. ప్రవాహ వేగం ఎంత?",
         "hi": "एक नाव धारा के साथ {d} किमी की दूरी {t1} घंटे में और धारा के विपरीत वही दूरी {t2} घंटे में तय करती है। "
               "धारा की गति कितनी है?"}
    e = {"en": "Downstream {dn} km/h, upstream {up} km/h; stream = ({dn} - {up}) ÷ 2 = {s} km/h.",
         "ta": "நீரோட்டத் திசையில் {dn}, எதிர்த் திசையில் {up} கி.மீ/மணி; நீரோட்டம் = ({dn} - {up}) ÷ 2 = {s} கி.மீ/மணி.",
         "te": "ప్రవాహ దిశలో {dn}, వ్యతిరేక దిశలో {up} కి.మీ./గం.; ప్రవాహం = ({dn} - {up}) ÷ 2 = {s} కి.మీ./గం.",
         "hi": "धारा के साथ {dn}, विपरीत {up} किमी/घंटा; धारा = ({dn} - {up}) ÷ 2 = {s} किमी/घंटा।"}
    seen = set()
    for _ in range(PER_TEMPLATE * 60):
        if len(seen) >= PER_TEMPLATE:
            break
        boat, stream = rnd.randint(6, 30), rnd.randint(1, 8)
        if stream >= boat:
            continue
        dn, up = boat + stream, boat - stream
        t1 = rnd.randint(1, 6)
        d = dn * t1
        if d % up:
            continue
        t2 = d // up
        if (d, t1, t2) in seen or t2 > 24:
            continue
        wrong = _distinct(stream, [boat, dn - up, Fraction(dn + up, 2) - stream if boat != stream * 2 else None, stream + 1],
                          rnd, lambda z: stream + z.choice([-1, 2, 3]))
        if wrong:
            if b.add("boat_stream", "HARD", {l: q[l].format(d=d, t1=t1, t2=t2) for l in LANGS},
                     _unit([_num(v) for v in [stream] + wrong], kmh), 0,
                     {l: e[l].format(dn=dn, up=up, s=stream) for l in LANGS}):
                seen.add((d, t1, t2))


# ------------------------------------------------------------------ 10. pipes and cisterns
def pipes(b: _Builder, rnd: random.Random):
    hours = {"en": "hours", "ta": "மணி நேரம்", "te": "గంటలు", "hi": "घंटे"}
    b.method("pipes", {
        "en": "Pipes and cisterns: a filling pipe adds 1/a of the tank per hour and an emptying pipe removes 1/b. "
              "With both open the tank fills at 1/a - 1/b per hour, taking a × b ÷ (b - a) hours.",
        "ta": "குழாய்களும் தொட்டியும்: நிரப்பும் குழாய் மணிக்கு 1/a பங்கு சேர்க்கும்; காலி செய்யும் குழாய் 1/b பங்கு எடுக்கும். "
              "இரண்டும் திறந்தால் மணிக்கு 1/a - 1/b பங்கு நிரம்பும்; ஆகும் நேரம் a × b ÷ (b - a) மணி.",
        "te": "పైపులు, ట్యాంకులు: నింపే పైపు గంటకు 1/a భాగం నింపుతుంది; ఖాళీ చేసే పైపు 1/b భాగం తీసేస్తుంది. "
              "రెండూ తెరిస్తే గంటకు 1/a - 1/b భాగం నిండుతుంది; పట్టే సమయం a × b ÷ (b - a) గంటలు.",
        "hi": "पाइप और टंकी: भरने वाला पाइप हर घंटे टंकी का 1/a भाग भरता है और खाली करने वाला 1/b भाग निकालता है। "
              "दोनों खुले हों तो हर घंटे 1/a - 1/b भाग भरता है, यानी a × b ÷ (b - a) घंटे लगते हैं।",
    })
    q = {"en": "Pipe A fills a tank in {a} hours and pipe B empties it in {b} hours. With both open, how long will the tank take to fill?",
         "ta": "குழாய் A ஒரு தொட்டியை {a} மணி நேரத்தில் நிரப்பும்; குழாய் B அதை {b} மணி நேரத்தில் காலி செய்யும். "
               "இரண்டும் திறந்திருந்தால் தொட்டி நிரம்ப எவ்வளவு நேரம் ஆகும்?",
         "te": "పైపు A ఒక ట్యాంకును {a} గంటల్లో నింపుతుంది; పైపు B దాన్ని {b} గంటల్లో ఖాళీ చేస్తుంది. "
               "రెండూ తెరిచి ఉంటే ట్యాంకు నిండడానికి ఎంత సమయం పడుతుంది?",
         "hi": "पाइप A एक टंकी को {a} घंटे में भरता है और पाइप B उसे {b} घंटे में खाली करता है। दोनों खुले हों तो टंकी कितने समय में भरेगी?"}
    e = {"en": "{a} × {b} ÷ ({b} - {a}) = {t} hours.", "ta": "{a} × {b} ÷ ({b} - {a}) = {t} மணி நேரம்.",
         "te": "{a} × {b} ÷ ({b} - {a}) = {t} గంటలు.", "hi": "{a} × {b} ÷ ({b} - {a}) = {t} घंटे।"}
    pairs = [(x, y) for x in range(2, 30) for y in range(x + 1, 61) if Fraction(x * y, y - x).denominator == 1]
    rnd.shuffle(pairs)
    for x, y in pairs[:PER_TEMPLATE]:
        t = Fraction(x * y, y - x)
        wrong = _distinct(t, [Fraction(x * y, x + y), Fraction(y - x), Fraction(x + y, 2), t + x], rnd,
                          lambda r: t + r.choice([-2, 2, 4]))
        if wrong:
            b.add("pipes", "HARD", {l: q[l].format(a=x, b=y) for l in LANGS},
                  _unit([_num(v) for v in [t] + wrong], hours), 0, {l: e[l].format(a=x, b=y, t=_num(t)) for l in LANGS})


# ------------------------------------------------------------------ 11. average speed of a round trip
def average_speed(b: _Builder, rnd: random.Random):
    kmh = {"en": "km/h", "ta": "கி.மீ/மணி", "te": "కి.మీ./గం.", "hi": "किमी/घंटा"}
    b.method("average_speed", {
        "en": "Average speed over equal distances is not the average of the speeds: going at u and returning at v gives "
              "2uv ÷ (u + v), which is always below (u + v) ÷ 2 because more time is spent at the lower speed.",
        "ta": "சம தூரங்களுக்கான சராசரி வேகம் வேகங்களின் சராசரி அல்ல: u வேகத்தில் சென்று v வேகத்தில் திரும்பினால் 2uv ÷ (u + v). "
              "குறைந்த வேகத்தில் அதிக நேரம் செலவாவதால் இது எப்போதும் (u + v) ÷ 2-ஐ விடக் குறைவு.",
        "te": "సమాన దూరాలకు సగటు వేగం వేగాల సగటు కాదు: u వేగంతో వెళ్లి v వేగంతో తిరిగి వస్తే 2uv ÷ (u + v). "
              "తక్కువ వేగంతో ఎక్కువ సమయం గడుస్తుంది కాబట్టి ఇది ఎప్పుడూ (u + v) ÷ 2 కంటే తక్కువ.",
        "hi": "बराबर दूरियों की औसत गति, गतियों का औसत नहीं होती: u से जाकर v से लौटने पर 2uv ÷ (u + v) होती है, "
              "जो हमेशा (u + v) ÷ 2 से कम होती है क्योंकि कम गति पर अधिक समय लगता है।",
    })
    q = {"en": "A car goes to a town at {u} km/h and comes back by the same road at {v} km/h. What is its average speed for the whole trip?",
         "ta": "ஒரு கார் ஓர் ஊருக்கு மணிக்கு {u} கி.மீ வேகத்திலும், அதே வழியில் திரும்பும்போது மணிக்கு {v} கி.மீ வேகத்திலும் செல்கிறது. "
               "முழுப் பயணத்தின் சராசரி வேகம் என்ன?",
         "te": "ఒక కారు ఒక ఊరికి గంటకు {u} కి.మీ. వేగంతో వెళ్లి, అదే దారిలో గంటకు {v} కి.మీ. వేగంతో తిరిగి వస్తుంది. "
               "మొత్తం ప్రయాణంలో సగటు వేగం ఎంత?",
         "hi": "एक कार किसी शहर तक {u} किमी/घंटा की गति से जाती है और उसी रास्ते {v} किमी/घंटा की गति से लौटती है। "
               "पूरी यात्रा की औसत गति कितनी है?"}
    e = {"en": "2 × {u} × {v} ÷ ({u} + {v}) = {a} km/h.", "ta": "2 × {u} × {v} ÷ ({u} + {v}) = {a} கி.மீ/மணி.",
         "te": "2 × {u} × {v} ÷ ({u} + {v}) = {a} కి.మీ./గం.", "hi": "2 × {u} × {v} ÷ ({u} + {v}) = {a} किमी/घंटा।"}
    pairs = [(x, y) for x in range(20, 100, 2) for y in range(x + 4, 121, 2) if _exact(Fraction(2 * x * y, x + y), 1)]
    rnd.shuffle(pairs)
    for x, y in pairs[:PER_TEMPLATE]:
        a = Fraction(2 * x * y, x + y)
        wrong = _distinct(a, [Fraction(x + y, 2), Fraction(x * y, x + y), a + 2], rnd, lambda r: a + r.choice([-4, -2, 3]))
        if wrong:
            b.add("average_speed", "HARD", {l: q[l].format(u=x, v=y) for l in LANGS},
                  _unit([_num(v) for v in [a] + wrong], kmh), 0, {l: e[l].format(u=x, v=y, a=_num(a)) for l in LANGS})


# ------------------------------------------------------------------ 12. number series
def series(b: _Builder, rnd: random.Random):
    b.method("number_series", {
        "en": "Number series: look at the differences between terms. If they are not constant, look at the differences "
              "of the differences, or at two series taking turns (1st, 3rd, 5th... and 2nd, 4th...).",
        "ta": "எண் தொடர்: உறுப்புகளுக்கு இடையிலான வேறுபாடுகளைப் பாருங்கள். அவை மாறிலியாக இல்லையெனில், வேறுபாடுகளின் வேறுபாடுகளையோ, "
              "மாறி மாறி வரும் இரண்டு தொடர்களையோ (1, 3, 5-ஆம்... மற்றும் 2, 4-ஆம்...) பாருங்கள்.",
        "te": "సంఖ్యా శ్రేణి: పదాల మధ్య తేడాలను చూడండి. అవి స్థిరంగా లేకపోతే, తేడాల తేడాలను, లేదా వంతులవారీగా వచ్చే రెండు శ్రేణులను "
              "(1, 3, 5వ... మరియు 2, 4వ...) చూడండి.",
        "hi": "संख्या श्रृंखला: पदों के बीच के अंतर देखें। यदि वे स्थिर न हों तो अंतरों के अंतर देखें, या बारी-बारी से आने वाली दो "
              "श्रृंखलाएँ (पहला, तीसरा, पाँचवाँ... और दूसरा, चौथा...) देखें।",
    })
    q = {"en": "What comes next in the series? {s}, ?", "ta": "அடுத்து வரும் எண் எது? {s}, ?",
         "te": "తర్వాతి సంఖ్య ఏది? {s}, ?", "hi": "श्रृंखला में अगली संख्या क्या है? {s}, ?"}
    e2 = {"en": "The differences are {d}; they grow by {k} each time, so the next difference is {n} and the answer is {a}.",
          "ta": "வேறுபாடுகள் {d}; ஒவ்வொரு முறையும் {k} கூடுகிறது. எனவே அடுத்த வேறுபாடு {n}; விடை {a}.",
          "te": "తేడాలు {d}; ప్రతిసారీ {k} పెరుగుతుంది. కాబట్టి తర్వాతి తేడా {n}; జవాబు {a}.",
          "hi": "अंतर {d} हैं; हर बार {k} बढ़ते हैं, इसलिए अगला अंतर {n} है और उत्तर {a} है।"}
    ei = {"en": "Two series take turns: {x} (adding {p}) and {y} (adding {r}). The next term belongs to the first: {a}.",
          "ta": "இரண்டு தொடர்கள் மாறி மாறி வருகின்றன: {x} ({p} கூட்டல்), {y} ({r} கூட்டல்). அடுத்த உறுப்பு முதல் தொடருடையது: {a}.",
          "te": "రెండు శ్రేణులు వంతులవారీగా వస్తాయి: {x} ({p} కలపడం), {y} ({r} కలపడం). తర్వాతి పదం మొదటి శ్రేణిది: {a}.",
          "hi": "दो श्रृंखलाएँ बारी-बारी से आती हैं: {x} ({p} जोड़कर) और {y} ({r} जोड़कर)। अगला पद पहली श्रृंखला का है: {a}।"}
    em = {"en": "Each term is the previous one × {m} + {c}: {last} × {m} + {c} = {a}.",
          "ta": "ஒவ்வொரு உறுப்பும் முந்தையது × {m} + {c}: {last} × {m} + {c} = {a}.",
          "te": "ప్రతి పదం ముందు పదం × {m} + {c}: {last} × {m} + {c} = {a}.",
          "hi": "हर पद पिछले पद × {m} + {c} है: {last} × {m} + {c} = {a}।"}
    made, seen = 0, set()
    for _ in range(PER_TEMPLATE * 20):
        if made >= PER_TEMPLATE:
            break
        kind = rnd.choice(["second", "interleaved", "mul"])
        if kind == "second":
            start, d0, k = rnd.randint(1, 30), rnd.randint(1, 9), rnd.randint(1, 5)
            diffs = [d0 + k * i for i in range(5)]
            terms = [start]
            for d in diffs[:4]:
                terms.append(terms[-1] + d)
            ans = terms[-1] + diffs[4]
            wrong = [terms[-1] + diffs[3], ans + k, ans - 1]
            expl = {l: e2[l].format(d=", ".join(map(str, diffs[:4])), k=k, n=diffs[4], a=ans) for l in LANGS}
        elif kind == "interleaved":
            x0, p, y0, r = rnd.randint(1, 20), rnd.randint(2, 9), rnd.randint(20, 60), rnd.choice([-5, -4, -3, 3, 4, 5, 6])
            xs, ys = [x0 + p * i for i in range(4)], [y0 + r * i for i in range(3)]
            terms = [v for pair in zip(xs, ys) for v in pair] + [xs[3]]
            terms = terms[:6]
            ans = xs[3]
            wrong = [ys[2] + r, terms[-1] + (terms[-1] - terms[-2]), ans + p]
            expl = {l: ei[l].format(x=", ".join(map(str, xs[:3])), p=p, y=", ".join(map(str, ys[:3])), r=r, a=ans) for l in LANGS}
        else:
            m, c, start = rnd.choice([2, 3]), rnd.choice([-3, -2, -1, 1, 2, 3]), rnd.randint(2, 9)
            terms = [start]
            for _ in range(4):
                terms.append(terms[-1] * m + c)
            ans = terms[-1] * m + c
            wrong = [terms[-1] * m, terms[-1] + (terms[-1] - terms[-2]), ans + m]
            expl = {l: em[l].format(m=m, c=c, last=terms[-1], a=ans) for l in LANGS}
        if any(t < 0 for t in terms) or ans < 0 or ans > 9999:
            continue
        key = tuple(terms)
        wrong = _distinct(ans, wrong, rnd, lambda z: ans + z.choice([-3, -2, 2, 3]))
        if key in seen or not wrong:
            continue
        if b.add("number_series", "HARD", {l: q[l].format(s=", ".join(map(str, terms))) for l in LANGS},
                 _same([str(v) for v in [ans] + wrong]), 0, expl):
            seen.add(key)
            made += 1


TEMPLATES = [successive_change, work_together, train_platform, clock_angle, calendar_day, interest_difference,
             markup_discount, ages_ratio, boat_stream, pipes, average_speed, series]


def aptitude_content() -> tuple[list[dict], list[dict]]:
    b = _Builder()
    for fn in TEMPLATES:
        fn(b, random.Random(fn.__name__))
    return b.questions, b.facts
