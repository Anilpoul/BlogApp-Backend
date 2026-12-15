# Testing

On Windows with Maven, Java 21 and PostgreSQL 17 installed, run the following from the Maven directory.

```powershell
.\scripts\test-postgres.ps1
```

The script copies src and pom.xml to a unique temporary directory, initializes a separate loopback-only cluster with a random password, runs Maven and stops that cluster in a finally block. Use -PgBin for a different installation path. The temporary directory retains the log, reports and stopped test cluster for inspection. It never points to the application database.

For other environments run ./mvnw test. Without TEST_DB_URL the database tests are skipped. Set TEST_DB_URL, TEST_DB_USER and TEST_DB_PASSWORD to a disposable empty database only. Tests create schemas, migrate tables and write fixture data. Use a fresh database per run.

SecurityUnitTest covers token expiry and unique IDs. BlogApplicationTests uses MockMvc with real JWT authentication, JPA and the empty-schema baseline. LegacyMigrationTest migrates a populated schema twice and checks sequence continuity and data. PostgreSQL Testcontainers and CI remain scheduled for Phase 10.
