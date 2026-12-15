param([switch]$Tests)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$base='https://github.com/MetaCubeX/mihomo/releases/download/v1.19.35'
New-Item -ItemType Directory -Force .cache,lib/arm64-v8a | Out-Null
function Get-VerifiedAsset($file,$sha){
    $out=Join-Path $PSScriptRoot ".cache/$file"
    if(!(Test-Path $out)){Invoke-WebRequest "$base/$file" -OutFile "$out.part"; Move-Item "$out.part" $out}
    if((Get-FileHash $out).Hash -ne $sha){throw "SHA256 mismatch: $file"}
    return $out
}
$gz=Get-VerifiedAsset 'mihomo-linux-arm64-v1.19.35.gz' 'C905E5B269BE631C0B0335EA23E26693D168F01FFC6BEDCD818F6E7FA86FCF94'
$stream=[IO.Compression.GZipStream]::new([IO.File]::OpenRead($gz),[IO.Compression.CompressionMode]::Decompress)
try {
    $dest=[IO.File]::Create((Join-Path $PSScriptRoot 'lib/arm64-v8a/libmihomo.so'))
    try {$stream.CopyTo($dest)} finally {$dest.Dispose()}
} finally {$stream.Dispose()}
if($Tests){
    $zip=Get-VerifiedAsset 'mihomo-windows-amd64-compatible-v1.19.35.zip' 'EF7DD4DFD66A3C0F89325B6A69A946CA0962F5419C2E35DF70D64647CDE5DC6A'
    Expand-Archive $zip -DestinationPath testbin -Force
    if((Get-FileHash testbin/mihomo-windows-amd64-compatible.exe).Hash -ne 'C9FD94DDD922BBF0151D046F3B3DB4F4BE02DA9F8BFC32CF288ACDE0CD507F27'){throw 'Wrong test executable'}
}
