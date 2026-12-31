---
name: motion-graphics
description: Programmatic video, animation timing, FFmpeg encoding, and inline media verification workflows.
---

# Motion Graphics & Media Workflow

1. Prefer clean vector/canvas/CSS animations with crisp easing curves and consistent frame pacing.
2. When rendering video via FFmpeg/Node/Python, output H.264 `.mp4` (`yuv420p`, `+faststart`) for instant mobile inline playback.
3. Save generated `.mp4` or `.png` artifacts directly inside the active project folder so Kobrix renders them inline in chat.
4. Verify duration, resolution, and playback after rendering.
