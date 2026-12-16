# Run on a disposable API 33+ emulator with both debug APKs already installed.
# The Android fixtures drive the IME and clipboard. Never target a physical phone.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-\d+$')][string]$Serial,
    [ValidateSet('es','en')][string[]]$Language = @('es','en'),
    [ValidateSet('connection-ui','mobile-messages-ui','share_ui','flash-composer-ui','flash-text-ui',
        'flash-file-send-ui','flash-conversation-ui','flash-bilingual-ui','localization','file-open')]
    [string[]]$Scenario = @('connection-ui','mobile-messages-ui','share_ui','flash-composer-ui','flash-text-ui',
        'flash-file-send-ui','flash-bilingual-ui','localization','file-open'),
    [ValidateSet('1.0','1.6','2.0')][string[]]$ChatScale = @('1.0','1.6','2.0'),
    [switch]$PullCaptures
)

$ErrorActionPreference = 'Stop'
$packageName = 'io.github.intelognatanael.qetara'
$runner = "$packageName.test/com.example.wifidrop.ReceivedFileOpenInstrumentation"
$root = Split-Path -Parent $PSScriptRoot
$run = Join-Path $root ("app/build/reports/ux/" + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
$locales = @{ es = 'es-ES'; en = 'en-US' }

function Invoke-QetaraAdb {
    & adb -s $Serial @args
    if ($LASTEXITCODE -ne 0) { throw "ADB failed for $Serial ($LASTEXITCODE)" }
}

function Get-QetaraLocales {
    $line = Invoke-QetaraAdb shell cmd locale get-app-locales $packageName
    if ($line -notmatch '\[([a-zA-Z0-9,-]*)\]\s*$') { throw "Unexpected locale response $line" }
    return $Matches[1]
}

function Set-QetaraLocales([string]$Tags) {
    if ($Tags) {
        Invoke-QetaraAdb shell cmd locale set-app-locales $packageName --locales $Tags
    } else {
        Invoke-QetaraAdb shell cmd locale set-app-locales $packageName
    }
    for ($attempt = 0; $attempt -lt 10; $attempt++) {
        Start-Sleep -Milliseconds 300
        if ((Get-QetaraLocales) -eq $Tags) { return }
    }
    throw "Locale not applied on $Serial"
}

if ((Invoke-QetaraAdb shell getprop ro.kernel.qemu) -ne '1') { throw 'Expected an emulator' }
if ([int](Invoke-QetaraAdb shell getprop ro.build.version.sdk) -lt 33) { throw 'Use API 33+ for per-app locales' }
if (-not ((Invoke-QetaraAdb shell pm list instrumentation $packageName) -match [regex]::Escape($runner))) {
    throw 'Install the app and test APKs from the same build first'
}
$original = Get-QetaraLocales
New-Item -ItemType Directory -Path $run | Out-Null
Write-Output "Reports $run"
$results = @()
try {
    foreach ($lang in $Language) {
        Set-QetaraLocales $locales[$lang]
        foreach ($name in $Scenario) {
            $scales = @('')
            if ($name -eq 'mobile-messages-ui') { $scales = $ChatScale }
            foreach ($scale in $scales) {
                $id = "$name-$lang"
                $options = @('-e','scenario',$name,'-e','expected-language',$lang)
                if ($scale) {
                    $id += "-$scale"
                    $options += @('-e','font-scale',$scale)
                }
                # Record the attempted scenario even if ADB disconnects before returning a log.
                $entry = [pscustomobject]@{ Scenario = $id; Passed = $false; Checks = 0 }
                $results += $entry
                $lines = @(Invoke-QetaraAdb shell am instrument -w -r @options $runner)
                $lines | Set-Content -LiteralPath (Join-Path $run "$id.log") -Encoding utf8
                $count = 0
                foreach ($line in $lines) {
                    if ($line -match '^INSTRUMENTATION_RESULT: checks_passed=(\d+)\s*$') { $count = [int]$Matches[1] }
                    if ($PullCaptures -and $line -match '^INSTRUMENTATION_RESULT: output_directory=(\S+)\s*$') {
                        $remote = $Matches[1]
                        $prefix = "/storage/emulated/0/Android/data/$packageName/files/qa/"
                        if ($remote -match ('^' + [regex]::Escape($prefix) + '[a-zA-Z0-9_-]+/?$')) {
                            Invoke-QetaraAdb pull $remote (Join-Path $run $id) | Out-Null
                        }
                    }
                }
                $entry.Checks = $count
                $entry.Passed = ($count -gt 0 -and ($lines -match '^INSTRUMENTATION_RESULT: result=PASS\s*$') -and
                    ($lines -match '^INSTRUMENTATION_CODE: -1\s*$') -and
                    -not ($lines -match '^INSTRUMENTATION_RESULT: failure=|^INSTRUMENTATION_FAILED'))
                Write-Output "$id passed=$($entry.Passed) checks=$count"
            }
        }
    }
} finally {
    # Restore the app before writing the summary, including when report storage is full.
    try {
        Set-QetaraLocales $original
    } finally {
        # Preserve the partial report if the emulator is no longer reachable.
        $csvOptions = @{}
        if ($PSVersionTable.PSVersion.Major -lt 6) { $csvOptions.NoTypeInformation = $true }
        $results | Export-Csv -LiteralPath (Join-Path $run 'summary.csv') -Encoding utf8 @csvOptions
    }
}
$failures = @($results | Where-Object { -not $_.Passed })
if ($failures.Count) { throw "Failed scenarios $($failures.Scenario -join ', ')" }
Write-Output "PASS $($results.Count) scenarios, $(($results | Measure-Object Checks -Sum).Sum) checks"
