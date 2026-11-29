# Repository Guidelines

## Project Structure & Module Organization

Bilibili MVP is a split frontend/backend monorepo.

- `backend/` — Spring Boot 4.2 service (Java 17, MyBatis-Plus, MySQL 8, Flyway, Security/JWT, MinIO).
  - `src/main/java/com/example/backend/` layered as `controller/`, `service/` + `service/impl/`, `mapper/`, `entity/`, `dto/`, `vo/`, `common/`, `config/`, `security/`, `storage/`.
  - `src/main/resources/db/migration/` — Flyway `V{n}__{description}.sql`; `mapper/` — MyBatis XML.
  - `src/test/java/...` mirrors the main package layout.
- `frontend/` — React 19 + Vite 8 + TypeScript + TanStack Query + Orval.
  - `src/pages/`, `src/components/`, `src/contexts/`, `src/lib/`, `src/api/generated/` (generated, never edit).
- `docs/implemented-features.md` — the single source of truth for shipped features. Update it with every new feature.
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
- Do not modify applied Flyway migrations; add the next version (currently `V12`).
- Do not hand-edit `frontend/src/api/generated/`; regenerate with Orval.
- Use existing `ApiResponse` (`{code,message,data}`) and `ErrorCode`; `code = 0` means success.

## Frontend UI (shadcn) — Mandatory

- Before writing or changing frontend UI, load the project `shadcn` skill and check context with `npx shadcn@latest info --json` from `frontend/`.
- Project: Vite + React 19 + Tailwind v4 (`src/index.css`), base `radix`, style `radix-nova`, icons `lucide-react`, alias `@`.
- Add components with the CLI (`npx shadcn@latest add <name>`) into `src/components/ui`; never hand-roll UI that shadcn already provides. Installed: `alert`, `alert-dialog`, `badge`, `button`, `card`, `dialog`, `field`, `input`, `label`, `pagination`, `popover`, `progress`, `select`, `separator`, `skeleton`, `slider`, `switch`, `textarea`.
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
