# PostgreSQL migration

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    USERS ||--o{ POST : writes
    CATEGORIES ||--o{ POST : groups
    POST ||--o{ COMMENTS : receives
    USERS ||--o{ COMMENTS : writes
```

The source of truth is src/main/resources/db/changelog/baseline.sql. Run against a dedicated PostgreSQL schema with the intended search path. Hibernate validates after Liquibase.

| Change | Behavior |
|---|---|
| 001 | Require zero or all five legacy tables. Verify legacy column names and Hibernate users_seq increment 50. |
| 002 | Create missing objects for a fresh database, including the user sequence, primary keys, unique email and foreign keys. Existing tables and sequence state are retained. |
| 003 | Add session and optimistic versions with zero defaults, nullable audit timestamps and lookup indexes. |

Existing timestamps remain unknown unless already present. New writes set UTC instants through JPA callbacks. Existing post.creation_date is preserved. Index creation can block writes. Test on a restored copy and schedule a maintenance window.

Before rollout, back up database and media, compare row counts, review constraints, sequence position, schema names and existing administrator assignments. Review accounts previously granted admin through email. Rehearse startup twice, verify counts and sign-in, then deploy. Never mark a failed changeset complete manually. Resolve unexpected types, absent sequences or partial schemas with a reviewed migration. The baseline does not repair arbitrary schema drift or change existing roles. Restore a verified backup in a separate environment for recovery.
