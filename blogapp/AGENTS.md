# Working in BlogApp

For each completed change, test, commit and push backend work to Anilpoul/BlogApp-Backend and frontend work to Anilpoul/BlogApp-Frontend. For changes spanning both, make separate commits and verify both remote branch tips. Check the Git root and remote before staging. The local sibling ../blog-app may inherit the backend Git root. In that case, use a separate frontend checkout and apply only the intended changes under its blog-app/ directory. Never stage the frontend in the backend repository.

Use Java 21 and the Maven wrapper from this directory. Read docs/PROGRESS.md and inspect git status first. The Git root is the parent. Keep generated target files and unrelated local changes out of commits.

Use service transactions, validated request contracts, MapStruct response mappings and authenticated principal IDs. Preserve legacy JSON field names and routes. Never expose credentials, log article bodies or call paid models in tests.

Append Liquibase changesets after released migrations. Exercise clean and populated PostgreSQL schemas using scripts/test-postgres.ps1. Test authentication, owner, non-owner and administrator paths. Review git diff --check and update progress before handing off.
