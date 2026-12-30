---
name: skill-creator
description: Create, repair or review agent skills (SKILL.md files) for this project, with a good trigger description and lean instructions.
---

# Skill Creator

A skill is a folder with a `SKILL.md` (and optional helper files). Only its `name` and `description` are always visible to the agent, so the description decides when it gets loaded.

## Where to put it

Create project skills at `.kobrix/skills/<skill-name>/SKILL.md` or `.opencode/skills/<skill-name>/SKILL.md` in the workspace (lowercase letters, digits and hyphens for the folder name).

## SKILL.md format

```markdown
---
name: my-skill
description: One sentence saying WHAT it does and WHEN to use it, with the words a user would actually say.
---

# Title
Short, imperative instructions.
```

## Writing rules

1. **Description is the trigger.** Include the situations and keywords that should load it. Add a "do not use for" clause when neighbours could be confused.
2. **Keep the body short** (under ~150 lines). Write project conventions, exact commands, gotchas, and output formats.
3. **One job per skill.** Split unrelated workflows.
4. **Be concrete**: commands, file paths, checklists and examples beat prose.
5. **No secrets** and no machine-specific hardcoded credentials.
