$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
try {
	[xml]$pom = Get-Content -LiteralPath pom.xml -Raw
	$version = $pom.DocumentElement.SelectSingleNode("*[local-name()='version']").InnerText
	if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Version del POM no valida.' }
	Write-Host "COMPILANDO FIRMA GERESA - JAVA $version"
	& mvn clean package
	if ($LASTEXITCODE -ne 0) { throw 'Fallo Maven.' }
	$entrada = Join-Path $PSScriptRoot 'target/packaging'
	$salida = Join-Path $PSScriptRoot 'dist'
	$api = Join-Path $salida 'FirmadorAPI'
	New-Item -ItemType Directory -Path $entrada, $salida -Force | Out-Null
	Copy-Item -LiteralPath 'target/firmador-signer.jar', 'target/firmador-conversor.jar' -Destination $entrada
	if (Test-Path -LiteralPath $api) {
		Remove-Item -LiteralPath $api -Recurse -Force
	}
	& jpackage --type app-image --name FirmadorAPI --input $entrada --main-jar firmador-signer.jar --main-class pe.gob.geresacusco.firmador.Main --app-version $version --dest $salida
	if ($LASTEXITCODE -ne 0) { throw 'Fallo jpackage.' }
	$cfg = Join-Path $api 'app/FirmadorAPI.cfg'
	if (!(Test-Path (Join-Path $api 'FirmadorAPI.exe')) -or !(Test-Path $cfg)) { throw 'Empaquetado incompleto.' }
	if (!(Select-String -LiteralPath $cfg -SimpleMatch "java-options=-Djpackage.app-version=$version" -Quiet)) { throw 'Version del ejecutable incorrecta.' }
	Write-Host "BUILD COMPLETADO: $version"
	Write-Host "Carpeta generada: $api"
} catch {
	Write-Host "ERROR: $_" -ForegroundColor Red
	exit 1
}
