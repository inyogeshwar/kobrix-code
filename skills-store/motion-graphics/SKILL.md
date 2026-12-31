---
name: motion-graphics
description: Code-driven motion graphics, choreography, easing tables, kinetic typography, explainer pacing, and H.264 MP4 rendering for mobile inline playback.
---

# Motion Graphics & Choreography Skill

## 1. Timing & Easing Curves
- **Micro-interactions (120–180ms):** Button taps, toggles, chips (`cubic-bezier(0.2, 0.0, 0.0, 1.0)`).
- **UI Transitions (220–320ms):** Sheets, cards, modals (`cubic-bezier(0.05, 0.7, 0.1, 1.0)` emphasized decelerate).
- **Hero / Title Entrances (400–650ms):** Stagger siblings by 40–80ms; settle smoothly with zero robotic linear stops.
- **Exits:** 20–30% faster than entrances (`ease-in`).

## 2. Choreography & Hierarchy
- **One primary focal point per beat.** Avoid competing zooms/spins at the same instant.
- **Safe margins:** Keep kinetic titles inside the central 80% safe zone (mobile 9:16 and 16:9).
- **Contrast & Readability:** Hold each headline long enough to read comfortably (minimum ~0.25s per word + 0.5s buffer).
- **Explainer Pacing:** Alternate energy between **Hook (0–3s)** → **Clear Build** → **Visual Proof / Data Motion** → **Resolved CTA**.

## 3. Code-Driven Pipelines (Web / Canvas / FFmpeg / Remotion / Lottie)
- Prefer GPU-friendly transforms (`transform`, `opacity`) over layout thrashing (`width`, `height`, `top`, `left`).
- For **MP4 rendering**, always encode mobile-compatible H.264:
  `ffmpeg -y -i input -c:v libx264 -pix_fmt yuv420p -movflags +faststart -c:a aac -b:a 128k output.mp4`
- Save generated `.mp4`, `.webm`, or `.png` artifacts directly inside the active project folder so **Kobrix Code renders & plays them inline inside chat**.

## 4. Verification
- Check duration, resolution, audio sync, and aspect ratio (`ffprobe`) before finishing.
- Verify no text clipping, flash frames, or dropped beats.
