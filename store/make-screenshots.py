"""Frames raw emulator screenshots (1080x2400) as 1080x1920 Play Store images.

python store/make-screenshots.py store/raw
Google allows at most a 2:1 shape, so the raw ones can't be uploaded as they are.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
FONT = ROOT.parent / "app/src/main/res/font/spacegrotesk_bold.ttf"
SHOTS = [
    ("session", "Hear the take, rate it together"),
    ("sessions", "Every practice in one place"),
    ("setlist", "Set lists the whole band can edit"),
    ("chat", "Chat with your band"),
    ("song", "Write lyrics together"),
    ("band", "Bring your band along"),
]
W, H, TOP, SHOT_W = 1080, 1920, 210, 900

for n, (name, caption) in enumerate(SHOTS, 1):
    raw = Image.open(Path(sys.argv[1]) / f"{name}.png").convert("RGB")
    raw = raw.crop((0, 130, 1080, 2270))  # without the status and navigation bars
    raw = raw.resize((SHOT_W, round(raw.height * SHOT_W / raw.width)), Image.LANCZOS)
    out = Image.new("RGB", (W, H), "#24282d")
    size = 62
    font = ImageFont.truetype(str(FONT), size)
    while font.getlength(caption) > W - 100:
        size -= 2
        font = ImageFont.truetype(str(FONT), size)
    draw = ImageDraw.Draw(out)
    draw.text((W / 2, TOP / 2 + 5), caption, font=font, fill="#e8e6e1", anchor="mm")
    mask = Image.new("L", raw.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, raw.width - 1, raw.height + 60), 44, fill=255)
    out.paste(raw, ((W - SHOT_W) // 2, TOP), mask)
    out.save(ROOT / f"screenshot-{n}-{name}.png", optimize=True)
