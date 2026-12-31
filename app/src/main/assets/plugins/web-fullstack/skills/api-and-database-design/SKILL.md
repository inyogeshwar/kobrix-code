---
name: api-and-database-design
description: REST/GraphQL API endpoints, SQL/NoSQL schema migrations, pagination, auth middleware, and error handling. Use when building backends or database layers.
---

# API & Database Design

1. Validate request bodies and query params at the boundary; return consistent structured errors (`400`/`401`/`403`/`404`/`409`).
2. Use parameterized queries / prepared statements—never interpolate user input into SQL.
3. Index foreign keys and frequent filter/sort columns; paginate list endpoints (`limit` + cursor/offset).
4. Wrap multi-step state mutations in database transactions.
