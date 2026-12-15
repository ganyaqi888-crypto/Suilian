# PowerShell 7. A local one-time paste into the signed Suilian app.
param([Parameter(Mandatory)][string]$Serial,[string]$Adb='adb')
$ErrorActionPreference='Stop'
$pkg='app.suilian.mobile'
$path=(& $Adb -s $Serial shell pm path $pkg | Select-Object -First 1)
if(!$path -or !$path.StartsWith('package:')){throw 'Suilian is not installed'}
$remote=(& $Adb -s $Serial shell sha256sum $path.Substring(8).Trim())
if(!$remote -or ($remote -split '\s+')[0] -ne (Get-FileHash "$PSScriptRoot\Suilian.apk").Hash){throw 'APK mismatch'}
$focus=(& $Adb -s $Serial shell dumpsys window | Select-String 'mCurrentFocus=.*app\.suilian\.mobile/')
if(!$focus){throw 'Open the Suilian app first'}
$pub=(& $Adb -s $Serial logcat -d -s SLPublic:I | Select-String 'SLPublic\s*:\s*(\S+)' | Select-Object -Last 1)
if(!$pub){throw 'Tap receive in the Routes tab first'}
$rsa=[Security.Cryptography.RSA]::Create()
try{
 [int]$n=0
 $rsa.ImportSubjectPublicKeyInfo([Convert]::FromBase64String($pub.Matches[0].Groups[1].Value),[ref]$n)
 if($rsa.KeySize -ne 3072){throw 'Invalid one-time key'}
 $buf=[Text.Encoding]::UTF8.GetBytes((Get-Clipboard -Raw).Trim())
 if(!$buf -or $buf.Length -gt 342){throw 'Unsupported paste length'}
 $sealed=[Convert]::ToBase64String($rsa.Encrypt($buf,[Security.Cryptography.RSAEncryptionPadding]::OaepSHA1))
 & $Adb -s $Serial shell am start -n app.suilian.mobile/.Main --es paste $sealed | Out-Null
 if($LASTEXITCODE -ne 0){throw 'Send failed'}
 Write-Host 'Check the receiving phone and confirm the provider before saving.'
}finally{if($buf){[Array]::Clear($buf,0,$buf.Length)};$rsa.Dispose()}
