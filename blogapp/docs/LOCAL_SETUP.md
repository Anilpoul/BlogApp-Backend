# Local setup

Use Java 21, PostgreSQL 17 and the Maven wrapper from blogapp. Start with a new dedicated database or a restored staging copy. Read DATABASE_DESIGN.md first. The database user needs schema migration privileges. No database credentials are supplied.

PowerShell example

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/blogapp_dev'
$env:DB_USER = 'blogapp_dev'
$env:DB_PASSWORD = Read-Host 'Database password'
$key = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($key)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($key)
.\mvnw.cmd spring-boot:run
```

Use a stable secret from a secret manager outside development. Rotate previously committed database credentials and signing keys. The example generates a new key each time. Default JWT_TTL is PT1H. Optional IMAGE_DIR defaults to blogapp/images/ and must be writable. Supply default.png there for posts without covers. IMAGE_BASE_URL must end in a slash. CORS_ORIGINS accepts comma-separated origins. The prod profile requires both variables and disables OpenAPI endpoints.

New registrations never grant administrator privileges. For a fresh installation have the database administrator verify the account identity and grant ROLE_ADMIN in user_roles for the verified user_id. Review legacy roles before exposure. No default administrator or password is seeded.
