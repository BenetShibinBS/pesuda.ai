"""Build the PESUDA.AI vector identity and platform icons with Pillow.

Run from any directory: python BuildSupport/build_brand_assets.py
Only visual assets are written; application identifiers and signing are untouched.
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'Source/assets/pesuda'
INDIGO = '#4F46C8'
TEAL = '#168D91'
INK = '#20243C'
MUTED = '#61687E'
TAGLINE = 'Nee Pesu. Naan Ezhuthuren.'
BUBBLE = 'M24 15H40A10 10 0 0 1 50 25V33A10 10 0 0 1 40 43H26L17 49V40A10 10 0 0 1 14 33V25A10 10 0 0 1 24 15Z'

def svg_mark():
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 64 64" role="img" aria-label="PESUDA.AI voice mark">
  <rect x="4" y="4" width="56" height="56" rx="16" fill="{INDIGO}"/>
  <path d="{BUBBLE}" fill="#fff"/>
  <path d="M24 28v4M32 24v10" stroke="{INDIGO}" stroke-width="4" stroke-linecap="round"/>
  <path d="M40 27v5" stroke="{TEAL}" stroke-width="4" stroke-linecap="round"/>
</svg>\n'''

def bitmap(size):
    scale = 8
    # Draw on a 64-unit canvas, supersampling even the 16px favicon.
    n = max(size * 4, 512)
    unit = n / 64
    image = Image.new('RGBA', (n, n))
    draw = ImageDraw.Draw(image)
    def box(coords): return tuple(round(x * unit) for x in coords)
    draw.rounded_rectangle(box((4, 4, 60, 60)), radius=16 * unit, fill=INDIGO)
    draw.rounded_rectangle(box((14, 15, 50, 43)), radius=10 * unit, fill='white')
    draw.polygon([tuple(v * unit for v in p) for p in [(17, 34), (17, 49), (30, 40)]], fill='white')
    for x, y, h, color in [(22, 26, 8, INDIGO), (30, 22, 14, INDIGO), (38, 25, 9, TEAL)]:
        draw.rounded_rectangle(box((x, y, x + 4, y + h)), radius=2 * unit, fill=color)
    return image.resize((size, size), Image.Resampling.LANCZOS)

def main():
    ASSETS.mkdir(parents=True, exist_ok=True)
    mark = svg_mark()
    (ASSETS / 'pesuda-mark.svg').write_text(mark, encoding='utf-8')
    (ASSETS / 'favicon.svg').write_text(mark, encoding='utf-8')
    inner = mark[mark.index('>') + 1:mark.rindex('</svg>')]
    for name, ink, muted in [('pesuda-logo.svg', INK, MUTED), ('pesuda-logo-dark.svg', '#F0F1FC', '#B2B8D0')]:
        logo = f'''<svg xmlns="http://www.w3.org/2000/svg" width="410" height="96" viewBox="0 0 410 96" role="img" aria-label="PESUDA.AI. {TAGLINE}">
  <g transform="translate(4 12) scale(1.125)">{inner}</g>
  <g font-family="Segoe UI, Arial, sans-serif">
    <text x="92" y="49" font-size="32" font-weight="600" fill="{ink}">PESUDA<tspan font-size="25" font-weight="400" fill="{'#7971E5' if name.endswith('dark.svg') else INDIGO}">.AI</tspan></text>
    <text x="94" y="73" font-size="14" fill="{muted}">{TAGLINE}</text>
  </g>
</svg>\n'''
        (ASSETS / name).write_text(logo, encoding='utf-8')
    icon = bitmap(512)
    icon.save(ASSETS / 'pesuda-icon.png')
    bitmap(32).save(ASSETS / 'favicon.png')
    bitmap(48).save(ASSETS / 'pesuda-floating.png')
    icon.save(ASSETS / 'pesuda-windows.ico', sizes=[(n, n) for n in [16, 24, 32, 48, 64, 128, 256]])
    # Keep existing resource filenames for compatibility with the existing builders.
    for path in ['Source/windows/FlowType-brand.png', 'Source/android/app/src/main/res/drawable-nodpi/flowtype_brand.png']:
        icon.save(ROOT / path)
    (ROOT / 'Source/windows/FlowType.ico').write_bytes((ASSETS / 'pesuda-windows.ico').read_bytes())
    print('Generated PESUDA.AI SVG logos, PNG icons, multi-resolution Windows ICO and platform resources.')

if __name__ == '__main__':
    main()
