$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$dist = Join-Path $root "dist"
New-Item -ItemType Directory -Force -Path $dist | Out-Null

$targets = @(
    @{ Dir = "1.18.2-forge";    Label = "1.18.2 (Forge)";    Pattern = "directxp-1.18.2-*.jar" },
    @{ Dir = "1.19.2-forge";    Label = "1.19.2 (Forge)";    Pattern = "directxp-1.19.2-*.jar" },
    @{ Dir = "1.20.1-forge";    Label = "1.20.1 (Forge)";    Pattern = "directxp-1.20.1-*.jar" },
    @{ Dir = "1.21.1-neoforge"; Label = "1.21.1 (NeoForge)"; Pattern = "directxp-1.21.1-*.jar" },
    @{ Dir = "1.21.4-neoforge"; Label = "1.21.4 (NeoForge)"; Pattern = "directxp-1.21.4-*.jar" }
)

foreach ($t in $targets) {
    Write-Host "=== Building DirectXP $($t.Label) ==="
    Push-Location (Join-Path $root $t.Dir)
    try {
        .\gradlew.bat build
        Copy-Item -Force "build\libs\$($t.Pattern)" $dist
    } finally {
        Pop-Location
    }
}

Write-Host "=== Output JARs ==="
Get-ChildItem $dist -Filter "*.jar" | Select-Object Name, Length, LastWriteTime
