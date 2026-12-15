# Implementation progress

## 2026-12-15 — Phases 1 and 2

Inspected Git status, Boot 3.3.5 configuration, security filter, user registration, services, entities, repository queries, controllers and the single context test. The dashboard move and local changes were already present. Tracked target binaries remain untouched. Tests ran in separate directories.

Implemented the following changes in the Maven module.

- Server-assigned registration roles, separate input records, password-free user responses, account-wide JWT revocation, expiry handling and ownership checks for profiles, posts, images and comments. Category writes and dashboard access require admin.
- JPEG and PNG decoding, size bounds, generated names, path restrictions, transactional replacement and direct post deletion cleanup. Restricted post pagination and sorting.
- Boot 3.5.15, Springdoc 2.8.9, MapStruct 1.6.3 with Lombok processors, constructor-injected services, read-only and write transactions, lazy associations, entity graphs, batching, PageResponse, API errors, audit timestamps and optimistic versions. Removed ModelMapper, manual CommentMapper and concrete PostResponse.
- PostgreSQL Liquibase changesets 001–003, Hibernate validation, external settings, production profile, Maven wrapper configuration and setup documentation.

### Verification

- scripts/test-postgres.ps1 ran Maven with Java 21 and a new PostgreSQL 17.2 cluster. Seven tests passed, zero failures, errors or skips. Four MockMvc application tests, one populated baseline test applying Liquibase twice and two JWT unit tests. The cluster stopped successfully.
- The first script run stopped on a Mockito stderr warning. The corrected runner checks Maven status. Dynamic Mockito agent loading still emits a warning.
- mvnw.cmd -v reported Maven 3.9.11 and Java 21.0.5. git diff --check passed for tracked source and pom.xml.
- No existing database was migrated. No paid provider, remote push or Git index change was made.

### Next session

1. Read AGENTS.md and inspect git status including pre-existing staged source and target files. Keep generated output out of commits. Follow LOCAL_SETUP.md and DATABASE_DESIGN.md. Use a restored non-production database for the deployment rehearsal. Verify users_seq, foreign keys, uniqueness, role assignments, media and record counts. Rotate historical credentials before deployment.
2. Run scripts/test-postgres.ps1. Extend tests for concurrent profile updates, media rollback and admin cascade deletion. Existing user/category cascading deletes may leave media orphans. Reconcile shared legacy filenames before automated cleanup. Current optimistic locks cover overlapping transactions only.
3. Begin Phase 3 with an additive changelog for publication status, visibility and unique slugs. Backfill existing articles as published and public. Enforce visibility consistently on every listing, detail, comment, media and search route before allowing private drafts. Add revision and scheduling tests before engagement features.
4. Follow IMPLEMENTATION_PLAN.md for Phases 4–10. No AI, Kafka, Redis, vector retrieval, author analytics, Testcontainers, Docker, CI or monitoring stack was introduced in this session.
