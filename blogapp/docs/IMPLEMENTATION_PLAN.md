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
