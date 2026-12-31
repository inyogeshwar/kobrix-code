---
name: mcp-tool-orchestration
description: Best practices for discovering and chaining remote Streamable HTTP MCP connectors (Context7, DeepWiki, Exa, Cloudflare, Supabase, Linear, Notion, local bridges). Use when querying external docs, repos, or SaaS APIs via mcp_call.
---

# MCP Connector Orchestration

1. Check `# Enabled MCP Connectors` in the system prompt for `server_id` and discovered `tool_name`s.
2. **Library / Framework Docs (`context7`)**: Resolve library ID first, then query targeted docs before guessing unfamiliar APIs.
3. **GitHub Repository Deep Dive (`deepwiki`)**: Query architecture, call paths, or implementation details of any public GitHub repo (e.g. `godotengine/godot`, `facebook/react`, `ktorio/ktor`).
4. **Live Web / Code Search (`exa-search` / `exa`)**: Use for up-to-date release notes, error codes, or docs.
5. Pass `arguments` as a valid JSON object matching the tool's expected keys; fall back to `web_fetch` or `browser` if a connector is disabled or unreachable.
