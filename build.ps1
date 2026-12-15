$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$b="$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0"
$j="$env:LOCALAPPDATA\Android\Sdk\platforms\android-36\android.jar"
if(!(Test-Path $j)){throw 'Android SDK platform 36 missing'}
& "$PSScriptRoot/prepare.ps1"
$build=Join-Path $PSScriptRoot ('.cache/build-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory $build | Out-Null
Copy-Item *.java,runner.c,LICENSE,AndroidManifest.xml,res -Recurse -Destination $build
New-Item -ItemType Directory "$build/lib/arm64-v8a" | Out-Null
Copy-Item lib/arm64-v8a/libmihomo.so "$build/lib/arm64-v8a"
$keys=Join-Path $PSScriptRoot '.local'
New-Item -ItemType Directory $keys -Force | Out-Null
Push-Location $build
try {
function CheckBuild {if ($LASTEXITCODE -ne 0) {throw "build failed"}}
New-Item -ItemType Directory -Force classes,dex | Out-Null
& "$env:LOCALAPPDATA\Android\Sdk\ndk\29.0.14206865\toolchains\llvm\prebuilt\windows-x86_64\bin\aarch64-linux-android31-clang.cmd" -fPIC -shared "-Wl,-z,max-page-size=16384" runner.c -o lib/arm64-v8a/librunner.so
CheckBuild
& "$b\aapt2.exe" compile --dir res -o res.zip
CheckBuild
& "$b\aapt2.exe" link --manifest AndroidManifest.xml -I $j --java . -o base.apk res.zip
CheckBuild
$qr=Join-Path $PSScriptRoot 'zxing.jar'
if(!(Test-Path $qr)){Invoke-WebRequest 'https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar' -OutFile $qr}
if((Get-FileHash $qr).Hash -ne '8D8064C1636FDAEF7189DD9055C7D59950A8940A12F2293956446EC3C109FD82'){throw 'ZXing checksum mismatch'}
if($PSScriptRoot -ne $pwd.Path){Copy-Item "$PSScriptRoot/LICENSE-ZXing.txt" .}
javac -encoding UTF-8 --release 8 -classpath "$j;$qr" -d classes app/suilian/mobile/R.java @(Get-ChildItem *.java -Name)
CheckBuild
jar cf app.jar -C classes .
CheckBuild
& "$b\d8.bat" --min-api 31 --lib $j --output dex app.jar $qr
CheckBuild
& "$b\aapt2.exe" compile --dir res -o res.zip
CheckBuild
& "$b\aapt2.exe" link --manifest AndroidManifest.xml -I $j -o base.apk res.zip
CheckBuild
jar uf base.apk -C dex classes.dex lib LICENSE LICENSE-ZXing.txt
CheckBuild
& "$b\zipalign.exe" -f 4 base.apk aligned.apk
CheckBuild
if(!(Test-Path "$keys/signer.p12")){
$env:SLKEY=[guid]::NewGuid().ToString('N')
keytool -genkeypair -keystore "$keys/signer.p12" -alias sl -keyalg RSA -keysize 3072 -validity 9000 -dname "CN=Suilian" -storepass:env SLKEY
CheckBuild
ConvertTo-SecureString $env:SLKEY -AsPlainText -Force | ConvertFrom-SecureString | Set-Content "$keys/signer.dpapi"
}else{$env:SLKEY=[System.Net.NetworkCredential]::new('',(Get-Content "$keys/signer.dpapi" | ConvertTo-SecureString)).Password}
& "$b\apksigner.bat" sign --ks "$keys/signer.p12" --ks-pass env:SLKEY --out Suilian.apk aligned.apk
CheckBuild
& "$b\apksigner.bat" verify --verbose Suilian.apk
CheckBuild


Copy-Item Suilian.apk "$PSScriptRoot/Suilian.apk" -Force
}finally{$env:SLKEY=$null;Pop-Location}
