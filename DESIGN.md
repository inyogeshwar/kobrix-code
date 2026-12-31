# DESIGN.md — Kobrix Code

## Theme & Mood
Mobile-first autonomous coding studio with clean **Rose Light** and **Dark Studio** modes, soft top-corner aura gradients, rounded card surfaces, and crisp editorial hierarchy.

## Color Tokens

| Role | Light (Rose) | Dark (Studio) | Usage |
| :--- | :--- | :--- | :--- |
| `bgCanvas` | `#F7F7F9` | `#0C0D12` | Primary screen canvas |
| `cardBg` | `#FFFFFF` | `#161820` | Cards, sheets, settings groups |
| `cardElevated` | `#FBFBFD` | `#1D202B` | Pills, nested rows, secondary chips |
| `cardStroke` | `#EBECEF` | `#2A2E3C` | 1dp subtle borders & outlines |
| `crimsonPrimary` | `#C81E3D` | `#FB4D6D` | Primary actions, titles, active indicators |
| `crimsonBright` | `#E11D48` | `#FF6B84` | Highlighted accents & error states |
| `crimsonSoft` | `#FCE8EC` | `#3A1822` | Icon badges, active chips, soft CTAs |
| `emeraldBadge` | `#10B981` | `#10B981` | Ready/success/verified states |
| `textPrimary` | `#18181B` | `#F4F4F6` | Headings, body text, primary labels |
| `textSecondary` | `#52525B` | `#A1A1AA` | Descriptions & subtitles |
| `textMuted` | `#8A8A94` | `#71717A` | Hints, metadata, timestamps |

## Typography
- **UI Sans:** Default SansSerif (`titleLarge` 20sp Bold, `titleMedium` 15.5sp SemiBold, `bodyLarge` 15sp).
- **Editorial Chat Body:** Serif (`15sp`, `22.5sp` line height) for readable long-form assistant output.
- **Code & Paths:** Monospace (`11–12.5sp`) inside dark terminal/editor surfaces (`#14161D`).

## Radius & Spacing
- **Outer Padding:** `16dp` horizontal.
- **Cards:** `20–26dp` rounded corners with `1dp` `cardStroke`.
- **Pills & Buttons:** `CircleShape` (`50%`) or `28dp` for composer bar.
- **Bottom Sheets:** `28dp` top corners, scrollable inner sections capped cleanly (`heightIn(max = 460.dp)`).

## Interaction & Motion Rules
- **Focused Composer:** Idle shows only `+` attach, input, and Send; Model & Mode pills animate in cleanly on focus/typing/busy.
- **Running Mascot:** Patrols smoothly across the top edge of the composer while `isBusy` is true.
- **Inline Media:** Images & H.264 `.mp4`/`.webm` files inside the active workspace render inline in chat.

## Do's & Don'ts
- **Do:** Always pull colors from `LocalKobrixPalette.current` so Light & Dark modes stay high-contrast.
- **Do:** Keep code & logs inside dark monospace containers (`#14161D`).
- **Don't:** Hardcode `#000000` or `#FFFFFF` text on themed cards.
- **Don't:** Ship plaintext internal prompt playbooks or third-party competitor names in APK assets.
