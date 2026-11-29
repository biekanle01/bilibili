# Repository Guidelines

## Project Structure & Module Organization

哔哩哔哩（Bilibili） is a split frontend/backend monorepo.

- `backend/` — Spring Boot 4.2 service (Java 17, MyBatis-Plus, MySQL 8, Flyway, Security/JWT, MinIO).
  - `src/main/java/com/example/backend/` layered as `controller/`, `service/` + `service/impl/`, `mapper/`, `entity/`, `dto/`, `vo/`, `common/`, `config/`, `security/`, `storage/`, `processing/`, `scheduler/`, `event/`, `generator/`.
  - `src/main/resources/db/migration/` — Flyway `V{n}__{description}.sql`; `mapper/` — MyBatis XML.
  - `src/test/java/...` mirrors the main package layout.
- `frontend/` — React 19 + Vite 8 + TypeScript + TanStack Query + Orval.
  - `src/pages/`, `src/components/`, `src/contexts/`, `src/lib/`, `src/api/generated/` (generated, never edit).
- `docs/implemented-features.md` — the single source of truth for shipped features. Update it with every new feature.
- `docs/` — technical reference docs: `README.md` (navigation), `tech-stack.md`, `architecture.md`, `database.md`, `api.md`, and `modules/` for per-module implementation details.
- `assets/`, `docker-compose.yml` — local media seed and MySQL/MinIO containers.

## Build, Test, and Development Commands

Backend (from `backend/`):

```powershell
mvn spring-boot:run   # start on :8080, runs Flyway migrations
mvn test              # unit tests (Mockito/standalone MockMvc)
mvn -DskipTests compile
```

Frontend (from `frontend/`):

```powershell
npm install
npm run dev          # Vite dev server on :5173
npm run test         # Vitest
npm run build        # tsc -b && vite build
npm run lint         # oxlint
npm run api:generate # Orval from http://localhost:8080/v3/api-docs (backend must be running)
```

## Code Generation (Mandatory)

- New/extended tables: create the Flyway migration first, then run `generator/CodeGenerator.java` to generate Entity, Mapper, Mapper XML, Service, and ServiceImpl. Never hand-write these boilerplate files.
- Generator is configured for the Velocity engine; run from `backend/` with `DB_PASSWORD`, optional `CODE_INCLUDE_TABLES` (e.g. `video_like`) and `CODE_LOGIC_DELETE_COLUMN`.
- Controllers, DTO/VO, validation, business service methods, custom SQL, auth, transactions, and tests remain handwritten.
- Never overwrite existing business code; the generator skips existing files and generated Controllers are disabled.

## Coding Style & Naming Conventions

- Java: 4-space indent, `PascalCase` classes, `camelCase` methods/fields, records for DTO/VO, constructor injection via `@RequiredArgsConstructor`. DB tables/columns are `snake_case`; API IDs are returned as strings.
- TypeScript/React: 2-space indent, function components (`PascalCase` files), `camelCase` helpers, `@/` path alias, `cn()` for class names.
- Do not modify applied Flyway migrations; add the next version (currently `V17`, next `V18`).
- Do not hand-edit `frontend/src/api/generated/`; regenerate with Orval.
- Use existing `ApiResponse` (`{code,message,data}`) and `ErrorCode`; `code = 0` means success.

## Frontend UI (shadcn) — Mandatory

- Before writing or changing frontend UI, load the project `shadcn` skill and check context with `npx shadcn@latest info --json` from `frontend/`.
- Project: Vite + React 19 + Tailwind v4 (`src/index.css`), base `radix`, style `radix-nova`, icons `lucide-react`, alias `@`.
- Add components with the CLI (`npx shadcn@latest add <name>`) into `src/components/ui`; never hand-roll UI that shadcn already provides. Installed: `alert`, `alert-dialog`, `badge`, `button`, `card`, `dialog`, `field`, `input`, `label`, `pagination`, `popover`, `progress`, `select`, `separator`, `skeleton`, `slider`, `switch`, `table`, `textarea`.
- Run `npx shadcn@latest docs <component>` before using or debugging a component.
- Prefer composition and built-in variants over custom styles: semantic tokens (`bg-primary`, `text-muted-foreground`), `gap-*` instead of `space-y-*`, `size-*`, `truncate`, and `cn()`; no manual `dark:` color overrides or z-index on overlays.
- Forms use `FieldGroup`/`Field`; overlays require a Title; use `Skeleton` for loading and `Alert` for callouts.

## Testing Guidelines

- Backend: JUnit 5 + Mockito, `*Test.java`; controller tests use `MockMvcBuilders.standaloneSetup` and mock services. Cover idempotency, 401/403/404 paths.
- Frontend: Vitest, `*.test.ts` co-located in `src/lib/`; test pure logic/state, not rendered markup.
- Run both suites before committing.

## Commit & Pull Request Guidelines

- Commit messages use Conventional Commits in Chinese, e.g. `feat: 实现个人资料管理功能`, `docs: ...`, `chore: ...`.
- PRs should describe scope, affected modules, verification commands/results, and any migration or config changes. Link related issues; include screenshots for UI changes.

## Security & Configuration

- sensible defaults exist for MySQL (`root/root`) and MinIO (`bilibili/bilibili123456`).
- Public endpoints: auth, video GET (search/filter), category GET, play POST, comment GET, like/favorite-status GET, user space/videos GET, OpenAPI. Everything else requires Bearer JWT (favorite writes, `/api/users/me/favorites`, follow writes, `/api/users/me/following`, `/api/users/me/followers`, `/api/users/me/submissions`, video PUT/DELETE, and all video upload endpoints).
- Never log passwords, tokens, or secrets; keep responses free of stack traces and DB errors.

## Documentation Maintenance

### Technical Documentation Entry Points

Project technical reference docs live in `docs/`:

- `docs/README.md` — documentation navigation and reading routes.
- `docs/tech-stack.md` — actual frameworks, libraries, versions, and their responsibilities.
- `docs/architecture.md` — system overview, module map, module dependencies, global constraints.
- `docs/database.md` — Flyway mechanism, tables, keys, indexes, ER relationships.
- `docs/api.md` — API conventions, authorization boundaries, endpoint catalog, OpenAPI/Orval.
- `docs/modules/` — per-module technical implementation details.

Read only the documents relevant to the task; reading every document before every task is not required. `docs/implemented-features.md` remains the single source of truth for shipped features and test status.

### Before Development

| Task type | Read |
|---|---|
| New business module | `architecture.md`, `tech-stack.md`, related module docs |
| Modify an existing module | `architecture.md`, the module doc |
| Modify an API | `api.md`, the module doc |
| Modify the database | `database.md`, the module doc |
| Upgrade a dependency or replace a technology | `tech-stack.md`, affected module docs |
| Understand the whole system | `README.md`, `architecture.md` |

Verify uncertain details against actual code, config, and Flyway migrations.

### After Development

| Change | Update |
|---|---|
| New business module | `architecture.md`, new or updated module doc, `docs/README.md` module index |
| New or changed module technical approach | The corresponding module doc |
| Changed module internals with long-term reference value | The corresponding module doc |
| Changed module dependencies | `architecture.md`, affected module docs |
| Added or replaced a technology/dependency | `tech-stack.md`, affected module docs |
| Upgraded framework or important dependency version | `tech-stack.md`, module docs if behavior changes |
| Added or changed tables, columns, indexes | `database.md`, module doc if usage changes |
| Added or changed APIs, request/response shapes, auth | `api.md`, module doc if flow changes |
| Documentation structure or reading routes changed | `docs/README.md` |

Usually no technical-reference update is needed for:

- Ordinary bug fixes.
- UI styling changes that do not alter technical approach.
- Internal refactors that do not change module implementation contracts.
- Copy/text-only changes.
- Local optimizations that do not change APIs or data structures.

Do not mechanically edit every document after each task.

### Module Documentation Rules

1. When adding a business module, first decide whether it needs a standalone module doc.
2. Create a standalone doc only when the module has an independent technical approach or maintenance value.
3. When modifying a module, update its module doc first.
4. Do not keep appending module implementation details to `architecture.md`.
5. Do not duplicate the same detailed technical information across multiple docs.
6. If a module is merged, split, or renamed, update the `architecture.md` module index and the `docs/README.md` navigation.
7. Before deleting a module doc, check for references from other docs.

### Documentation Truthfulness

- Base docs on current code, configuration, and migrations.
- Do not infer current implementation from old PRDs.
- Do not describe planned features as implemented.
- Do not invent versions, endpoints, database fields, or code paths.
- When docs and code disagree, trust the code and fix the docs.
- Mark unverifiable information as “待核实” (to be verified) instead of guessing.

### Documentation Report

Add a short “文档维护” note to the final task report:

- Which docs were updated.
- Why they needed updating.
- If nothing was updated, state that the change does not affect technical reference docs.

Do not create new PRDs, development plans, or process summaries for every task.
