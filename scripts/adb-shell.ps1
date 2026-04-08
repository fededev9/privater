# Apre adb shell sul primo dispositivo/emulatore visibile.
# Uso: da PowerShell, dalla cartella privater: .\scripts\adb-shell.ps1
$adb = if (Test-Path "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe") {
    "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
} else {
    "adb"
}
Write-Host "Dispositivi collegati:" -ForegroundColor Cyan
& $adb devices -l
Write-Host ""
Write-Host "Shell Android (scrivi 'exit' per uscire). Comandi utili:" -ForegroundColor Cyan
Write-Host "  logcat -s NitterDroidApp:D AndroidRuntime:E *:S"
Write-Host "  run-as dev.privater.nitterdroid ls /data/data/dev.privater.nitterdroid/files"
Write-Host ""
& $adb shell
