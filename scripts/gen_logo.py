#!/usr/bin/env python3
"""Generates every SmartSip logo asset (SVG, PNG, Android vector drawables, legacy mipmaps).
Single source of truth: the SYMBOL geometry below (512-unit design space)."""
import subprocess, pathlib, textwrap
ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = ROOT / "branding"
OUT.mkdir(exist_ok=True)

INDIGO, VIOLET, PURPLE, AMBER, WHITE = "#312E81", "#6366F1", "#8B5CF6", "#F59E0B", "#FFFFFF"
CX, CY = 275, 245  # visual centre of the symbol in design space

BODY = "M100 232 C150 218 200 224 240 250 C280 224 330 218 380 232 L368 330 C362 378 330 406 288 406 L192 406 C150 406 118 378 112 330 Z"
HANDLE = "M368 268 C438 262 446 350 358 350"
SAUCER = "M135 442 H345"
STEAM = "M240 246 C220 224 260 200 240 142"
HALO = "M214 130 A46 46 0 1 1 266 130"
SPARK = "M240 62 C243 82 250 89 270 92 C250 95 243 102 240 122 C237 102 230 95 210 92 C230 89 237 82 240 62 Z"
SPARK2 = "M335 62 C337 72 340 75 350 77 C340 79 337 82 335 92 C333 82 330 79 320 77 C330 75 333 72 335 62 Z"
SPINE = "M240 252 L240 396"
PAGE_L = "M128 288 C160 280 198 284 224 300"
PAGE_R = "M352 288 C320 280 282 284 256 300"

def symbol_svg(mono=None):
    w = mono or WHITE
    gold = mono or AMBER
    spine = "" if mono else f'<path d="{SPINE}" stroke="{VIOLET}" stroke-width="9" stroke-linecap="round" fill="none"/>' \
        f'<path d="{PAGE_L}" stroke="#C7D2FE" stroke-width="6" stroke-linecap="round" fill="none"/><path d="{PAGE_R}" stroke="#C7D2FE" stroke-width="6" stroke-linecap="round" fill="none"/>'
    return f'''<path d="{BODY}" fill="{w}"/>{spine}
<path d="{HANDLE}" stroke="{w}" stroke-width="24" stroke-linecap="round" fill="none"/>
<path d="{SAUCER}" stroke="{w}" stroke-width="16" stroke-linecap="round" fill="none"/>
<path d="{STEAM}" stroke="{w}" stroke-width="12" stroke-linecap="round" fill="none"/>
<path d="{HALO}" stroke="{w}" stroke-width="12" stroke-linecap="round" fill="none"/>
<path d="{SPARK}" fill="{gold}"/><path d="{SPARK2}" fill="{gold}"/>'''

def icon_svg(size=1024, rounded=True, circle=False):
    k = size / 1024 * 1.55
    tx, ty = size / 2 - CX * k, size / 2 - CY * k
    rx = 0 if not rounded else size * 0.225
    shape = f'<circle cx="{size/2}" cy="{size/2}" r="{size/2}" fill="url(#g)"/>' if circle else \
        f'<rect width="{size}" height="{size}" rx="{rx}" fill="url(#g)"/>'
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 {size} {size}">
<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{INDIGO}"/><stop offset="0.55" stop-color="{VIOLET}"/><stop offset="1" stop-color="{PURPLE}"/></linearGradient></defs>
{shape}
<g transform="translate({tx:.1f} {ty:.1f}) scale({k:.4f})">{symbol_svg()}</g></svg>'''

def render(svg_text, out, size=None):
    tmp = OUT / "_tmp.svg"; tmp.write_text(svg_text)
    cmd = ["rsvg-convert", str(tmp), "-o", str(out)]
    if size: cmd += ["-w", str(size), "-h", str(size)]
    subprocess.run(cmd, check=True); tmp.unlink()

def full_brand_svg():
    k = 1.05; tx, ty = 330 - CX * k, 300 - CY * k
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="1800" height="600" viewBox="0 0 1800 600">
<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{INDIGO}"/><stop offset="0.55" stop-color="{VIOLET}"/><stop offset="1" stop-color="{PURPLE}"/></linearGradient></defs>
<rect width="1800" height="600" rx="80" fill="url(#g)"/>
<g transform="translate({tx:.1f} {ty:.1f}) scale({k})">{symbol_svg()}</g>
<text x="600" y="330" font-family="Poppins, Inter, DejaVu Sans, sans-serif" font-weight="700" font-size="170" fill="{WHITE}">Smart<tspan fill="{AMBER}">Sip</tspan></text>
<text x="606" y="415" font-family="Poppins, Inter, DejaVu Sans, sans-serif" font-weight="500" font-size="48" fill="#E0E7FF">A Sip of Knowledge Every Morning.</text></svg>'''

def xml_symbol(mono=None, indent="    "):
    w = mono or "#FFFFFF"; gold = mono or AMBER
    def fill(d, c): return f'{indent}<path android:fillColor="{c}" android:pathData="{d}"/>'
    def stroke(d, c, wd): return f'{indent}<path android:strokeColor="{c}" android:strokeWidth="{wd}" android:strokeLineCap="round" android:pathData="{d}"/>'
    lines = [fill(BODY, w)]
    if not mono:
        lines += [stroke(SPINE, VIOLET, 9), stroke(PAGE_L, "#C7D2FE", 6), stroke(PAGE_R, "#C7D2FE", 6)]
    lines += [stroke(HANDLE, w, 24), stroke(SAUCER, w, 16), stroke(STEAM, w, 12), stroke(HALO, w, 12), fill(SPARK, gold), fill(SPARK2, gold)]
    return "\n".join(lines)

GRAD = f'''<aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">
                <item android:offset="0" android:color="{INDIGO}"/>
                <item android:offset="0.55" android:color="{VIOLET}"/>
                <item android:offset="1" android:color="{PURPLE}"/>
            </gradient>
        </aapt:attr>'''
HDR = '<?xml version="1.0" encoding="utf-8"?>\n'

def vector(width, vw, body, extra_ns=""):
    return f'{HDR}<vector xmlns:android="http://schemas.android.com/apk/res/android"{extra_ns}\n    android:width="{width}dp" android:height="{width}dp"\n    android:viewportWidth="{vw}" android:viewportHeight="{vw}">\n{body}\n</vector>\n'

def group(k, tx, ty, inner):
    return f'    <group android:scaleX="{k}" android:scaleY="{k}" android:translateX="{tx:.2f}" android:translateY="{ty:.2f}">\n{inner}\n    </group>'

def main():
    d = RES / "drawable"
    # --- SVG + PNG masters ---
    (OUT / "smartsip_logo.svg").write_text(icon_svg(1024))
    render(icon_svg(1024), OUT / "smartsip_logo_1024.png")
    render(icon_svg(1024), OUT / "smartsip_logo_transparent.png")   # rounded corners are transparent
    render(icon_svg(512), OUT / "smartsip_playstore_512.png")
    (OUT / "smartsip_full_logo.svg").write_text(full_brand_svg())
    render(full_brand_svg(), OUT / "smartsip_full_logo.png")
    # --- adaptive icon (108dp vp, symbol ~48% height, inside the 66dp safe zone) ---
    k = 0.13; tx, ty = 54 - CX * k, 54 - CY * k
    (d / "ic_launcher_foreground.xml").write_text(vector(108, 108, group(k, tx, ty, xml_symbol())))
    (d / "ic_launcher_background.xml").write_text(vector(108, 108, f'    <path android:pathData="M0,0h108v108h-108z">\n        {GRAD}\n    </path>', ' xmlns:aapt="http://schemas.android.com/aapt"'))
    (d / "ic_launcher_monochrome.xml").write_text(vector(108, 108, group(k, tx, ty, xml_symbol("#000000"))))
    # --- in-app logo (rounded gradient tile + symbol) ---
    k2 = 0.17; tx2, ty2 = 54 - CX * k2, 54 - CY * k2
    tile = f'    <path android:pathData="M24,4 H84 A20,20 0 0 1 104,24 V84 A20,20 0 0 1 84,104 H24 A20,20 0 0 1 4,84 V24 A20,20 0 0 1 24,4 Z">\n        {GRAD}\n    </path>'
    (d / "ic_logo_symbol.xml").write_text(vector(108, 108, tile + "\n" + group(k2, tx2, ty2, xml_symbol()), ' xmlns:aapt="http://schemas.android.com/aapt"'))
    # --- notification silhouette (24dp, monochrome; Android tints it) ---
    kn = 0.047; txn, tyn = 12 - CX * kn, 12 - CY * kn
    (d / "ic_notification.xml").write_text(vector(24, 24, group(kn, txn, tyn, xml_symbol("#FFFFFF"))))
    # --- legacy launcher icons ---
    for name, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        md = RES / f"mipmap-{name}"; md.mkdir(exist_ok=True)
        render(icon_svg(192), md / "ic_launcher.png", px)
        render(icon_svg(192, circle=True), md / "ic_launcher_round.png", px)
    # --- widget preview ---
    pv = RES / "drawable-nodpi"; pv.mkdir(exist_ok=True)
    render(icon_svg(1024), pv / "widget_preview_logo.png", 256)
    print("logo assets generated")

if __name__ == "__main__":
    main()
