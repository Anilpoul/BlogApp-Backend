# InkMind AI integration

The Java 21 backend uses Spring Boot 3.5.15 and Spring AI 1.1.8 ChatClient. OpenAI is the default provider. IntelliJ must pass OPEN_API_KEY to the Spring Boot run configuration. The backend property is `spring.ai.openai.api-key=${OPEN_API_KEY}`. Do not put a value in source control, shared IntelliJ configurations, React variables, request logs or Postman. If a key has been exposed, revoke it before use.

Restart the backend after changing its environment. The key is resolved only for https://api.openai.com. Loopback tests use a local placeholder. With a missing or blank key, or APP_AI_ENABLED=false, ordinary blogging starts and generation is disabled. No model generation is required for startup. The scheduled cover worker can resume previously authorized queued jobs.

| Property | Default |
| --- | --- |
| app.ai.model | gpt-5.4-mini |
| app.ai.temperature | 0.4 |
| app.ai.max-completion-tokens | 4096 |
| app.ai.connect-timeout | 8s |
| app.ai.read-timeout | 120s |
| app.ai.image-model | gpt-image-2.6-flare |
| app.ai.embedding-model | text-embedding-3-small |
| app.ai.daily-limit | 10 attempts per account per UTC day |

Set an override such as `app.ai.user-limits[42]=3` in external configuration. Zero blocks new operations. Blank image or embedding model names disable that feature. The default text model uses reasoning effort none to permit temperature. When changing models check support for Chat Completions, temperature and max_completion_tokens. The model choices are documented by OpenAI for [text](https://developers.openai.com/api/docs/models/gpt-5.4-mini), [covers](https://developers.openai.com/api/docs/models/gpt-image-2.6-flare) and [embeddings](https://developers.openai.com/api/docs/models/text-embedding-3-small).

## Manual verification

Import [the Postman collection](InkMind.postman_collection.json). Use a private Postman environment with blogJwt set to the application login JWT. All paths below are relative to http://localhost:8080. Do not send a provider credential to these endpoints.

1. GET /api/ai/status reads local availability and usage. It cannot validate a live credential.
2. GET /api/ai/connectivity requires an administrator. It retrieves metadata for the configured text model and returns 204 on success. It does not verify image access or billing.
3. Only when ready to incur usage, set allowBillable to the string true and send the outline request. Change requestId to a fresh UUID for each new action and preserve it on retry. Disable allowBillable after testing.

Example POST /api/ai/writing with Content-Type application/json and Authorization Bearer {{blogJwt}}

```json
{"requestId":"86fcdc06-10c0-4920-aebd-98b69746734b","task":"OUTLINE","brief":"How to test a Spring Boot REST API","consent":true}
```

Illustrative response

```json
{"text":"## Test setup\\n## Successful requests\\n## Validation and permissions","remaining":9}
```

Application authentication failures return 401. A provider 401 or 403 becomes 502 without invalidating the application session. Provider throttling and daily limits return 429. Timeouts return 504. Disabled generation returns 503. Raw provider errors are never returned to the client.

## Writing assistant

Tasks are DRAFT, IMPROVE, GRAMMAR, REWRITE, TONE, CONTINUE, OUTLINE, INTRODUCTION, CONCLUSION, SUMMARY, TITLE, TITLES, TAGS, CATEGORY, TOPICS and SEO. Put a topic or requested tone in brief. TITLES returns five newline-separated options. CATEGORY uses current database category names. SEO is limited to 160 characters. Metadata suggestions are advisory. Text is previewed before acceptance. No endpoint saves a writing suggestion directly to the article.

For REWRITE, optional selectionStart and selectionEnd are zero-based UTF-16 offsets with an exclusive end. The provider receives the selected passage with title and brief. The returned text includes the unchanged surrounding content. In-place edits are rejected if the detected Markdown markers, inline code or fenced code change. Review technical terms before saving. The application enforces a 100-character title and a 10,000-character body. Optional APP_AI_USDPERMILLIONTOKENS is a blended estimate.

GET /api/ai/status reports availability, provider hostname, model, remaining quota and the caller's last 20 operations. POST /api/ai/writing accepts a requestId UUID, consent, task, title, content and brief. A request ID is scoped to a principal. Reuse it only for the same operation and input. A conflicting or in-progress request returns 409. An exhausted quota returns 429. Provider retries are disabled and failed attempts count towards quota. No provider response modifies an article automatically.

Migration 007 stores operation metadata, a fingerprint and response text for short-lived replay. The hourly cleanup clears responses older than 24 hours. Usage and deduplication records remain until account deletion. Use a local test HTTP server for provider tests. The integration test overrides the URL and key. Do not enable request or response logging.

Check [Spring AI compatibility guidance](https://docs.spring.io/spring-ai/reference/getting-started.html) when upgrading Spring Boot. Keep text, image and embedding adapters separate. Default to disabled with deterministic test implementations. Require explicit live-test authorization. Reserve per-user quotas atomically and deduplicate billable operations before invoking providers. Track usage and cost without recording private prompts.

## Cover workflow

POST /api/ai/covers/{postId} accepts requestId, consent, brief and an optional includeArticle flag. When true, the owner or administrator authorizes the saved article and title to be sent during generation. Migration 010 records that choice. An empty brief is allowed only with article context. GET the same path to check the latest job. GET /api/ai/covers/{postId}/{id}/preview returns a private PNG. POST /api/ai/covers/{postId}/{id}/attach applies an approved, unexpired preview only to the matching article version.

## Discovery

GET /api/discovery/articles/{id}/related ranks public articles by shared category, title and author within the reader's interests. GET /api/discovery/recommendations uses bookmarks and interests. POST /api/discovery/articles/{id}/index requires the owner or administrator, requestId and consent.

Open Discover from the signed-in feed or search results. Recommendations prioritize categories and authors from the reader's saved public articles. They exclude the reader's own articles and existing bookmarks. Both search modes, recommendations and chat honor the reader's selected topics, including for administrators. Only published public posts can appear. Without AI, recommendations and English full-text search remain available.

For hybrid search set APP_AI_ENABLED=true and APP_AI_EMBEDDINGMODEL to a model served at the configured provider's /v1/embeddings endpoint. Optional APP_AI_USDPERMILLIONEMBEDDINGTOKENS sets a separate blended estimate. Use a different model identifier when changing embedding spaces. The endpoint must accept a batch of strings and return indexed float arrays of consistent length up to 4096 dimensions.

Authors and administrators can choose Index for semantic search on a public article. The action sends the title and text in 1600-code-point segments, with consent, for one quota reservation. Reindex after article changes. Outdated vectors cannot match. Migration 009 stores normalized arrays with article versions. The search query uses pgvector cosine distance if the extension is already enabled in the database and otherwise computes dot products with PostgreSQL arrays. Both paths scan eligible vectors. Large installations need a separate performance review.

POST /api/discovery/search accepts query and optional semantic, requestId and consent. Include the same requestId on POST /api/discovery/ask to reuse a semantic query vector. Ask requires separate consent and a fresh answerId per question. A retry keeps its original IDs. The API retrieves up to four current excerpts and sends the original question plus up to four follow-up questions. The response numbers correspond to server-selected source links. Missing or out-of-range citations are rejected. A valid source number does not guarantee factual accuracy. Withdrawal or a version change during generation rejects the response. No background indexing or automatic model calls occur.

Planned delivery flow for Phases 6–9

```mermaid
flowchart LR
  A[Authorized request] --> T[Job and outbox transaction]
  T --> K[Kafka]
  K --> W[Idempotent worker]
  W --> P[Validated preview]
  W --> D[Bounded retry and dead letter]
  P --> U[Explicit author acceptance]
```

Recheck permissions before retrieval and acceptance. Treat generated output as untrusted. Publishing, modifying posts and attaching images require separate authorized actions.
