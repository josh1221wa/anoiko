# Anoiko design

The design for Anoiko: design foundations, the app map and mockups of every screen.

The written spec lives in [`../CLAUDE.md`](../CLAUDE.md). This folder and CLAUDE.md should always agree.

## What's here

| Path | What it is |
|---|---|
| [`mockups/index.html`](mockups/index.html) | **Start here.** A gallery of every board. Open it in any browser. |
| `mockups/*.html` | One standalone page per board, rendered from the canvas source. |
| `canvas-source/*.dc.html` | The original canvas files (Design Component format). They only render inside the Claude canvas. |
| `canvas-source/canvas.json` | Board layout, titles and section notes from the canvas. |
| `build-previews.mjs` | Rebuilds `mockups/` from `canvas-source/`. |

The pages need an internet connection only to load the Literata and Inter fonts from Google Fonts. Without one, they fall back to system fonts.

## Boards

| Board | Screens |
|---|---|
| Foundations | Brand, principles, color (Night and Parchment), type, the wall motif, components, voice |
| App map & flow | First launch, unlock, everything opened from Today |
| First launch | 01 Welcome · 02 Your habit · 02b "Something else" · 03 Your reasons · 04 Privacy & app lock |
| Today | 05 Today · 06 Reset sheet · 07 After a reset · 08 Milestone moment · 09 Today in Parchment |
| Urges & Steady | 10 Steady · 11 Log an urge · 12 Urges tab · 12b Empty state |
| Progress & milestones | 13 Progress tab · 13b Calendar with a relapse tapped · 13c Calendar with a held day tapped |
| Settings, backup & lock | 15 Settings · 16 Export backup · 17 App lock |
| Wall stages | 18 First course → Home (days 14–365) · 19 Today at 95 days |
| Settlement stages | 20 Hearth → Parthenon (days 548–3,650) · 21 Today at 2 years |

## Updating after the canvas changes

1. Update the files in `canvas-source/` (edit them directly, or re-export them from the design canvas).
2. Rebuild the standalone pages:

   ```bash
   node build-previews.mjs
   ```

The pages show each board in its default (Night) theme. To render a board in Parchment, change the `theme` default from `"dark"` to `"light"` in that board's `data-props`, then rebuild.
