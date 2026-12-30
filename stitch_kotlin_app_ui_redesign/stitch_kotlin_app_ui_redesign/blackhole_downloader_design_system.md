---
name: "BlackHole Downloader — Swiss Glass Minimal"
description: "Minimalist Swiss-inspired daylight glassmorphism design system for BlackHole Downloader with bold sans typography, frosted translucent surfaces, glass pill buttons, and a floating glass navbar."
---

## Overview

BlackHole Downloader pairs **Swiss utility precision**—big bold sans-serif typography, clean tabular percentages, and sharp international orange (`#C83700`) status signals—with **minimalist frosted glassmorphism**. Translucent glass cards, frosted pill buttons, and a floating glass navigation dock sit over a warm daylight ambient canvas (`#F2F2EE`), creating depth through light refraction and negative space rather than heavy borders.

## Colors

Warm alabaster ground with frosted white glass tiers, subtle dark hairlines, deep charcoal ink, and Swiss signal orange accents.

```yaml
colors:
  canvas: "#F2F2EE"
  on-canvas: "#111110"
  glass: "#FFFFFF"
  on-glass: "#111110"
  glass-subtle: "#F9F9F6"
  ink: "#111110"
  ink-muted: "#575752"
  hairline: "#E2E2DC"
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

Big, bold geometric-humanist sans-serif (`Plus Jakarta Sans` 700/800) drives headlines, live throughput, and percentages, while `IBM Plex Mono` (`tabular-nums`) handles compact telemetry.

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

Depth uses **frosted glassmorphism** (`backdrop-blur-xl`, translucent `bg-glass/65` panels, crisp specular `border-glass/80` edges, and soft diffused ambient shadows) layered over a subtle warm daylight gradient canvas.

## Shapes

Smooth, generous pill and squircle radii: `20px` (`lg`) for glass cards, `9999px` (`full`) for glass buttons and the floating glass pill navbar.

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

Minimal, bold, and scannable. Large bold sans headings and percentages lead each card; secondary metadata stays concise and quiet.

## Theme Modes & Accent Chooser

BlackHole supports three surface polarity modes and six user-selectable accent colors inside **Settings → Appearance**, all preserving the same Swiss Glass Minimal geometry and bold sans hierarchy:

- **Light (Default)**: `#F2F2EE` warm alabaster canvas, `rgba(255, 255, 255, 0.70)` frosted glass cards, `#111110` charcoal ink, and a subtle accent-tinted ambient glow.
- **Dark**: `#111215` deep slate canvas, `rgba(28, 30, 36, 0.72)` frosted glass cards, `#F3F4F6` crisp ink, and `1px` `rgba(255, 255, 255, 0.10)` specular glass borders.
- **AMOLED**: `#000000` pure OLED black canvas for zero-glow pixels, `rgba(14, 15, 18, 0.85)` elevated glass cards, `#FFFFFF` primary ink, and hairline `rgba(255, 255, 255, 0.14)` borders.
- **Accent Color Presets**:
  - `Swiss Signal` (`#C83700`) — default international orange-red
  - `Cobalt` (`#2563EB`) — electric blue
  - `Emerald` (`#15803D`) — forest green
  - `Violet` (`#7C3AED`) — royal purple
  - `Amber` (`#B45309`) — warm gold
  - `Graphite` (`#111110` light / `#E5E5E0` dark) — pure monochrome

