---
name: skill-authoring
description: Author concise, reusable SKILL.md playbooks compatible with Kobrix Code and open agent ecosystems.
---

# Skill Authoring Guide

A skill provides focused procedural guidance loaded only when relevant.

## Structure

Create a folder `<skill-id>/SKILL.md` with YAML frontmatter:

```markdown
---
name: my-skill
description: One-line summary of when to use this skill.
---

# Skill Title

Clear, actionable steps, guardrails, and verification checks.
```

## Best Practices

1. Keep instructions concise, concrete, and mobile-friendly.
2. Separate **what tools do** from **how the workflow should be executed**.
3. Never hardcode secrets, API keys, or platform-violating instructions.
4. Test the skill inside `.kobrix/skills/<skill-id>/SKILL.md` before sharing it in a remote store.
