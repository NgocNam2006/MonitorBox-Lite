; MonitorBox Lite Windows Installer (Inno Setup 6)
#ifndef MyAppVersion
  #define MyAppVersion "2.5.3"
#endif
#ifndef MyOutputName
  #define MyOutputName "MonitorBox-Lite-Setup-v2.5.3"
#endif

[Setup]
AppId={{8E2D4C91-5F3B-4A72-B6E9-2A1C7F4D8B30}
AppName=MonitorBox Lite
AppVersion={#MyAppVersion}
AppVerName=MonitorBox Lite {#MyAppVersion}
AppPublisher=NgocNam2006
AppPublisherURL=https://ngocnam2006.github.io/MonitorBox-Lite/
AppSupportURL=https://github.com/NgocNam2006/MonitorBox-Lite/issues
AppUpdatesURL=https://github.com/NgocNam2006/MonitorBox-Lite/releases
DefaultDirName={localappdata}\Programs\MonitorBox Lite
DefaultGroupName=MonitorBox Lite
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=..\dist
OutputBaseFilename={#MyOutputName}
SetupIconFile=..\cmd\agent\icon.ico
UninstallDisplayIcon={app}\monitorbox-agent-windows-amd64.exe
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
CloseApplications=force
RestartApplications=no
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Tao bieu tuong MonitorBox Lite ngoai man hinh Desktop"; GroupDescription: "Tuy chon cai dat:"
Name: "autostart"; Description: "Tu dong khoi dong MonitorBox Lite cung Windows"; GroupDescription: "Tuy chon cai dat:"; Flags: unchecked

[Files]
Source: "..\dist\monitorbox-agent-windows-amd64.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\dist\config.example.json"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\dist\HUONG-DAN-SU-DUNG.txt"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\MonitorBox Lite"; Filename: "{app}\monitorbox-agent-windows-amd64.exe"; WorkingDir: "{app}"
Name: "{group}\Huong dan su dung"; Filename: "{app}\HUONG-DAN-SU-DUNG.txt"
Name: "{group}\Go cai dat MonitorBox Lite"; Filename: "{uninstallexe}"
Name: "{autodesktop}\MonitorBox Lite"; Filename: "{app}\monitorbox-agent-windows-amd64.exe"; WorkingDir: "{app}"; Tasks: desktopicon

[Registry]
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: string; ValueName: "MonitorBoxLite"; ValueData: """{app}\monitorbox-agent-windows-amd64.exe"""; Flags: uninsdeletevalue; Tasks: autostart

[Run]
Filename: "{app}\monitorbox-agent-windows-amd64.exe"; Description: "Khoi chay MonitorBox Lite ngay bay gio"; Flags: nowait postinstall skipifsilent
