#!/usr/bin/env python3
"""Builds every SmartSip icon from branding/smartsip_icon_source.png (the supplied 1024 px logo).

Where the whole picture fits (legacy launcher icons, Play Store icon, the in-app tile) the
picture is used as it is. Android's adaptive icon needs two layers, because launchers crop it
to circles, squircles and so on: the background layer is the logo's warm glow, rebuilt without
the S, and the foreground is the S, steam and bulb cut out of the picture (with their soft
shadow), sized to stay inside the crop on every launcher. The status-bar and themed (monochrome)
icons are single-colour silhouettes traced from the same cut-out.

    python3 branding/make_icons.py      (needs numpy, opencv-python, Pillow)
"""
from __future__ import annotations

from pathlib import Path

import cv2
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
OUT = ROOT / "branding"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}


def load():
    img = np.array(Image.open(OUT / "smartsip_icon_source.png").convert("RGB")).astype(np.float32)
    r, b = img[..., 0], img[..., 2]
    shape = (b - r) > 25  # the navy S and steam, including their dark outline
    # The bulb: saturated gold and its darker base, in the bulb's area only (the glow is gold too).
    y0, y1, x0, x1 = 290, 445, 505, 625
    sub = img[y0:y1, x0:x1]
    shape[y0:y1, x0:x1] |= ((sub[..., 0] - sub[..., 2]) > 150) | ((sub[..., 0] < 215) & (sub[..., 1] < 160))
    m = cv2.morphologyEx(shape.astype(np.uint8), cv2.MORPH_CLOSE, np.ones((5, 5), np.uint8))
    m = cv2.dilate(m, np.ones((3, 3), np.uint8))  # keep the glossy rim highlights on the edge
    # Fill holes left by glossy highlights (white or pale blue), but not the gaps where the
    # yellow glow shows through, such as inside the curl of the S.
    solid = m.copy()
    holes = (1 - m).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(holes)
    for i in range(1, n):
        x, y, bw, bh, area = stats[i]
        if x == 0 or y == 0 or x + bw == m.shape[1] or y + bh == m.shape[0]:
            continue  # the outside
        px = img[lab == i]
        if (px[:, 0] - px[:, 2]).mean() < 45:  # not yellow: a highlight
            solid[lab == i] = 1
    return img, solid


def glow(img, solid):
    """The background without the S: median colour per distance from the centre, which is how the
    glow was drawn (it is close to radial). Checked against the picture outside the S."""
    h, w = solid.shape
    cy, cx = h / 2, w / 2
    yy, xx = np.mgrid[0:h, 0:w]
    rad = np.sqrt((yy - cy) ** 2 + (xx - cx) ** 2).astype(int)
    clear = cv2.dilate(solid, np.ones((61, 61), np.uint8)) == 0  # away from the S and its shadow
    profile = np.zeros((rad.max() + 1, 3), np.float32)
    known = np.zeros(rad.max() + 1, bool)
    for rr in range(rad.max() + 1):
        sel = clear & (rad == rr)
        if sel.sum() > 8:
            profile[rr] = np.median(img[sel], axis=0)
            known[rr] = True
    # Near the middle almost everything is the S, and the few clear pixels (inside its curl) are
    # lighter than the glow around it; trust the profile from 260 px out and hold it inwards.
    known[:260] = False
    idx = np.arange(len(profile))
    kernel = np.ones(41) / 41
    for ch in range(3):
        profile[:, ch] = np.interp(idx, idx[known], profile[known, ch])
        profile[:, ch] = np.convolve(np.pad(profile[:, ch], 20, mode="edge"), kernel, mode="valid")
    bg = profile[rad]
    err = np.abs(bg - img)[clear].mean()
    return bg, err


def foreground(img, solid, bg):
    """RGBA cut-out: the shape itself, plus its drop shadow as a translucent dark layer."""
    alpha = cv2.GaussianBlur(solid.astype(np.float32), (0, 0), 0.8)
    shadow_color = np.array([120.0, 80, 25])
    d = bg - shadow_color
    shadow = np.clip(((bg - img) * d).sum(2) / (d * d).sum(2), 0, 1) * (1 - alpha)
    near = cv2.dilate(solid, np.ones((41, 41), np.uint8)).astype(bool)
    shadow[~near] = 0
    shadow[shadow < 0.04] = 0
    a = alpha + shadow
    rgb = np.where(alpha[..., None] > 0.01, img, shadow_color)
    return np.dstack([rgb, np.clip(a, 0, 1) * 255]).astype(np.uint8)


def trace(solid, scale: float, offset: tuple[float, float]) -> str:
    big = cv2.resize(solid.astype(np.float32), None, fx=2, fy=2, interpolation=cv2.INTER_LINEAR)
    contours, _ = cv2.findContours((cv2.GaussianBlur(big, (0, 0), 1.2) > 0.5).astype(np.uint8),
                                   cv2.RETR_CCOMP, cv2.CHAIN_APPROX_NONE)
    out = []
    for c in contours:
        if cv2.contourArea(c) < 400:
            continue
        p = cv2.approxPolyDP(c, 1.0, True)[:, 0, :].astype(float) / 2 * scale + offset
        n = len(p)
        mid = lambda i: (p[i] + p[(i + 1) % n]) / 2
        seg = "M%.2f,%.2f" % tuple(mid(n - 1)) + "".join("Q%.2f,%.2f %.2f,%.2f" % (*p[i], *mid(i)) for i in range(n))
        out.append(seg + "Z")
    return "".join(out)


def silhouette_vector(path: Path, size_dp: int, box: float, solid, color: str, content: float):
    ys, xs = np.where(solid > 0)
    x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
    s = content / max(x1 - x0, y1 - y0)
    off = (box / 2 - (x0 + x1) / 2 * s, box / 2 - (y0 + y1) / 2 * s)
    path.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Generated by branding/make_icons.py from branding/smartsip_icon_source.png. -->\n"
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{size_dp}dp" '
        f'android:height="{size_dp}dp" android:viewportWidth="{box}" android:viewportHeight="{box}">'
        f'<path android:fillColor="{color}" android:fillType="evenOdd" android:pathData="{trace(solid, s, off)}"/></vector>\n',
        encoding="utf-8")


def rounded(img: Image.Image, radius_frac: float) -> Image.Image:
    size = img.size[0]
    mask = Image.new("L", (size * 4, size * 4), 0)
    from PIL import ImageDraw
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], radius=int(size * 4 * radius_frac), fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask.resize((size, size), Image.LANCZOS))
    return out


def circle(img: Image.Image) -> Image.Image:
    size = img.size[0]
    from PIL import ImageDraw
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size * 4 - 1, size * 4 - 1], fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask.resize((size, size), Image.LANCZOS))
    return out


def main():
    img, solid = load()
    bg, err = glow(img, solid)
    fg = foreground(img, solid, bg)
    source = Image.fromarray(img.astype(np.uint8))

    # Adaptive icon layers, 108 dp. Launchers show the middle 72 dp and may crop to a 66 dp circle,
    # so the S is scaled until every part of it lies within 31 dp of the centre.
    h, w = solid.shape
    ys, xs = np.where(solid > 0)
    reach = np.sqrt((ys - h / 2) ** 2 + (xs - w / 2) ** 2).max()  # px from the picture's centre
    fg_scale = 31 / reach  # dp per source px
    for name, k in DENSITIES.items():
        px = int(108 * k)
        folder = RES / f"drawable-{name}"
        folder.mkdir(exist_ok=True)
        # Background: the glow, filling the whole layer.
        Image.fromarray(np.clip(bg, 0, 255).astype(np.uint8)).resize((px, px), Image.LANCZOS).save(folder / "ic_launcher_background.png")
        # Foreground: the cut-out, centred, at fg_scale.
        side = int(round(w * fg_scale * k))
        layer = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        layer.alpha_composite(Image.fromarray(fg, "RGBA").resize((side, side), Image.LANCZOS), ((px - side) // 2, (px - side) // 2))
        layer.save(folder / "ic_launcher_foreground.png")
        # Legacy launcher icons and the in-app tile: the picture itself.
        mip = int(48 * k)
        rounded(source.resize((mip, mip), Image.LANCZOS), 0.22).save(RES / f"mipmap-{name}" / "ic_launcher.png")
        circle(source.resize((mip, mip), Image.LANCZOS)).save(RES / f"mipmap-{name}" / "ic_launcher_round.png")
    for old in ("ic_launcher_background.xml", "ic_launcher_foreground.xml", "ic_logo_symbol.xml"):
        (RES / "drawable" / old).unlink(missing_ok=True)
    rounded(source.resize((288, 288), Image.LANCZOS), 0.22).save(RES / "drawable-nodpi" / "ic_logo_symbol.png")
    rounded(source.resize((256, 256), Image.LANCZOS), 0.22).save(RES / "drawable-nodpi" / "widget_preview_logo.png")

    silhouette_vector(RES / "drawable" / "ic_launcher_monochrome.xml", 108, 108, solid, "#000000", 58)
    silhouette_vector(RES / "drawable" / "ic_notification.xml", 24, 24, solid, "#FFFFFF", 22)

    source.resize((512, 512), Image.LANCZOS).save(OUT / "smartsip_playstore_512.png")
    source.save(OUT / "smartsip_logo_1024.png")
    edge = tuple(int(v) for v in np.median(bg[:8].reshape(-1, 3), axis=0))
    print(f"glow rebuilt, mean error {err:.1f}/255 outside the S; foreground {fg_scale * w:.1f} dp of 108; "
          f"edge colour #{edge[0]:02X}{edge[1]:02X}{edge[2]:02X}")


if __name__ == "__main__":
    main()
