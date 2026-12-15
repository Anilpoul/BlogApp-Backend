# AI integration plan

No provider, AI endpoint, background worker or paid call is active. Ordinary blogging requires no model or key.

For Phase 4 recheck the [Spring AI compatibility guidance](https://docs.spring.io/spring-ai/reference/getting-started.html) against the selected Boot line. Keep text, image and embedding adapters separate. Default to disabled with deterministic test implementations. Require explicit live-test authorization. Reserve per-user quotas atomically and deduplicate billable operations before invoking providers. Track usage and cost without recording private prompts.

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
