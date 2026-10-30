# PESUDA.AI

**Nee Pesu. Naan Ezhuthuren.**

Speak Tamil, Malayalam, English or another supported language. Review, edit and
use the natural English result in the existing Windows or Android workflow.

The mark combines a speech bubble and three simple audio bars. The soft sage final
bar represents the move from spoken input to clear output. Keep the silhouette
uncluttered at 32 pixels; do not add glow, drop shadows or gradient rims.

| Role | Light | Dark |
| --- | --- | --- |
| Existing primary | `#233B2F` | `#D1DFD3` |
| Existing secondary surface | `#E9EFEA` | `#35473D` |
| Brand tile / soft sage bar | `#355F4C` / `#91AE9A` | Same icon colors |
| Existing background | `#EEF3EF` | `#202B26` |
| Existing card | `#F8FAF7` | `#26312C` |
| Existing text | `#20312A` | `#EDF4EE` |
| Existing secondary text | `#65776C` | `#B7C7BD` |

The user's chosen theme is the original sage green combination. Preserve its
light/dark surfaces, gloss, and subtle background treatment. The browser retains
its original green palette (`#146E57`, `#F5F6F0`, `#173C38`).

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
