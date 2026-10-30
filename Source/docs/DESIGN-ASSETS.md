# Windows design assets

The Windows interface takes general visual direction from the user's latest supplied reference: pastel surfaces, rounded controls and a glossy sphere motif. It uses a desktop dictation layout, FlowType branding and a custom procedural pink-and-cyan glass sphere rather than the reference's wallet page or artwork.

The supplied reference image is not embedded in the executable, copied into the project or used as an application asset. There are no stock robot images, downloaded icon packs, web fonts or additional third-party design dependencies in this update.

The new artwork and controls are drawn directly from the supplied C# source:

- `AssistantOrb`: custom curved sphere geometry, pink/cyan gradient, reflections, highlights and a microphone listening-state detail.
- `ModernButton`: pill geometry, microphone/copy line icons and state colors.
- `SurfacePanel`: rounded panel geometry, highlights and a subtle shadow.
- `UiPalette`: pastel pink, lilac and cyan accents in light and dark palettes.

Text uses the Segoe UI font installed with Windows; no font file is bundled. The new graphics can be modified in source without an external illustration tool or paid asset library. This file records the assets used in this update; it is not a trademark clearance or a license for any unrelated third-party material.
