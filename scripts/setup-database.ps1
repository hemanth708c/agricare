# Initializes the AgriCare MySQL database using database/agricare.sql
param(
    [string]$MySqlExe = "C:\Program Files\MySQL\MySQL Server 26.10\bin\mysql.exe",
    [string]$MySqlUser = "root"
)

$ErrorActionPreference = "Stop"
$SqlFile = Resolve-Path (Join-Path $PSScriptRoot "..\database\agricare.sql")

if (-not (Test-Path $MySqlExe)) {
    $Found = Get-Command mysql -ErrorAction SilentlyContinue
    if ($Found) {
        $MySqlExe = $Found.Source
    } else {
        Write-Error "mysql.exe not found. Pass -MySqlExe path or add MySQL bin to PATH."
    }
}

Write-Host "Running $SqlFile against MySQL as '$MySqlUser'..."
Get-Content -Raw -Path $SqlFile | & $MySqlExe -u $MySqlUser -p
if ($LASTEXITCODE -eq 0) {
    Write-Host "AgriCare MySQL schema and seed data installed successfully."
}
