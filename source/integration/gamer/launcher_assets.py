"""Create Android TV launcher artwork for Android 9 and 14 from the Arcade brand."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import re
import sys

root = Path(sys.argv[1])
patch = Path(sys.argv[2])
res = root / "app/src/main/res"
manifest = root / "app/src/main/AndroidManifest.xml"
source = patch.parent / "library/assets/arcade_brand.webp"
assert source.is_file(), f"Missing MOAI GAMER circular artwork: {source}"
logo = Image.open(source).convert("RGBA")

def square(size):
    canvas = Image.new("RGBA", (size, size), (4, 15, 46, 255))
    # Preserve the complete circular logo and neon edge.
    margin = round(size * 0.045)
    scaled = logo.resize((size - 2*margin, size - 2*margin), Image.Resampling.LANCZOS)
    canvas.alpha_composite(scaled, (margin, margin))
    return canvas

for folder, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96),
                     ("xxhdpi", 144), ("xxxhdpi", 192)):
    dest = res / ("mipmap-" + folder)
    dest.mkdir(parents=True, exist_ok=True)
    square(size).convert("RGB").save(dest / "moai_gamer_launcher.png", optimize=True)

# The adaptive foreground stays inside Android's center safe area (66 dp of 108 dp).
fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
size = 268
fg.alpha_composite(logo.resize((size, size), Image.Resampling.LANCZOS),
                   ((432-size)//2, (432-size)//2))
dest = res / "drawable-nodpi"
dest.mkdir(parents=True, exist_ok=True)
fg.save(dest / "moai_gamer_launcher_foreground.png", optimize=True)

bg = res / "drawable/moai_gamer_launcher_background.xml"
bg.parent.mkdir(parents=True, exist_ok=True)
bg.write_text('<?xml version="1.0" encoding="utf-8"?>\n'
              '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">'
              '<solid android:color="#061437"/></shape>\n', encoding="utf-8")
adaptive = res / "mipmap-anydpi-v26"
adaptive.mkdir(parents=True, exist_ok=True)
(adaptive / "moai_gamer_launcher.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">'
    '<background android:drawable="@drawable/moai_gamer_launcher_background"/>'
    '<foreground android:drawable="@drawable/moai_gamer_launcher_foreground"/>'
    '</adaptive-icon>\n', encoding="utf-8")

# Android TV leanback uses a wide 16:9 banner (640x360 for HD/4K launchers).
w, h = 640, 360
banner = Image.new("RGB", (w, h))
pixels = banner.load()
for y in range(h):
    for x in range(w):
        t = x / (w - 1)
        pixels[x, y] = (round(3 + 8*t), round(17 + 26*t), round(54 + 64*t))
draw = ImageDraw.Draw(banner)
draw.rounded_rectangle((10, 10, w-11, h-11), radius=28, outline=(21, 203, 249), width=4)
mark = logo.resize((290, 290), Image.Resampling.LANCZOS)
banner.paste(mark, (28, 35), mark)
# Use a font installed on the current runner (Linux or Windows).
font_candidates = [
    Path("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"),
    Path("/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf"),
    Path("C:/Windows/Fonts/arialbd.ttf"),
    Path("C:/Windows/Fonts/segoeuib.ttf"),
]
def font(sz):
    for path in font_candidates:
        if path.is_file():
            try:
                return ImageFont.truetype(str(path), sz)
            except OSError:
                pass
    return ImageFont.load_default(size=sz)
draw.text((330, 112), "MOAI", font=font(64), fill=(245, 249, 255),
          stroke_width=1, stroke_fill=(0, 40, 80))
draw.text((330, 190), "GAMER", font=font(48), fill=(22, 227, 255))
draw.text((332, 262), "TV  |  ARCADE", font=font(21), fill=(181, 212, 244))
banner.save(dest / "moai_gamer_tv_banner.webp", "WEBP", quality=92, method=6)

# Apply at both application and Leanback launcher Activity levels.
xml = manifest.read_text(encoding="utf-8")
assert re.search(r'<application\b[^>]*android:icon=', xml, re.S), "Application icon missing"
xml, n = re.subn(r'android:icon="@[^"]+"', 'android:icon="@mipmap/moai_gamer_launcher"', xml)
assert n >= 1, "No icon reference replaced"
xml = re.sub(r'android:roundIcon="@[^"]+"', 'android:roundIcon="@mipmap/moai_gamer_launcher"', xml)
if 'android:roundIcon=' not in xml:
    xml = xml.replace('android:icon="@mipmap/moai_gamer_launcher"',
                      'android:icon="@mipmap/moai_gamer_launcher"\n        android:roundIcon="@mipmap/moai_gamer_launcher"', 1)
xml, n = re.subn(r'android:banner="@[^"]+"',
                 'android:banner="@drawable/moai_gamer_tv_banner"', xml)
assert n >= 1, "Android TV banner reference missing"
manifest.write_text(xml, encoding="utf-8")
assert (res / "mipmap-anydpi-v26/moai_gamer_launcher.xml").is_file()
print(f"MOAI GAMER launcher: 5 densities + adaptive icon + 640x360 TV banner; {n} banner references")
