---
name: "BlackHole Downloader — Swiss Glass AMOLED"
description: "Pure-black OLED Swiss Glass Minimal design system for BlackHole Downloader with true #000000 canvas, elevated obsidian glass cards, bold Plus Jakarta Sans typography, and crisp signal accents."
---

## Overview

BlackHole Downloader — **Swiss Glass AMOLED** is engineered for OLED displays: a true pitch-black `#000000` canvas for zero-glow background pixels paired with elevated obsidian glass panels (`#0F1014`), hairline specular borders (`#24262E`), bold `Plus Jakarta Sans` typography, and focused signal-red glass accents on priority actions.

## Colors

True `#000000` OLED ground with elevated obsidian glass tiers, crisp `#FFFFFF` ink, and high-contrast signal orange-red accents.

```yaml
colors:
  canvas: "#000000"
  on-canvas: "#FFFFFF"
  glass: "#0F1014"
  on-glass: "#FFFFFF"
  glass-subtle: "#08090B"
  ink: "#FFFFFF"
  ink-muted: "#9CA3AF"
  hairline: "#24262E"
  primary: "#C83700"
  on-primary: "#FFFFFF"
  signal: "#C83700"
  on-signal: "#FFFFFF"
  ok: "#15803D"
  on-ok: "#FFFFFF"
  warn: "#B45309"
  on-warn: "#FFFFFF"
  err: "#DC2626"
  on-err: "#FFFFFF"
```

## Typography

Big, bold `Plus Jakarta Sans` (700/800) drives headlines, live throughput, and percentages, while `IBM Plex Mono` (`tabular-nums`) handles compact telemetry.

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 44px
    fontWeight: 800
    lineHeight: 48px
    letterSpacing: -1.6px
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 32px
    fontWeight: 800
    lineHeight: 36px
    letterSpacing: -1.1px
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 30px
    fontWeight: 800
    lineHeight: 34px
    letterSpacing: -0.9px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 28px
    letterSpacing: -0.5px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 700
    lineHeight: 22px
    letterSpacing: -0.25px
  body-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0px
  label-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-md:
    fontFamily: "IBM Plex Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "IBM Plex Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.02em
```

## Layout & Spacing

Mobile-first `390px` layout with `20px` side margins, generous vertical breathing room (`24px` section gaps), and `108px` bottom clearance so content glides smoothly behind the floating glass navbar.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 20px
  section: 24px
  page-margin: 20px
  nav-clearance: 108px
```

## Elevation & Depth

Depth uses **obsidian glassmorphism** (`backdrop-blur-xl`, `rgba(15, 16, 20, 0.86)` elevated glass cards, and crisp `1px` `rgba(255, 255, 255, 0.14)` specular borders) floating over a true `#000000` OLED canvas.

## Shapes

Smooth, generous pill and squircle radii: `22px` (`lg`) for glass cards, `9999px` (`full`) for glass buttons and the floating glass pill navbar.

```yaml
rounded:
  sm: 10px
  DEFAULT: 16px
  md: 18px
  lg: 22px
  xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Fluid `150ms` spring-like transitions on glass buttons and floating nav pills, animating only `transform`, `opacity`, and color.

```yaml
motion:
  state-change:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.22, 1, 0.36, 1)
```

## Voice & Content Strategy

Minimal, bold, and scannable. Large bold sans headings and tabular percentages lead each card; secondary metadata stays concise and quiet.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`
