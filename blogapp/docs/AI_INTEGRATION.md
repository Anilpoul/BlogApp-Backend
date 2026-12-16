# AI integration plan

Spring AI 1.1.8 is integrated through an OpenAI-compatible chat adapter. AI is disabled by default. Ordinary blogging requires no model or key. Do not enable a paid endpoint without separate approval.

## Writing assistant

For a local provider with a running OpenAI-compatible /v1/chat/completions API set APP_AI_ENABLED=true, APP_AI_BASEURL=http://localhost:11434 and APP_AI_MODEL to the installed model name. The base URL excludes /v1. Remote endpoints require HTTPS and a server-only APP_AI_APIKEY. Never set these in React. Restart the JVM after configuration changes or dependency updates. APP_AI_DAILYLIMIT defaults to 10 attempts per user per UTC day. Optional APP_AI_USDPERMILLIONTOKENS is a blended estimate, not a provider invoice.

GET /api/ai/status reports availability, provider hostname, model, remaining quota and the caller's last 20 operations. POST /api/ai/writing accepts a requestId UUID, consent, task, title, content and brief. A request ID is scoped to a principal. Reuse it only for the same operation and input. A conflicting or in-progress request returns 409. An exhausted quota returns 429. Provider retries are disabled and failed attempts count towards quota. No provider response modifies an article automatically.

Migration 007 stores operation metadata, a fingerprint and response text for short-lived replay. The hourly cleanup clears responses older than 24 hours. Usage and deduplication records remain until account deletion. Use a local test HTTP server for provider tests. The integration test overrides the URL and key. Do not enable request or response logging.

Check [Spring AI compatibility guidance](https://docs.spring.io/spring-ai/reference/getting-started.html) when upgrading Spring Boot. Keep text, image and embedding adapters separate. Default to disabled with deterministic test implementations. Require explicit live-test authorization. Reserve per-user quotas atomically and deduplicate billable operations before invoking providers. Track usage and cost without recording private prompts.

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
