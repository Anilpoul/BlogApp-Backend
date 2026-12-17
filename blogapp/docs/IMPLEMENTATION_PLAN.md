# BlogApp implementation plan

Start from the Maven module in blogapp. Preserve the working tree's dashboard move and security edits. Existing generated target files are tracked, so build in an isolated copy.

1. Stabilize authentication, revoke sessions durably, restrict registration and writes, validate pagination and media. Exercise authorization through HTTP.
2. Replace runtime mapping, isolate input contracts, add transaction boundaries and fetch plans. Baseline the Hibernate tables with Liquibase, validate mappings and test both empty and populated databases. Keep existing JSON names.
3. Add publication states and visibility first. Backfill legacy posts as public and published. Add revisions, scheduling, engagement and discovery only behind shared visibility rules.
4. Add opt-in Spring AI providers, deterministic mocks, durable idempotency and atomic quota accounting before any billable operation.
5. Add structured writing suggestions with author review.
6. Add asynchronous image jobs with explicit attachment and expiry.
7. Add pgvector and text retrieval, visibility-filtered recommendations and cited article chat.
8. Define reading sessions and aggregate real author metrics before generating insights.
9. Introduce Redis for measured public hot paths and Kafka for outbox-backed jobs with idempotent consumers.
10. Verify integration, packaging, CI and monitoring. Each increment requires regression tests, migration review, diff review and a progress entry.

## React frontend delivery by phase

Work from the Git root. The React app lives in blog-app and the Java module in blogapp. Run npm.cmd start from blog-app on localhost port 3000. REACT_APP_API_URL defaults to http://localhost:8080/api. Set it at build time for deployment and configure CORS_ORIGINS on the server. Keep secrets out of browser configuration.

1. Connect registration, login, account-wide logout and expiry. Guard author routes and the administrator dashboard. Test anonymous, owner, other user and administrator access, including direct links. Enforce permissions on the server.
2. Connect profiles, articles, categories, multipart creation, comments and dashboard charts. Preserve postTitle and content. Map pageNumber/pageSize for feeds and page/size for search. Cover validation, empty pages and failures. Follow up with category administration, cover replacement and comment deletion once ownership is available to the UI.
3. Once visibility checks cover every read path, add draft and published views, visibility selection, slug links with numeric fallback, revision comparison, scheduling with timezone preview and conflict recovery. Test private links, search, comments and media with separate accounts before enabling engagement.
4. Show provider consent, remaining quota and clear disabled states. Keep one request ID per operation across retries. Use mocked providers in tests.
5. Preview writing suggestions as a diff. Require explicit author acceptance, preserve undo and keep rejected text out of the article.
6. Show queued, failed, expired and completed image jobs. Preview before attaching and test retries and expiry.
7. Add permission-aware recommendations and cited chat links. Clear results on account changes and handle withdrawn sources.
8. Capture reading activity with consent and deduplicate sessions. Show author-only metrics with sample sizes and empty states before insights.
9. Refresh stale public lists after writes. Track asynchronous job status across reloads and deduplicate notifications. Keep private data out of shared caches.
10. Run npm.cmd test -- --watchAll=false --runInBand and npm.cmd run build in CI. Exercise account and publishing journeys against PostgreSQL, check keyboard and mobile layouts, verify deep links and redact credentials and article text from telemetry.
