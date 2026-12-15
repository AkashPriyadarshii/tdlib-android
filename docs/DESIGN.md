# DESIGN.md — tdlib-android

> Precompiled TDLib for Android across all 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`). Synthesized from `gsap.com`, `press.stripe.com`, `typesafe.ai`, `subframe.com`, and `portrait.so`.

## 1. Visual Theme & Atmosphere
- **Aesthetic:** Editorial engineering-datasheet workbench. Crisp archival paper (`#F9F9F6`), `1px` structural hairlines, one obsidian code instrument (`#0E100F`), and one deep green verification signal (`#0F7B45`).
- **Anti-Slop Rules:** No purple/blue gradients, no floating glass blobs, no decorative stock illustrations, no generic SaaS icon-grid cards. Every block carries real specs, coordinates, or receipts. Colour gradients are banned; `linear-gradient` is permitted only for structural purposes — the hero hairline grid and the marquee edge-fade mask — never as a decorative or colour fill.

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
  --inst-mut:     #8C9389;
  --inst-ac:      #56D68B;
  --syn-k:        #89E2AE;
  --syn-s:        #F5C27D;
  --font-display: 'Plus Jakarta Sans', 'Inter', system-ui, -apple-system, sans-serif;
  --font-serif:   'Newsreader', Georgia, serif;
  --font-sans:    'Inter', system-ui, -apple-system, sans-serif;
  --font-mono:    'IBM Plex Mono', ui-monospace, SFMono-Regular, Menlo, monospace;
  --fs-mono:      13px;
  --fs-body:      16px;
  --fs-lead:      20px;
  --fs-h2:        clamp(28px, 3.2vw, 40px);
  --fs-display:   clamp(40px, 5.2vw, 64px);
  --r-pill:       9999px;
  --r-sm:         4px;
  --r-md:         10px;
  --r-lg:         14px;
  --ease-out:     cubic-bezier(0.23, 1, 0.32, 1);
  --ease-snap:    cubic-bezier(0.165, 0.84, 0.44, 1);
  --space-1:      4px;
  --space-2:      8px;
  --space-3:      12px;
  --space-4:      16px;
  --space-5:      20px;
  --space-6:      24px;
  --space-7:      32px;
  --space-8:      48px;
  --space-9:      64px;
  --space-10:     96px;
}
```

## 3. Typography
- **Display:** `Plus Jakarta Sans` (`--fs-display: clamp(40px, 5.2vw, 64px)`, weight `700`, tracking `-0.035em`, line-height `1.02`, `text-wrap: balance`).
- **Editorial Accent:** `Newsreader` italic for subtle contrast phrases.
- **Body:** `Inter` (`16px`, line-height `1.65`, `text-wrap: pretty`).
- **Instrument / Mono:** `IBM Plex Mono` (`12.5px`–`13px`, `tabular-nums`).

## 4. Layout & Geometry
- **Container:** `min(1200px, 92vw)` centered; subpage article measure `860px`.
- **Header:** Sticky `72px` translucent `oklab` glass bar (`backdrop-filter: blur(12px)`), unified across all pages (`Home`, `Setup`, `About`, `Contact`, `GitHub ↗`). At `≤820px` the bar stays a single `72px` row (brand, `⌘K`, `GitHub`, menu button) and the four links live in a menu-button disclosure panel below the bar (`aria-expanded` + label synced by one toggle, `Esc` closes and refocuses the button); above `820px` the links are inline and the menu button is hidden.
- **Mixed Radii:** `9999px` pill CTAs and version badges; `4px`–`10px` architectural frames for code instruments, tables, and cards.
- **Spacing Scale:** `--space-1: 4px`; `--space-2: 8px`; `--space-3: 12px`; `--space-4: 16px`; `--space-5: 20px`; `--space-6: 24px`; `--space-7: 32px`; `--space-8: 48px`; `--space-9: 64px`; `--space-10: 96px`. Use these tokens for padding, margin, and gap where a step matches. Hairlines (`1px`), the `44px` hit target, breakpoints, and container measures are not spacing steps.

## 5. Motion & Accessibility
- Opt-in compositor-only reveals (`opacity`, `transform`) inside `@media (prefers-reduced-motion: no-preference)` with `cubic-bezier(0.23, 1, 0.32, 1)`.
- Visible `:focus-visible` (`2px solid var(--ac)`, `3px` offset) and ≥ `40px` hit targets on standalone interactive controls (buttons, nav links, tabs, toggles). Inline text links inside prose are exempt from the `40px` floor and follow the text line-height instead (~`26px` at `16px`/`1.65`).
- Marquee strip includes an accessible Pause/Play toggle (`aria-pressed`).
