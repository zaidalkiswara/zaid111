---
name: "Pulse Pastel Bento"
description: "A soft, tactile pastel bento design system with diffused ambient shadows, mesh-tinted gradient cards, and dot-matrix data visualizations."
---

## Overview

Pulse Pastel Bento reimagines phone usage tracking with a calm, tactile editorial feel inspired by modern wellness bento interfaces. Rather than flat white boxes with hairline borders, cards float on a soft cool-pearl canvas (`#F4F5F8`) using diffused ambient shadows and generous `24px` corners. Key metrics sit inside soft pastel-tinted and gentle gradient cards—lavender, coral-peach, and mint-sage—paired with dot-matrix and segmented pill-bar visualizations.

## Colors

The palette pairs a calm daylight canvas (`#F4F5F8`) and crisp white bento surfaces (`#FFFFFF`) with soft pastel fills (`lavender-tint`, `peach-tint`, `mint-tint`, `butter-tint`) for light-tinted tiles, and rich, contrast-verified primary/secondary/tertiary hues for white-text hero cards and active pills.

```yaml
colors:
  lavender-tint: "#ECE9FE"
  peach-tint: "#FFEAE6"
  mint-tint: "#E4F5EA"
  butter-tint: "#FFF3DC"
  sky-tint: "#E6F2FF"
  light:
    primary: "#554AD6"
    on-primary: "#FFFFFF"
    primary-container: "#7268EC"
    on-primary-container: "#0E0E0E"
    secondary: "#B83253"
    on-secondary: "#FFFFFF"
    secondary-container: "#EA6A7D"
    on-secondary-container: "#2C2C2C"
    tertiary: "#1B6B40"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#4BA872"
    on-tertiary-container: "#2F2F2F"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    background: "#F4F5F8"
    on-background: "#16161D"
    surface: "#F4F5F8"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#EFF1F6"
    surface-container: "#E8EBF2"
    surface-container-high: "#E0E4EC"
    on-surface: "#16161D"
    on-surface-variant: "#525563"
    outline: "#6E7381"
    outline-variant: "#D5D9E4"
    amber: "#8A5300"
    on-amber: "#FFFFFF"
    coral: "#C43B5C"
    on-coral: "#FFFFFF"
    cyan: "#006674"
    on-cyan: "#FFFFFF"
  dark:
    primary: "#C4BFFF"
    on-primary: "#23198C"
    surface: "#12131A"
    on-surface: "#E6E7EF"
    on-surface-variant: "#B8BCCB"
    outline: "#8C91A1"
    outline-variant: "#343746"
```

## Typography

**Plus Jakarta Sans** drives headlines and large metric readouts with clean, open geometry, paired with **Spline Sans** for body copy and **Red Hat Mono** for tabular timestamps and percentages.

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 44px
    fontWeight: 700
    lineHeight: 48px
    letterSpacing: -0.75px
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.5px
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 22px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.15px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  body-md:
    fontFamily: "Spline Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 21px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Spline Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 18px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Spline Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Spline Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.25px
  label-sm:
    fontFamily: "Spline Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-md:
    fontFamily: "Red Hat Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
```

## Layout & Spacing

Mobile screens use a dynamic **Bento Grid** at 390px width with `16px` page margins and `12px`–`16px` bento gutters. Cards vary in span and height (hero total card over 2-column staggered bento stat tiles and asymmetric insight cards) to create a natural visual rhythm.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 40px
  page-margin: 16px
```

## Elevation & Depth

Cards rely on **Soft Diffused Shadows** (`0 10px 28px -6px rgba(22, 22, 29, 0.07), 0 2px 6px -1px rgba(22, 22, 29, 0.04)`) and pastel-tinted surface contrast rather than visible borders.

## Shapes

Generous `24px` (`xl`) bento card corners, `16px` (`md`) inner metric tiles, and `9999px` (`full`) pills and dot-matrix/pill-bar chart segments.

```yaml
rounded:
  sm: 8px
  DEFAULT: 14px
  md: 18px
  lg: 22px
  xl: 26px
  full: 9999px
```

## Motion & Micro-interaction

Smooth `180ms` ease-out transitions on pill filters, card hover/tap states, and calendar sheet reveals.

```yaml
motion:
  state-change:
    duration: 180ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 250ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

Calm, observant, and encouraging—like a personal rhythm coach. Sentence-case titles, clean tabular numbers (`7h 42m`, `64 / day`), and concise one-line behavioral takeaways.
