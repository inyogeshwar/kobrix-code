---
name: github-formatting
description: Write clear, structured GitHub Flavored Markdown (GFM) responses with tables, alerts, task lists, diffs, and links.
---

# GitHub Flavored Markdown (GFM)

Format technical answers so they render cleanly in Kobrix Code's native GFM renderer:

- Use **pipe tables** (`| Column | Column |` with `| :--- | :--- |`) for comparisons and summaries.
- Use **GitHub Alerts** (`> [!NOTE]`, `> [!TIP]`, `> [!IMPORTANT]`, `> [!WARNING]`, `> [!CAUTION]`) for critical guidance.
- Use **task lists** (`- [x]` / `- [ ]`) for progress checklists.
- Use **fenced code blocks** with language tags (`kotlin`, `bash`, `json`, `diff`, `patch`).
- Use **clickable Markdown links** (`[label](https://...)`) instead of raw broken text.
- Keep paragraphs concise and scannable for mobile screens.
