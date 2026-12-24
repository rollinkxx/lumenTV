#!/usr/bin/env python3
"""Render LumenTV launcher icons (legacy PNGs) and the Android TV banner.

Run after changing the brand palette:
    python3 tools/render_brand_assets.py
"""

from __future__ import annotations

import math
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

GOLD_LIGHT = (255, 231, 168, 255)
GOLD = (255, 194, 75, 255)
GOLD_DEEP = (201, 118, 26, 255)
SCREEN_TOP = (22, 34, 58, 255)
SCREEN_BOTTOM = (6, 10, 18, 255)

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REGULAR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def linear_gradient(size: tuple[int, int], top: tuple[int, ...], bottom: tuple[int, ...]) -> Image.Image:
    width, height = size
    image = Image.new("RGBA", size)
    draw = ImageDraw.Draw(image)
    for y in range(height):
        t = y / max(1, height - 1)
        color = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(4))
        draw.line([(0, y), (width, y)], fill=color)
    return image


def radial_background(size: int) -> Image.Image:
    image = Image.new("RGBA", (size, size))
    pixels = image.load()
    center_x, center_y = size * 0.36, size * 0.28
    max_distance = math.hypot(size, size) * 0.85
    glow_x, glow_y = size * 0.92, size * 0.96
    for y in range(size):
        for x in range(size):
            t = min(1.0, math.hypot(x - center_x, y - center_y) / max_distance)
            base = (
                int(29 + (5 - 29) * t),
                int(44 + (8 - 44) * t),
                int(76 + (15 - 76) * t),
            )
            glow = max(0.0, 1.0 - math.hypot(x - glow_x, y - glow_y) / (size * 0.55))
            glow = glow * glow * 0.42
            pixels[x, y] = (
                min(255, int(base[0] + 255 * glow)),
                min(255, int(base[1] + 150 * glow)),
                min(255, int(base[2] + 30 * glow)),
                255,
            )
    return image


def rounded_mask(size: int, box: tuple[float, float, float, float], radius: float) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(box, radius=radius, fill=255)
    return mask


def draw_glow(size: int) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    # drop shadow behind the TV body
    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        (size * 0.20, size * 0.30, size * 0.80, size * 0.82),
        radius=size * 0.10,
        fill=(0, 0, 0, 190),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(size * 0.02))
    canvas.alpha_composite(shadow)

    body_mask = rounded_mask(
        size,
        (size * 0.20, size * 0.26, size * 0.80, size * 0.78),
        size * 0.10,
    )
    body_gradient = linear_gradient((size, size), GOLD_LIGHT, GOLD_DEEP)
    canvas.paste(body_gradient, (0, 0), body_mask)

    # glossy top band on the body
    gloss = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gloss_draw = ImageDraw.Draw(gloss)
    gloss_mask = rounded_mask(
        size,
        (size * 0.20, size * 0.26, size * 0.80, size * 0.38),
        size * 0.09,
    )
    gloss_draw.bitmap((0, 0), gloss_mask, fill=(255, 255, 255, 58))
    canvas.alpha_composite(gloss)

    screen_mask = rounded_mask(
        size,
        (size * 0.27, size * 0.32, size * 0.73, size * 0.68),
        size * 0.045,
    )
    screen_gradient = linear_gradient((size, size), SCREEN_TOP, SCREEN_BOTTOM)
    canvas.paste(screen_gradient, (0, 0), screen_mask)

    # diagonal screen reflection
    reflection = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    reflection_draw = ImageDraw.Draw(reflection)
    reflection_draw.polygon(
        [
            (size * 0.27, size * 0.32),
            (size * 0.48, size * 0.32),
            (size * 0.32, size * 0.68),
            (size * 0.27, size * 0.68),
        ],
        fill=(255, 255, 255, 22),
    )
    reflection.putalpha(Image.composite(reflection.getchannel("A"), Image.new("L", (size, size), 0), screen_mask))
    canvas.alpha_composite(reflection)

    # play triangle with its own gradient
    triangle = [(size * 0.42, size * 0.39), (size * 0.63, size * 0.50), (size * 0.42, size * 0.61)]
    triangle_mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(triangle_mask).polygon(triangle, fill=255)
    triangle_gradient = linear_gradient((size, size), (255, 245, 200, 255), (255, 176, 33, 255))
    canvas.paste(triangle_gradient, (0, 0), triangle_mask)

    # stand and base
    stand_gradient = linear_gradient((size, size), (255, 217, 138, 255), (185, 106, 18, 255))
    stand_mask = Image.new("L", (size, size), 0)
    stand_draw = ImageDraw.Draw(stand_mask)
    stand_draw.rectangle(
        (size * 0.45, size * 0.78, size * 0.55, size * 0.815),
        fill=255,
    )
    stand_draw.rounded_rectangle(
        (size * 0.33, size * 0.815, size * 0.67, size * 0.855),
        radius=size * 0.016,
        fill=255,
    )
    canvas.paste(stand_gradient, (0, 0), stand_mask)

    # sparkle
    sparkle = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(sparkle).ellipse(
        (size * 0.72, size * 0.27, size * 0.762, size * 0.312),
        fill=(255, 255, 255, 225),
    )
    canvas.alpha_composite(sparkle)
    return canvas


def render_icon(size: int, round_icon: bool) -> Image.Image:
    master = 512
    canvas = radial_background(master)
    canvas.alpha_composite(draw_glow(master))

    mask = Image.new("L", (master, master), 0)
    draw = ImageDraw.Draw(mask)
    if round_icon:
        draw.ellipse((0, 0, master - 1, master - 1), fill=255)
    else:
        draw.rounded_rectangle((0, 0, master - 1, master - 1), radius=master * 0.22, fill=255)

    output = Image.new("RGBA", (master, master), (0, 0, 0, 0))
    output.paste(canvas, (0, 0), mask)

    # subtle inner rim for depth
    rim = Image.new("RGBA", (master, master), (0, 0, 0, 0))
    rim_draw = ImageDraw.Draw(rim)
    if round_icon:
        rim_draw.ellipse((2, 2, master - 3, master - 3), outline=(255, 255, 255, 30), width=3)
    else:
        rim_draw.rounded_rectangle(
            (2, 2, master - 3, master - 3),
            radius=master * 0.22,
            outline=(255, 255, 255, 30),
            width=3,
        )
    output.alpha_composite(Image.composite(rim, Image.new("RGBA", (master, master), (0, 0, 0, 0)), mask))
    return output.resize((size, size), Image.LANCZOS)


def render_banner() -> Image.Image:
    width, height = 1280, 720
    canvas = Image.new("RGBA", (width, height))
    background = radial_background(1024).resize((width, height), Image.LANCZOS)
    canvas.alpha_composite(background)

    glyph = draw_glow(720).resize((520, 520), Image.LANCZOS)
    canvas.alpha_composite(glyph, (40, 100))

    title_font = ImageFont.truetype(FONT_BOLD, 150)
    tagline_font = ImageFont.truetype(FONT_REGULAR, 44)
    draw = ImageDraw.Draw(canvas)
    draw.text((600, 150), "Lumen", font=title_font, fill=(255, 255, 255, 255))
    draw.text((600, 310), "TV", font=title_font, fill=GOLD)
    draw.rounded_rectangle((606, 500, 700, 508), radius=4, fill=GOLD)
    draw.text((606, 530), "TV gratis dari seluruh dunia", font=tagline_font, fill=(154, 168, 196, 255))

    return canvas.resize((320, 180), Image.LANCZOS)


def main() -> None:
    for density, size in DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)
        render_icon(size, round_icon=False).save(os.path.join(folder, "ic_launcher.png"))
        render_icon(size, round_icon=True).save(os.path.join(folder, "ic_launcher_round.png"))
        print(f"mipmap-{density}: {size}px")

    banner_folder = os.path.join(RES, "drawable-nodpi")
    os.makedirs(banner_folder, exist_ok=True)
    render_banner().save(os.path.join(banner_folder, "banner.png"))
    print("drawable-nodpi/banner.png: 320x180")


if __name__ == "__main__":
    main()
