# DESIGN.md — tdlib-android

> Precompiled TDLib for Android across all 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`). Synthesized from `gsap.com`, `press.stripe.com`, `typesafe.ai`, `subframe.com`, and `portrait.so`.

## 1. Visual Theme & Atmosphere
- **Aesthetic:** Editorial engineering-datasheet workbench. Crisp archival paper (`#F9F9F6`), `1px` structural hairlines, one obsidian code instrument (`#0E100F`), and one deep green verification signal (`#0F7B45`).
- **Anti-Slop Rules:** No purple/blue gradients, no floating glass blobs, no decorative stock illustrations, no generic SaaS icon-grid cards. Every block carries real specs, coordinates, or receipts.

## 2. Color Palette & Tokens
```css
:root {
  --bg:           #F9F9F6;
  --bg-alt:       #EFEFE8;
  --panel:        #FFFFFF;
  --ink:          #111311;
  --dim:          #42463F;
  --mut:          #666B61;
  --line:         rgba(17, 19, 17, 0.10);
  --line-strong:  rgba(17, 19, 17, 0.22);
  --ac:           #0F7B45;
  --ac-hover:     #0B6136;
  --ac-soft:      rgba(15, 123, 69, 0.08);
  --on-ac:        #FBFAF5;
  --inst-bg:      #0E100F;
  --inst-border:  #262A27;
  --inst-ink:     #F2F4EF;
  --inst-dim:     #A1A89E;
  --inst-mut:     #767E73;
  --inst-ac:      #56D68B;
}
```

## 3. Typography
- **Display:** `Plus Jakarta Sans` (`clamp(40px, 5.8vw, 76px)`, weight `700`, tracking `-0.035em`, line-height `1.02`, `text-wrap: balance`).
- **Editorial Accent:** `Newsreader` italic for subtle contrast phrases.
- **Body:** `Inter` (`16px`, line-height `1.65`, `text-wrap: pretty`).
- **Instrument / Mono:** `IBM Plex Mono` (`12.5px`–`13px`, `tabular-nums`).

## 4. Layout & Geometry
- **Container:** `min(1200px, 92vw)` centered; subpage article measure `860px`.
- **Header:** Sticky `72px` translucent `oklab` glass bar (`backdrop-filter: blur(12px)`), unified across all pages (`Home`, `Setup`, `About`, `Contact`, `GitHub ↗`).
- **Mixed Radii:** `9999px` pill CTAs and version badges; `4px`–`10px` architectural frames for code instruments, tables, and cards.

## 5. Motion & Accessibility
- Opt-in compositor-only reveals (`opacity`, `transform`) inside `@media (prefers-reduced-motion: no-preference)` with `cubic-bezier(0.23, 1, 0.32, 1)`.
- Visible `:focus-visible` (`2px solid var(--ac)`, `3px` offset) and ≥ `40px` hit targets on all interactive controls.
- Marquee strip includes an accessible Pause/Play toggle (`aria-pressed`).
