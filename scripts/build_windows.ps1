# 时账 TIME LEDGER — Windows x64 MSI 构建（在 Windows 10/11 + JDK17 上运行）
# 用法：在工程根目录执行  .\scripts\build_windows.ps1
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$gradle = if ($env:GRADLE) { $env:GRADLE } else { ".\gradlew.bat" }
# jpackage 在中文 Windows 上读取 UTF-8 参数文件需要 UTF-8 默认编码
if (-not $env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8" }

& $gradle ":desktopApp:createReleaseDistributable" ":desktopApp:packageReleaseMsi" --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle 构建失败" }

New-Item -ItemType Directory -Force -Path "dist\windows" | Out-Null
$msi = Get-ChildItem "desktopApp\build\compose\binaries\main-release\msi\*.msi" | Select-Object -First 1
if ($msi) {
  Copy-Item $msi.FullName "dist\windows\时账_TIME_LEDGER_v1.2.0_x64.msi" -Force
  Write-Host "MSI -> dist\windows\时账_TIME_LEDGER_v1.2.0_x64.msi"
} else {
  Write-Host "未找到 MSI，请检查 jpackage 输出"
}
Get-ChildItem "dist\windows" | ForEach-Object {
  (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower() + "  " + $_.Name
}
