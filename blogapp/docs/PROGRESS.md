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

## 2026-12-16 - React integration for Phases 1 and 2

Added React work to all ten phases. The untracked sibling blog-app had missing route imports and no API service. Connected accounts, paginated feeds, search, plain text publishing with optional cover, editing, deletion, comments and administrator dashboard to the existing contracts. Older unused components remain off the active routes. No API or schema changes.

Five React tests passed. Build succeeded with html2pdf.js source map and Browserslist warnings. Jest maps Router exports to installed files. The initial redirected database run stalled and its temporary cluster was stopped manually. Updated the isolated runner to copy and invoke the Maven wrapper. All seven Java 21 tests passed including clean and populated PostgreSQL schemas. The cluster stopped successfully.

Next verify both apps together in a browser including revocation and multipart uploads. Finish category management, image replacement and comment deletion. Phase 3 publication and visibility remain pending. Root documentation deletions and IDE files were untouched.

## 2026-12-16 - Phase 3 publication and visibility

Liquibase 004 sets existing articles to public and published with unique post-ID slugs. New slugs survive renames. Legacy create defaults remain public and published. Updates without publication fields retain existing state. The React editor uses separate /api/publication write routes to avoid publishing drafts through older deployments. Deploy the backend first. Older backend versions do not enforce private reads and must not serve traffic after drafts are enabled.

Public lists, search and dashboard totals exclude drafts and private posts. Owners and administrators can access restricted articles through author lists, IDs and slugs, including comments and covers. A shared image requires read access to every associated post. Legacy shared filenames still need reconciliation before media cleanup.

Eight Java 21 tests passed via the wrapper on empty and populated PostgreSQL schemas, including migration replay and anonymous, owner, other user and administrator HTTP access. Applied the migration to the isolated development cluster on 55437 and verified the feed responds. React tests and browser checks are recorded in frontend PROGRESS.md.

Next implement revision history, stale edit detection and scheduling before engagement. Earlier follow-ups for category editing, cover replacement and comment removal remain open.

## Profile editing

Profile updates accept an omitted or unchanged login email and reject replacements by owners and administrators. Name and bio edits preserve the session. Deploy this API before the React profile update. Nine Java 21 tests passed on clean and populated PostgreSQL schemas with the direct runner, including anonymous, owner, non-owner and administrator access.

## 2026-12-17 - Article character limit

Normalize CRLF and CR to LF in PostRequest before validation and storage. Edge textarea insertion confirmed 10,000 characters with 400 newlines serialize to 10,400 in multipart and normalize back exactly. All 10 Java 21 tests passed on clean and populated PostgreSQL, including exact-limit readback and rejection at 10,001.

## 2026-12-17 - Reader interests and saved articles

Liquibase 005 adds reader_categories and saved_posts with cascading cleanup. Registration and profile edits accept categoryIds. Omitted preferences remain unchanged on edit and an empty set includes all topics. Feed, topic pages and search filter before pagination. The authenticated /api/me/saved list uses the current principal and rechecks publication access independently of interests. All 11 Java 21 tests passed on clean and populated PostgreSQL. Restarted the development API with 005 and verified the public feed and unauthenticated list response.

## 2026-12-17 - Add scheduled publishing, revision recovery and article management

Migration 006 stores UTC release times and title and body revisions. Scheduled drafts become published within a 30 second polling interval while the service is up. React sends the row version and receives 409 for a stale edit. Legacy updates without versions remain supported. Categories with articles cannot be deleted. All 12 Java 21 tests passed on empty and populated PostgreSQL.

## 2026-12-17 - Integrate opt-in Spring AI writing suggestions with quotas and author review

Added Spring AI 1.1.8 and migration 007. Authenticated writing operations require consent, reserve a daily attempt and reuse completed results on retry. Usage and optional cost estimates are private. All 13 Java 21 tests passed with the local stub and PostgreSQL. Real model quality and billing were not tested. A full JVM launch is needed for the new classpath.

## 2026-12-17 - Queue private AI cover previews with explicit attachment and expiry

Migration 008 queues cover jobs for saved posts. APP_AI_IMAGEMODEL enables generation with an enabled provider supporting base64 images at /v1/images/generations. Briefs are cleared after processing and previews expire in an hour. Attachment checks ownership, requester and article version. 14 Java tests passed with the local HTTP stub and isolated PostgreSQL. No paid calls or live deployment. Remaining work includes vector search, recommendations, grounded chat and author analytics.

## 2026-12-17 - Add personalized discovery, hybrid search and article chat with verified citation numbers

Migration 009 stores opt-in article vectors. All 15 tests passed with Java 21, clean and populated PostgreSQL and a local HTTP stub. Isolated pgvector SQL and the native array fallback passed. Provider relevance was not tested. See AI_INTEGRATION.md for configuration. Next is Phase 8 reading sessions and author analytics.

## 2026-12-17 - Connect InkMind to OpenAI with explicit author review and request safeguards

Use OPEN_API_KEY in IntelliJ. Spring Boot 3.5.15 and Spring AI 1.1.8 ChatClient passed Java 21 dependency resolution and compilation. Added opt-in article context for cover jobs in migration 010, an admin model metadata probe, related articles and writing policy checks. All 23 tests passed on isolated PostgreSQL including populated migration, disabled startup, mock errors, permissions and idempotency. See AI_INTEGRATION.md and InkMind.postman_collection.json. No live provider calls or deployment.
