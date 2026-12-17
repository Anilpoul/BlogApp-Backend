param([string]$PgBin = 'C:\Program Files\PostgreSQL\17\bin')
$ErrorActionPreference = 'Stop'
$work = New-Item -ItemType Directory -Path (Join-Path $env:TEMP ([guid]::NewGuid().ToString()))
Write-Output "Test directory $work"
Copy-Item -Path "$PSScriptRoot/../src","$PSScriptRoot/../pom.xml","$PSScriptRoot/../mvnw.cmd","$PSScriptRoot/../.mvn" -Destination $work.FullName -Recurse
Push-Location $work.FullName
try {
    $port = Get-Random -Minimum 49500 -Maximum 64000
    $env:TEST_DB_PASSWORD = [guid]::NewGuid().ToString()
    $env:TEST_DB_USER = 'blog_test'
    $env:TEST_DB_URL = "jdbc:postgresql://127.0.0.1:$port/postgres"
    Set-Content -Path pgpass -Value $env:TEST_DB_PASSWORD -Encoding Ascii
    & "$PgBin/initdb.exe" -D data -U blog_test -A scram-sha-256 --pwfile=pgpass -E UTF8 --locale=C
    if ($LASTEXITCODE) { throw 'Test cluster initialization failed' }
    & "$PgBin/pg_ctl.exe" -D data -l pg.log -o "-p $port -h 127.0.0.1" -w start
    if ($LASTEXITCODE) { throw 'Test cluster startup failed' }
    try {
        .\mvnw.cmd -B -ntp "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" test > build.log
        $result = $LASTEXITCODE
        Select-String -Path build.log -Pattern 'Tests run:|BUILD |Caused by:|^\[ERROR\]' | Select-Object -First 16
        if ($result) { throw 'Tests failed. See build.log' }
    } finally {
        & "$PgBin/pg_ctl.exe" -D data -m fast -w stop
    }
} finally {
    Pop-Location
}
