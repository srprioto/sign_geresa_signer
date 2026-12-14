> java -jar target/firmador-signer.jar


> instalar:
> mvn clean package


> hacer build:
> powershell -ExecutionPolicy Bypass -File compilar.ps1

ubicar en carpeta:
Release\signer\api\FirmadorAPI.exe



> hacer build (old):
> jpackage --type app-image --name FirmadorAPI --input target --main-jar firmador-signer.jar --main-class pe.gob.geresacusco.firmador.Main --dest dist






ruta de nextcloud:
Release\nxc\Nextcloud.msi


PUBLICAR:
powershell -ExecutionPolicy Bypass -File publicar.ps1
powershell -ExecutionPolicy Bypass -File publicar.ps1 -Simular



****************************************************


instalador inno:

[Setup]
AppName=Firma_Geresa
AppVersion=1.0.8
AppPublisher=GERESA Cusco
DefaultDirName={autopf}\Firma_Geresa
DefaultGroupName=Firma_Geresa
OutputDir=C:\Users\RenatoLuna\Desktop\Instalador_Firma_Geresa
OutputBaseFilename=Instalador_Firma_Geresa
Compression=lzma2
SolidCompression=yes
PrivilegesRequired=admin
ArchitecturesInstallIn64BitMode=x64

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Files]
; 1. Copiamos tu app (excluyendo nxc)
Source: "C:\Users\RenatoLuna\Desktop\Release\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs; Excludes: "nxc\*"

; 2. El instalador de Nextcloud se extrae a temp para ejecutarlo manualmente.
; Se elimina automáticamente al terminar la instalación.
Source: "C:\Users\RenatoLuna\Desktop\Release\nxc\Nextcloud.msi"; DestDir: "{tmp}"; Flags: dontcopy deleteafterinstall

[Icons]
; Accesos directos
Name: "{group}\Firma_Geresa"; Filename: "{app}\firmador_geresa.exe"
Name: "{group}\Desinstalar Firma_Geresa"; Filename: "{uninstallexe}"
Name: "{autodesktop}\Firma_Geresa"; Filename: "{app}\firmador_geresa.exe"; Tasks: desktopicon

[Tasks]
; Opción para crear el acceso directo en el escritorio
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Run]
; Al finalizar la instalación, ofrecemos iniciar tu aplicación
Filename: "{app}\firmador_geresa.exe"; Description: "Iniciar Firma_Geresa"; Flags: nowait postinstall skipifsilent

[Code]
function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ResultCode: Integer;
begin
  // 1. Extraemos el MSI de Nextcloud a la carpeta temporal
  ExtractTemporaryFile('Nextcloud.msi');
  
  // 2. Instalamos Nextcloud en modo /passive (con barra de progreso visible)
  // Esperamos (ewWaitUntilTerminated) a que el MSI termine de copiar sus archivos.
  if not Exec('msiexec.exe', '/passive /i "' + ExpandConstant('{tmp}\Nextcloud.msi') + '" /norestart', '', SW_SHOWNORMAL, ewWaitUntilTerminated, ResultCode) then
  begin
    // Si falla el lanzamiento del MSI, puedes manejarlo aquí. Por ahora continúa.
  end;
  
  // 3. Pausa de seguridad para que el sistema libere los archivos
  Sleep(2000);
  
  // 4. Lanzamos Nextcloud.exe SIN ESPERAR (ewNoWait)
  // Esto abre la ventana de configuración de Nextcloud, pero Inno Setup 
  // continúa inmediatamente con la instalación de Firma_Geresa.
  if FileExists(ExpandConstant('{commonpf}\Nextcloud\nextcloud.exe')) then
  begin
    Exec(ExpandConstant('{commonpf}\Nextcloud\nextcloud.exe'), '', '', SW_SHOWNORMAL, ewNoWait, ResultCode);
  end
  else if FileExists(ExpandConstant('{commonpf64}\Nextcloud\nextcloud.exe')) then
  begin
    Exec(ExpandConstant('{commonpf64}\Nextcloud\nextcloud.exe'), '', '', SW_SHOWNORMAL, ewNoWait, ResultCode);
  end;
  
  // Retornar string vacío indica que todo está bien y la instalación puede continuar
  Result := '';
end;