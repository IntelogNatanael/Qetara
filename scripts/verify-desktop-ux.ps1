# Production Compose components, synthetic state and an in-memory clipboard.
# No native input, phone, LAN discovery or credentials are needed.
[CmdletBinding()]
param(
    [ValidateSet('es','en')][string[]]$Language = @('es','en'),
    [switch]$IncludeLayouts,
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$wrapper = if ($env:OS -eq 'Windows_NT') { 'gradlew.bat' } else { 'gradlew' }
$gradle = Join-Path $root $wrapper
$run = Join-Path $root ('pc/build/reports/ux/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
$logs = @()
$layoutCount = 0

function Invoke-QetaraPreview([string]$Locale, [string]$Scenario, [string]$Name, [string]$Scale = '1', [bool]$Short = $false) {
    $where = Join-Path $run $Name
    $log = Join-Path $run "$Name.log"
    $options = @(
        '--console=plain', '-PqetaraDesktopOnly=true', "-PpreviewOutput=$where",
        "-PpreviewLocale=$Locale", "-PpreviewScenario=$Scenario", "-PpreviewFontScale=$Scale",
        "-PpreviewSmallWindows=$($Short.ToString().ToLowerInvariant())", ':pc:designPreview'
    )
    if ($Offline) { $options = @('--offline') + $options }
    Write-Host "Qetara $Name"
    & $gradle @options > $log 2>&1
    $exit = $LASTEXITCODE
    $lines = @(Get-Content -LiteralPath $log)
    if ($exit -ne 0 -or ($lines -match '^FAIL |Exception in thread')) {
        Get-Content -LiteralPath $log -Tail 12 | Out-Host
        throw "Desktop preview failed. See $log"
    }
    return $lines
}

function Test-QetaraLayouts([string]$Name, [string]$Locale, [string]$Scale, [bool]$Short) {
    $where = Join-Path $run $Name
    $data = Get-Content -Raw -LiteralPath "$where/design-preview-manifest.json" | ConvertFrom-Json
    $sizes = if ($Short) { '640x440','784x580' } else { '1160x800','800x620' }
    $groups = @($data.artifacts | Group-Object scenario)
    if ($data.locale -notlike "$Locale*" -or $data.network -ne 'none' -or
        [double]$data.font_scale -ne [double]$Scale -or $groups.Count -ne 31 -or
        @(Get-ChildItem -LiteralPath $where -File -Filter '*.png').Count -ne 62) {
        throw "Unexpected layout coverage in $where"
    }
    foreach ($group in $groups) {
        $actual = @($group.Group | ForEach-Object { "$($_.width)x$($_.height)" })
        if ($actual.Count -ne 2 -or (Compare-Object $sizes $actual)) { throw "Missing size for $($group.Name)" }
    }
    foreach ($entry in $data.artifacts) {
        if ($entry.png -notmatch '^desktop-[a-z0-9.-]+\.png$' -or
            (Get-FileHash -LiteralPath (Join-Path $where $entry.png) -Algorithm SHA256).Hash -ne $entry.png_sha256) {
            throw "Preview mismatch in $where"
        }
    }
    return $data.artifacts.Count
}

if (!$Language.Count) { throw 'Choose at least one language.' }
Push-Location $root
try {
    $csvOptions = @{}
    if ($PSVersionTable.PSVersion.Major -lt 6) { $csvOptions.NoTypeInformation = $true }
    $null = New-Item -ItemType Directory -Path $run
    Write-Host "Reports: $run"
    foreach ($locale in ($Language | ForEach-Object { $_.ToLowerInvariant() } | Select-Object -Unique)) {
        foreach ($scenario in 'interactions','small-interactions') {
            $name = "$locale-$scenario"
            $lines = Invoke-QetaraPreview $locale $scenario $name
            $passed = @($lines | Where-Object { $_ -match '^PASS ' })
            $expected = if ($scenario -eq 'interactions') { 38 } else { 4 }
            if ($passed.Count -ne $expected) { throw "$name reported $($passed.Count) checks, expected $expected. See $run" }
            for ($i = 0; $i -lt $passed.Count; $i++) {
                $logs += [pscustomobject]@{Language=$locale; Suite=$scenario; Step=$i+1; Check=$passed[$i].Substring(5)}
            }
            $logs | Export-Csv @csvOptions -Encoding UTF8 -LiteralPath "$run/passed.csv"
        }
        if ($IncludeLayouts) {
            foreach ($scale in '1','1.6','2') {
                foreach ($short in $true,$false) {
                    $name = "$locale-$scale-" + $(if ($short) { 'short' } else { 'regular' })
                    $null = Invoke-QetaraPreview $locale 'all,files-dialog' $name $scale $short
                    $layoutCount += Test-QetaraLayouts $name $locale $scale $short
                }
            }
        }
    }
    Write-Host "Passed $($logs.Count) interactions. Verified $layoutCount layout files."
} finally {
    Pop-Location
}
