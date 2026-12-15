# Working in BlogApp

Use Java 21 and the Maven wrapper from this directory. Read docs/PROGRESS.md and inspect git status first. The Git root is the parent. Keep generated target files and unrelated local changes out of commits.

Use service transactions, validated request contracts, MapStruct response mappings and authenticated principal IDs. Preserve legacy JSON field names and routes. Never expose credentials, log article bodies or call paid models in tests.

Append Liquibase changesets after released migrations. Exercise clean and populated PostgreSQL schemas using scripts/test-postgres.ps1. Test authentication, owner, non-owner and administrator paths. Review git diff --check and update progress before handing off.
