param([Parameter(Mandatory)] [string] $AdbDir)
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
New-Item -Type Directory -Force platform-tools | Out-Null
foreach($f in "adb.exe","AdbWinApi.dll","AdbWinUsbApi.dll","libwinpthread-1.dll","NOTICE.txt"){Copy-Item (Join-Path $AdbDir $f) platform-tools -Force}
& "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe" /Qp setup.iss
if($LASTEXITCODE){throw "installer build failed"}
