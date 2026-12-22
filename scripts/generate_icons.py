#!/usr/bin/env python3
"""Generate Android launcher icons from the Kepler Todo artwork.

The source artwork is the same deep-blue / glowing-yellow-check icon used by
the desktop app (artwork/icon.png, copied from kepler-todo/assets/icon.png).

Usage: python3 scripts/generate_icons.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "artwork" / "icon.png"
RES = ROOT / "app" / "src" / "main" / "res"

DENSITIES = {
    "mdpi": 1.0,
    "hdpi": 1.5,
    "xhdpi": 2.0,
    "xxhdpi": 3.0,
    "xxxhdpi": 4.0,
}

# Deep-blue tone sampled from the icon's outer background.
ADAPTIVE_BACKGROUND = "#071A45"


def circle_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    draw = ImageDraw.Draw(mask)
    # Supersample for a smooth edge.
    big = size * 4
    big_mask = Image.new("L", (big, big), 0)
    ImageDraw.Draw(big_mask).ellipse((0, 0, big - 1, big - 1), fill=255)
    mask = big_mask.resize((size, size), Image.LANCZOS)
    return mask


def rounded_mask(size: int) -> Image.Image:
    big = size * 4
    big_mask = Image.new("L", (big, big), 0)
    radius = int(big * 0.22)
    ImageDraw.Draw(big_mask).rounded_rectangle(
        (0, 0, big - 1, big - 1), radius=radius, fill=255
    )
    return big_mask.resize((size, size), Image.LANCZOS)


def main() -> None:
    source = Image.open(SOURCE).convert("RGBA")
    if source.width != source.height:
        side = max(source.width, source.height)
        canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
        canvas.alpha_composite(
            source, ((side - source.width) // 2, (side - source.height) // 2)
        )
        source = canvas

    for density, scale in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)

        # Legacy square launcher icon.
        legacy = int(round(48 * scale))
        square = source.resize((legacy, legacy), Image.LANCZOS)
        square.save(folder / "ic_launcher.png")

        # Legacy round launcher icon.
        round_icon = Image.new("RGBA", (legacy, legacy), (0, 0, 0, 0))
        round_icon.paste(square, (0, 0), circle_mask(legacy))
        round_icon.save(folder / "ic_launcher_round.png")

        # Adaptive icon foreground: 108dp canvas with the artwork inside the
        # 66dp safe zone, as required by the adaptive icon spec.
        fg = int(round(108 * scale))
        safe = int(round(68 * scale))
        foreground = Image.new("RGBA", (fg, fg), (0, 0, 0, 0))
        art = source.resize((safe, safe), Image.LANCZOS)
        offset = (fg - safe) // 2
        foreground.paste(art, (offset, offset), art)
        foreground.save(folder / "ic_launcher_foreground.png")

        # Adaptive monochrome foreground (Android 13 themed icons): a clean
        # white silhouette of the glowing yellow check mark.
        alpha = art.split()[3]
        mono_tile = Image.new("RGBA", (safe, safe), (0, 0, 0, 0))
        px_src = art.load()
        px_dst = mono_tile.load()
        for y in range(safe):
            for x in range(safe):
                r, g, b, a = px_src[x, y]
                if a > 40 and r > 170 and g > 130 and b < 150 and (int(r) + int(g)) > 2.3 * b:
                    px_dst[x, y] = (255, 255, 255, min(255, a))
        mono = Image.new("RGBA", (fg, fg), (0, 0, 0, 0))
        mono.paste(mono_tile, (offset, offset), mono_tile)
        mono.save(folder / "ic_launcher_monochrome.png")

    # Play Store / docs icon.
    source.resize((512, 512), Image.LANCZOS).save(ROOT / "artwork" / "icon-512.png")

    print(f"Generated launcher icons for {', '.join(DENSITIES)} into {RES}")


if __name__ == "__main__":
    main()
