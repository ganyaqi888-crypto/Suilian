$ErrorActionPreference="Stop"
Push-Location "$PSScriptRoot/.."
try{
Push-Location tests; javac -encoding UTF-8 -cp ../zxing.jar -d . ../CodeReader.java CodeTest.java; if($LASTEXITCODE){throw "qr compile"}; java -cp ".;../zxing.jar" app.suilian.mobile.CodeTest; if($LASTEXITCODE){throw "QR"}; Pop-Location;
Push-Location tests; javac -encoding UTF-8 -d . Context.java JSONObject.java Fixture.java ../Config.java ../Vault.java ../Sources.java ImportTest.java; if($LASTEXITCODE){throw "javac"}; java app.suilian.mobile.ImportTest; if($LASTEXITCODE){throw "import"}; Pop-Location; node tests/smoke.cjs; if($LASTEXITCODE){throw "smoke"}
node tests/runtime.cjs
if($LASTEXITCODE){throw "runtime"}
}finally{Pop-Location}