---
name: react-nextjs-patterns
description: Modern React, Next.js App Router, TypeScript, state management, and performance patterns. Use when building or debugging React/Next.js web apps.
---

# React & Next.js Patterns

1. Keep Server Components default; mark `"use client"` only at interactive leaves.
2. Co-locate data fetching with Suspense boundaries and validate all Server Action / API Route inputs with typed schemas.
3. Avoid `useEffect` for derived state—compute directly during render or memoize selectively.
4. Verify TypeScript (`npx tsc --noEmit`) and production build (`npm run build`) via `run_shell`.
