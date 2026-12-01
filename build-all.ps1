$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$dist = Join-Path $root "dist"
New-Item -ItemType Directory -Force -Path $dist | Out-Null

Write-Host "=== Building DirectXP 1.20.1 (Forge) ==="
Push-Location (Join-Path $root "1.20.1-forge")
.\gradlew.bat build
Copy-Item -Force "build\libs\directxp-1.20.1-*.jar" $dist
Pop-Location

Write-Host "=== Building DirectXP 1.21.1 (NeoForge) ==="
Push-Location (Join-Path $root "1.21.1-neoforge")
.\gradlew.bat build
Copy-Item -Force "build\libs\directxp-1.21.1-*.jar" $dist
Pop-Location

Write-Host "=== Output JARs ==="
Get-ChildItem $dist -Filter "*.jar" | Select-Object Name, Length, LastWriteTime
