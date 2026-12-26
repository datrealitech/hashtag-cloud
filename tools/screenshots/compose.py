"""Frames raw captures for the README and draws its banner.

Usage: python tools/screenshots/compose.py RAW_DIR   (from the repository root)
"""
import sys

from PIL import Image, ImageDraw, ImageFont

RAW, OUT = sys.argv[1], ".github/assets"
INK, WASH, COBALT, MANGO, PINK, MINT, MUTED = "#1B1A3A", "#EEF1FF", "#2F3BD6", "#FFC93C", "#FF5C8A", "#19B98A", "#57577A"
SCALE = 2  # Shapes are drawn larger and shrunk for smooth edges.


def font(weight, size):
    return ImageFont.truetype(f"app/src/main/res/font/be_vietnam_pro_{weight}.ttf", size)


def phone(name, width, shadow):
    """The capture in an outlined, rounded frame on a hard shadow."""
    w = width * SCALE
    raw = Image.open(f"{RAW}/{name}.png").convert("RGB")
    h = raw.height * w // raw.width
    edge, drop, radius = w // 60, w // 32, w // 11
    frame = Image.new("RGBA", (w + drop, h + drop))
    draw = ImageDraw.Draw(frame)
    draw.rounded_rectangle((drop, drop, w + drop - 1, h + drop - 1), radius, shadow)
    mask = Image.new("L", (w, h))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius, 255)
    frame.paste(raw.resize((w, h), Image.LANCZOS), (0, 0), mask)
    draw.rounded_rectangle((0, 0, w - 1, h - 1), radius, outline=INK, width=edge)
    return frame


def shrink(image):
    return image.resize((image.width // SCALE, image.height // SCALE), Image.LANCZOS)


def chip(text, shadow, tilt):
    face = font("bold", 30 * SCALE)
    w, h = int(face.getlength(text)) + 48 * SCALE, 60 * SCALE
    pad = 24 * SCALE
    image = Image.new("RGBA", (w + 2 * pad, h + 2 * pad))
    draw = ImageDraw.Draw(image)
    box = lambda d: (pad + d, pad + d, pad + d + w, pad + d + h)
    draw.rounded_rectangle(box(6 * SCALE), h // 2, shadow)
    draw.rounded_rectangle(box(0), h // 2, "white", INK, 4 * SCALE)
    draw.text((pad + w // 2, pad + h // 2), text, INK, face, anchor="mm")
    return image.rotate(tilt, Image.BICUBIC, expand=True)


def banner():
    image = Image.new("RGB", (1600 * SCALE, 760 * SCALE), WASH)
    draw = ImageDraw.Draw(image)
    s = lambda *values: tuple(v * SCALE for v in values)
    # The app's logo: a cloud with a hash sign.
    for offset, colour, grow in ((8, INK, 5), (0, INK, 5), (0, MANGO, 0)):
        x, y = 100 + offset, 118 + offset
        draw.rounded_rectangle(s(x - grow, y + 52 - grow, x + 132 + grow, y + 104 + grow), (26 + grow) * SCALE, colour)
        draw.ellipse(s(x + 10 - grow, y + 18 - grow, x + 76 + grow, y + 84 + grow), colour)
        draw.ellipse(s(x + 36 - grow, y - 4 - grow, x + 122 + grow, y + 82 + grow), colour)
    for line in ((160, 156, 154, 202), (184, 156, 178, 202), (144, 170, 193, 170), (141, 188, 190, 188)):
        draw.line(s(*line), INK, 8 * SCALE)
    draw.text(s(95, 246), "hashcloud", COBALT, font("extrabold", 114 * SCALE))
    for i, line in enumerate(("Share files with a hashtag.", "Everyone who joins gets them.")):
        draw.text(s(102, 418 + i * 56), line, MUTED, font("medium", 40 * SCALE))
    x = 76
    for text, shadow, tilt in (("#photos", PINK, 4), ("#docs", MINT, -3), ("#team", MANGO, 2)):
        tag = chip(text, shadow, tilt)
        image.paste(tag, s(x, 560), tag)
        x += tag.width // SCALE - 40
    for name, width, position, shadow in (("preview", 270, (1250, 150), MINT), ("home", 270, (780, 110), PINK), ("hashtag", 290, (1015, 50), COBALT)):
        shot = phone(name, width, shadow)
        image.paste(shot, s(*position), shot)
    shrink(image).save(f"{OUT}/banner.png", optimize=True)


SHADOWS = (COBALT, PINK, MINT, MANGO)
for index, name in enumerate(("login", "home", "hashtag", "preview", "members", "qr", "join", "profile")):
    shrink(phone(name, 480, SHADOWS[index % 4])).quantize(256, dither=Image.Dither.NONE).save(f"{OUT}/{name}.png", optimize=True)
banner()
