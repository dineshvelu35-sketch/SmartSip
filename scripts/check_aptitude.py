"""Re-derives every generated aptitude answer from the English question text alone, with no
code shared with the generator, and checks the keyed option. Run by build_content.py."""
from __future__ import annotations

import datetime as dt
import re
from fractions import Fraction as F

MONTHS = "January February March April May June July August September October November December".split()
DAYS = "Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split()


def _n(s: str) -> F:
    return F(s.replace(",", ""))


def _round(x: F) -> str:
    return str(x.numerator) if x.denominator == 1 else f"{float(x):.2f}".rstrip("0").rstrip(".")


def expected(q: str) -> str | None:
    if m := re.match(r"A price is increased by (\d+)% and then decreased by (\d+)%", q):
        p = ((1 + _n(m[1]) / 100) * (1 - _n(m[2]) / 100) - 1) * 100
        return "No change" if p == 0 else f"{_round(abs(p))}% {'increase' if p > 0 else 'decrease'}"
    if m := re.match(r"A can finish a job in (\d+) days and B in (\d+) days", q):
        a, b = _n(m[1]), _n(m[2])
        return f"{_round(1 / (1 / a + 1 / b))} days"
    if m := re.match(r"A train (\d+) m long, running at (\d+) km/h, crosses a platform (\d+) m long", q):
        return f"{_round((_n(m[1]) + _n(m[3])) / (_n(m[2]) * 1000 / 3600))} seconds"
    if m := re.match(r"What is the smaller angle .* at (\d+):(\d+)\?", q):
        h, mi = int(m[1]) % 12, int(m[2])
        hour, minute = F(h * 60 + mi, 2), F(mi * 6)  # degrees from 12
        d = abs(hour - minute) % 360
        return f"{_round(min(d, 360 - d))}°"
    if m := re.match(r"(\d+) (\w+) (\d+) is a (\w+)\. What day of the week is (\d+) (\w+) (\d+)\?", q):
        d1 = dt.date(int(m[3]), MONTHS.index(m[2]) + 1, int(m[1]))
        d2 = dt.date(int(m[7]), MONTHS.index(m[6]) + 1, int(m[5]))
        assert DAYS[d1.weekday()] == m[4], f"premise false: {q}"
        return DAYS[d2.weekday()]
    if m := re.match(r"What is the difference between compound interest and simple interest on ₹([\d,]+) at (\d+)% a year for 2 years", q):
        P, r = _n(m[1]), _n(m[2]) / 100
        return f"₹{_round(P * (1 + r) ** 2 - P - 2 * P * r)}"
    if m := re.match(r"A shopkeeper marks an item (\d+)% above the cost price and gives a (\d+)% discount", q):
        return f"{_round(((1 + _n(m[1]) / 100) * (1 - _n(m[2]) / 100) - 1) * 100)}%"
    if m := re.match(r"The ages of A and B are in the ratio (\d+):(\d+)\. In (\d+) years the ratio will be (\d+):(\d+)\.", q):
        p, qq, t, r, s = map(_n, m.groups())
        # (p x + t) s = (q x + t) r  ->  x (p s - q r) = t (r - s)
        x = t * (r - s) / (p * s - qq * r)
        return f"{_round(p * x)} years"
    if m := re.match(r"A boat goes (\d+) km downstream in (\d+) hours and returns the same distance upstream in (\d+) hours", q):
        d, t1, t2 = map(_n, m.groups())
        return f"{_round((d / t1 - d / t2) / 2)} km/h"
    if m := re.match(r"Pipe A fills a tank in (\d+) hours and pipe B empties it in (\d+) hours", q):
        a, b = _n(m[1]), _n(m[2])
        return f"{_round(1 / (1 / a - 1 / b))} hours"
    if m := re.match(r"A car goes to a town at (\d+) km/h and comes back by the same road at (\d+) km/h", q):
        u, v = _n(m[1]), _n(m[2])
        return f"{_round(2 / (1 / u + 1 / v))} km/h"
    if m := re.match(r"What comes next in the series\? ([\d, ]+), \?", q):
        return None  # several rules can fit a series; checked below
    raise ValueError(f"no checker for: {q}")


def check(questions: list[dict]) -> list[str]:
    problems = []
    for q in questions:
        keyed = q[f"option{'ABCD'[q['correctOptionIndex']]}En"]
        try:
            want = expected(q["questionEn"])
        except (AssertionError, ValueError) as e:
            problems.append(str(e))
            continue
        if want is None:
            terms = [int(t) for t in q["questionEn"].split("? ")[1].rstrip(", ?").split(", ")]
            # The keyed answer must follow at least one simple rule, and no wrong option may.
            fits = lambda nxt: _series_rule(terms + [nxt])
            opts = [int(q[f"option{L}En"]) for L in "ABCD"]
            if not fits(int(keyed)):
                problems.append(f"series answer fits no rule: {q['questionEn']} {keyed}")
            if any(fits(o) for o in opts if o != int(keyed)):
                problems.append(f"series has a second answer: {q['questionEn']} {opts}")
            continue
        if keyed != want:
            problems.append(f"{q['id']}: keyed {keyed!r}, expected {want!r}: {q['questionEn']}")
        others = [q[f"option{L}En"] for L in "ABCD" if q[f"option{L}En"] != keyed]
        if want in others:
            problems.append(f"{q['id']}: correct value also among wrong options")
    return problems


def _series_rule(t: list[int]) -> bool:
    d = [b - a for a, b in zip(t, t[1:])]
    dd = [b - a for a, b in zip(d, d[1:])]
    if len(set(dd)) == 1:
        return True  # constant second difference (includes arithmetic series)
    odd, even = t[0::2], t[1::2]
    if len({b - a for a, b in zip(odd, odd[1:])}) == 1 and len({b - a for a, b in zip(even, even[1:])}) == 1:
        return True  # two arithmetic series taking turns
    for m in (2, 3):
        cs = {b - a * m for a, b in zip(t, t[1:])}
        if len(cs) == 1:
            return True  # x * m + c
    return False
