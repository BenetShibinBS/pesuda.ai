# PESUDA.AI

**Nee Pesu. Naan Ezhuthuren.**

Speak Tamil, Malayalam, English or another supported language. Review, edit and
use the natural English result in the existing Windows or Android workflow.

The mark combines a speech bubble and three simple audio bars. The teal final
bar represents the move from spoken input to clear output. Keep the silhouette
uncluttered at 32 pixels; do not add glow, drop shadows or gradient rims.

| Role | Light | Dark |
| --- | --- | --- |
| Primary indigo | `#4F46C8` | `#AAA4FF` |
| Violet surface | `#EFEDFC` | `#303249` |
| Teal accent | `#168D91` | `#71D0CA` |
| Background | `#F7F8FC` | `#202337` |
| Card | `#FFFFFF` | `#292D43` |
| Text | `#20243C` | `#F0F1FC` |
| Secondary text | `#61687E` | `#B2B8D0` |

Use Segoe UI on Windows and the system sans serif on Android and web. PESUDA
is semibold and dominant; .AI is smaller, regular and readable. Never change
the spelling or the tagline. Keep one waveform-bar width of space around the
mark. Use the light or dark wordmark appropriate to its background.

`pesuda-mark.svg` is the scalable mark; `pesuda-logo.svg` and
`pesuda-logo-dark.svg` contain the wordmark and tagline. PNGs include a 512px
app icon, 48px floating icon and 32px favicon. The Windows ICO contains
16, 24, 32, 48, 64, 128 and 256px images. Android also has adaptive launcher
resources and a monochrome notification mark in its resource directory.

Regenerate raster assets and vectors with
`python BuildSupport/build_brand_assets.py` (Pillow required). Existing
platform resource filenames are retained so build and installer configuration,
package IDs, authentication callbacks and local settings remain compatible.
