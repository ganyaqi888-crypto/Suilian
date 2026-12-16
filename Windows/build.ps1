$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
py -3 -c "import desk;desk.image().save('icon.ico')"
if($LASTEXITCODE){throw "icon build"}
py -3 -m PyInstaller --noconfirm --windowed --icon icon.ico --name SuilianDesk --collect-all zeroconf --exclude-module numpy --hidden-import pystray._win32 --hidden-import PIL.ImageTk --log-level WARN desk.py
if($LASTEXITCODE){throw "build failed"}
