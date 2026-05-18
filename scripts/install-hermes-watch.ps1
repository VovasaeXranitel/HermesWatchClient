param(
    [string]$DeviceSerial = "",
    [string]$HermesUrl = "https://hermes.thegreathermes.us",
    [string]$TokenFile = "$env:LOCALAPPDATA\HermesStack\mobile-public-web\token.txt",
    [string]$Model = "gpt-5.4",
    [switch]$AllowNonWatch
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$Apk = Join-Path $Root "app\build\outputs\apk\debug\app-debug.apk"
$adb = (Get-Command adb -ErrorAction Stop).Source

if (-not (Test-Path -LiteralPath $Apk)) {
    & (Join-Path $Root "gradlew.bat") ":app:assembleDebug"
}
if (-not (Test-Path -LiteralPath $Apk)) {
    throw "Wear APK was not found: $Apk"
}
if (-not (Test-Path -LiteralPath $TokenFile)) {
    throw "Token file was not found: $TokenFile"
}

$token = (Get-Content -LiteralPath $TokenFile -Raw).Trim()
if (-not $token) {
    throw "Token file is empty: $TokenFile"
}

$devices = & $adb devices | Select-Object -Skip 1 | Where-Object { $_.Trim() -ne "" } | ForEach-Object {
    $parts = $_ -split "\s+"
    [pscustomobject]@{ Serial = $parts[0]; State = $parts[1] }
} | Where-Object { $_.State -eq "device" }

if (-not $DeviceSerial) {
    $watchDevices = @()
    foreach ($device in $devices) {
        $characteristics = (& $adb -s $device.Serial shell getprop ro.build.characteristics).Trim()
        if ($characteristics -match "watch") {
            $watchDevices += $device.Serial
        }
    }
    if ($watchDevices.Count -eq 1) {
        $DeviceSerial = $watchDevices[0]
    } elseif ($watchDevices.Count -gt 1) {
        throw "More than one Wear OS device found. Pass -DeviceSerial. Devices: $($watchDevices -join ', ')"
    } else {
        throw "No Wear OS device is visible in adb. Pair/connect the watch first, then rerun this script."
    }
}

$deviceCharacteristics = (& $adb -s $DeviceSerial shell getprop ro.build.characteristics).Trim()
if ($deviceCharacteristics -notmatch "watch" -and -not $AllowNonWatch) {
    throw "Device $DeviceSerial is not reported as Wear OS/watch: '$deviceCharacteristics'. Use -AllowNonWatch only for emulator/debug experiments."
}

& $adb -s $DeviceSerial install -r $Apk
if ($LASTEXITCODE -ne 0) {
    throw "adb install failed for $DeviceSerial"
}

& $adb -s $DeviceSerial shell am start `
    -n local.hermes.wear/.MainActivity `
    --es base_url $HermesUrl `
    --es token $token `
    --es model $Model | Out-Null

[pscustomobject]@{
    Device = $DeviceSerial
    Apk = $Apk
    HermesUrl = $HermesUrl
    Model = $Model
    Token = "loaded from $TokenFile"
    Status = "installed_and_configured"
}
