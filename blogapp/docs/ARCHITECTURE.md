# Architecture

One Java process owns a PostgreSQL schema and local media directory. Existing controllers and service interfaces preserve the original paths. New auth and common packages allow incremental migration. Split each remaining domain when its behavior changes.

```mermaid
flowchart LR
  HTTP --> JWT[JWT filter] --> MVC[REST controllers]
  MVC --> Auth[Authentication service]
  MVC --> S[Transactional blog services]
  S --> M[MapStruct response mapper]
  S --> R[JPA repositories] --> PG[(PostgreSQL)]
  Auth --> R
  S --> F[Media storage] --> FS[(Local files)]
```

Spring Security reloads the current account and roles. JWT subject, ID and session version must agree. Logout advances the account version, so multiple JVMs see the same revocation. A database lookup per authenticated request is the trade-off. The admin dashboard remains a read-only aggregate.

Post pages fetch author and category directly. Hibernate batches collection reads in groups of 32 to preserve pagination. Open Session in View is disabled. Optimistic versions protect concurrent writes to posts and accounts within transactions. They do not yet detect stale client forms across requests.

```mermaid
sequenceDiagram
    participant Author
    participant Service
    participant Files
    participant DB
    Author->>Service: Replace cover
    Service->>DB: Read post and check ownership
    Service->>Files: Decode and write new UUID file
    Service->>DB: Update image and commit
    alt Commit succeeds
        Service->>Files: Remove previous managed file
    else Transaction rolls back
        Service->>Files: Remove new file
    end
```

Filesystem callbacks are best effort. A process crash can leave orphans. Multi-instance deployment requires shared storage and reconciliation.

## Version checks

- [Spring Boot requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html) and [managed dependencies](https://docs.spring.io/spring-boot/3.5/appendix/dependency-versions/coordinates.html) govern Java, Maven, Liquibase and JDBC.
- [Springdoc compatibility](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot) informs the 2.8.9 MVC starter.
- [MapStruct reference](https://mapstruct.org/documentation/stable/reference/html/) describes Lombok binding and processor configuration.
