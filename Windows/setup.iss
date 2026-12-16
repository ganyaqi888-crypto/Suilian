[Setup]
AppId=SuilianDesk
AppName=随连助手
AppVersion=1.3.0
DefaultDirName={localappdata}\Programs\SuilianDesk
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
DisableProgramGroupPage=yes
OutputDir=output
OutputBaseFilename=SuilianDesk-1.3.0-x64-Setup
SetupIconFile=icon.ico
UninstallDisplayIcon={app}\SuilianDesk.exe
Compression=lzma2/fast
SolidCompression=yes
CloseApplications=yes
[Tasks]
Name: "startup"; Description: "登录 Windows 时自动在后台启动随连助手"
Name: "desktopicon"; Description: "创建桌面快捷方式"
[Files]
Source: "dist\SuilianDesk\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion
Source: "platform-tools\*"; DestDir: "{app}\platform-tools"; Flags: ignoreversion
Source: "guide.txt"; DestDir: "{app}"; Flags: ignoreversion
[Icons]
Name: "{autoprograms}\随连助手"; Filename: "{app}\SuilianDesk.exe"
Name: "{autodesktop}\随连助手"; Filename: "{app}\SuilianDesk.exe"; Tasks: desktopicon
[Registry]
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: string; ValueName: "SuilianDesk"; ValueData: """{app}\SuilianDesk.exe"" --quiet"; Flags: uninsdeletevalue; Tasks: startup
[Run]
Filename: "{app}\SuilianDesk.exe"; Description: "启动随连助手"; Flags: postinstall nowait skipifsilent
