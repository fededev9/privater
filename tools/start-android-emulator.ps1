# Stesso script di multiaudio: vedi commenti in quel file.
# Uso dalla root di privater:  pwsh -File tools/start-android-emulator.ps1

param(
    [string] $AvdName = "Pixel_6a",
    [string] $SdkRoot = $(if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "" })
)

$ErrorActionPreference = "Stop"

if (-not $SdkRoot) {
    $SdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
}

$adb = Join-Path $SdkRoot "platform-tools\adb.exe"
$emulator = Join-Path $SdkRoot "emulator\emulator.exe"

if (-not (Test-Path $adb)) {
    Write-Error "adb non trovato: $adb — imposta ANDROID_SDK_ROOT o installa platform-tools."
}
if (-not (Test-Path $emulator)) {
    Write-Error "emulator non trovato: $emulator — installa Android Emulator da SDK Manager."
}

Write-Host "SDK: $SdkRoot"
Get-Process -Name "adb" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Milliseconds 400

& $adb start-server
if ($LASTEXITCODE -ne 0) {
    Write-Error "adb start-server fallito (exit $LASTEXITCODE)."
}

& $adb devices -l
Write-Host "Avvio AVD '$AvdName' (gpu=swiftshader_indirect)."
$emuArgs = @("-avd", $AvdName, "-gpu", "swiftshader_indirect")
& $emulator @emuArgs
