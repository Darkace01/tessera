import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

shots, out = Path(sys.argv[1]), Path(__file__).parent.parent / "play" / "images"
fonts = Path(__file__).parent.parent / "app/src/main/res/font"
INK, PAPER, EMBER, MUTED = "#0E0F11", "#F3F1EC", "#FF7A45", "#A9ABB0"
BLOCKS = [((34, 34, 58, 45), PAPER), ((34, 48, 45, 74), PAPER), ((61, 34, 74, 47), EMBER), ((48, 50, 74, 74), PAPER)]


def font(weight, size):
    return ImageFont.truetype(str(fonts / f"chakra_petch_{weight}.ttf"), size)


def logo(side, scale):
    big = side * 4
    image = Image.new("RGB", (big, big), INK)
    draw = ImageDraw.Draw(image)
    for box, colour in BLOCKS:
        draw.rectangle([(v - 54) * scale * big / 108 + big / 2 for v in box], fill=colour)
    return image.resize((side, side), Image.LANCZOS)


def rounded(image, radius):
    mask = Image.new("L", (image.width * 2, image.height * 2), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, *mask.size), radius * 2, fill=255)
    return image, mask.resize(image.size, Image.LANCZOS)


def save(image, name):
    path = out / name
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)
    print(name, image.size, path.stat().st_size // 1024, "KB")


def captioned(source, size, title, name):
    canvas = Image.new("RGB", size, "#24262A")
    draw = ImageDraw.Draw(canvas)
    unit = min(size) / 1080
    face = font("semibold", int(68 * unit))
    lines = title.split("\n")
    y = int(70 * unit)
    for line in lines:
        draw.text((size[0] / 2, y), line, font=face, fill=PAPER, anchor="ma")
        y += int(80 * unit)
    top = y + int(50 * unit)
    shot = Image.open(shots / f"{source}.png").convert("RGB")
    height = size[1] - top - int(50 * unit)
    width = int(shot.width * height / shot.height)
    shot, mask = rounded(shot.resize((width, height), Image.LANCZOS), int(36 * unit))
    left = (size[0] - width) // 2
    draw.rounded_rectangle((left - 3, top - 3, left + width + 2, top + height + 2), int(38 * unit), fill="#4A4E55")
    canvas.paste(shot, (left, top), mask)
    save(canvas, name)


save(logo(512, 1.45).convert("RGBA"), "icon-512.png")

feature = Image.new("RGB", (1024, 500), INK)
feature.paste(logo(400, 1.9), (30, 50))
draw = ImageDraw.Draw(feature)
draw.text((450, 160), "Tessera", font=font("semibold", 100), fill=PAPER)
draw.text((454, 285), "A calmer home screen", font=font("regular", 42), fill=MUTED)
save(feature, "feature-1024x500.png")

phone = [("s1", "Your apps, sorted\ninto drawers"), ("s2", "Weather, tasks and\ntimers on one page"), ("s3", "Every chat and alert\nin one list"),
         ("s5", "Edit your dock\nin place"), ("s4", "Find any app\nfrom A to Z"), ("s6", "Seven clocks,\nyour icons, your size"),
         ("s7", "An icon and colour\nfor every drawer"), ("s8", "Drawers where your\nthumb can reach")]
for number, (source, title) in enumerate(phone, 1):
    captioned(source, (1080, 1920), title, f"phone/{number}.png")
captioned("t7", (1920, 1200), "Everything side by side on a tablet", "tablet-7/1.png")
captioned("t10", (2560, 1600), "Everything side by side on a tablet", "tablet-10/1.png")
captioned("tf", (1920, 1200), "Two panes when you unfold", "tablet-7/2.png")
captioned("tf", (2560, 1600), "Two panes when you unfold", "tablet-10/2.png")
