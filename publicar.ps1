
param(
	[switch]$Simular
)

$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

function Ejecutar-Git {
	param(
		[string[]]$Argumentos
	)

	& git @Argumentos

	if ($LASTEXITCODE -ne 0) {
		throw "Error ejecutando git $($Argumentos -join ' ')"
	}
}

try {
	Clear-Host

	Write-Host "========================================" -ForegroundColor Cyan
	Write-Host " PUBLICADOR API FIRMA GERESA" -ForegroundColor Cyan
	Write-Host "========================================" -ForegroundColor Cyan
	Write-Host ""

	if (!(Test-Path "pom.xml")) {
		throw "No se encontro pom.xml"
	}

	if (!(Test-Path ".github/workflows/release.yml")) {
		throw "No se encontro release.yml"
	}

	Ejecutar-Git -Argumentos @("fetch", "origin", "--tags")

	$rama = (Ejecutar-Git -Argumentos @(
		"branch", "--show-current"
	)).Trim()

	if ([string]::IsNullOrWhiteSpace($rama)) {
		throw "No se encontro una rama activa"
	}

	$etiquetas = @(Ejecutar-Git -Argumentos @(
		"tag", "--list", "v*"
	))

	$versiones = @(
		$etiquetas |
			Where-Object { $_ -match '^v\d+\.\d+\.\d+$' } |
			ForEach-Object {
				[version]($_.Substring(1))
			} |
			Sort-Object -Descending
	)

	if ($versiones.Count -eq 0) {
		$versionActual = "Sin publicaciones"
		$versionNueva = "1.0.0"
	}
	else {
		$ultima = $versiones[0]

		$versionActual = $ultima.ToString()

		$versionNueva = "$($ultima.Major).$($ultima.Minor).$($ultima.Build + 1)"
	}

	$etiqueta = "v$versionNueva"

	Write-Host ""
	Write-Host "Version actual : $versionActual"
	Write-Host "Version nueva  : $versionNueva" -ForegroundColor Green
	Write-Host "Etiqueta       : $etiqueta"
	Write-Host "Rama           : $rama"
	Write-Host ""

	Ejecutar-Git -Argumentos @("status", "--short")

	Write-Host ""

	if ($Simular) {
		Write-Host "Simulacion completada." -ForegroundColor Yellow
		Write-Host "No se realizaron cambios ni publicaciones."
		exit 0
	}

	$comentario = Read-Host "Descripcion de los cambios"

	if ([string]::IsNullOrWhiteSpace($comentario)) {
		$comentario = "Actualizacion API Firma GERESA"
	}

	$confirmar = Read-Host "Publicar $etiqueta? (s/n)"

	if ($confirmar -notmatch '^[sS]$') {
		Write-Host "Publicacion cancelada." -ForegroundColor Yellow
		exit 0
	}

	Ejecutar-Git -Argumentos @("add", ".")

	& git diff --cached --quiet

	$resultadoDiff = $LASTEXITCODE

	if ($resultadoDiff -eq 1) {
		Ejecutar-Git -Argumentos @(
			"commit", "-m", "$comentario ($etiqueta)"
		)
	}
	elseif ($resultadoDiff -ne 0) {
		throw "No se pudieron comprobar los cambios"
	}

	Ejecutar-Git -Argumentos @(
		"push", "origin", $rama
	)

	Ejecutar-Git -Argumentos @(
		"tag", "-a", $etiqueta, "-m", $comentario
	)

	Ejecutar-Git -Argumentos @(
		"push", "origin", $etiqueta
	)

	Write-Host ""
	Write-Host "========================================" -ForegroundColor Green
	Write-Host " ETIQUETA PUBLICADA CORRECTAMENTE" -ForegroundColor Green
	Write-Host "========================================" -ForegroundColor Green
	Write-Host ""
	Write-Host "Version: $versionNueva"
	Write-Host ""
	Write-Host "GitHub Actions compilara la API."
	Write-Host ""
	Write-Host "Ver progreso:"
	Write-Host "https://github.com/srprioto/sign_geresa_signer/actions"
	Write-Host ""
	Write-Host "Releases:"
	Write-Host "https://github.com/srprioto/sign_geresa_signer/releases"
}
catch {
	Write-Host ""
	Write-Host "ERROR: $_" -ForegroundColor Red
	Write-Host ""
	Write-Host "Revisa el estado de Git antes de volver a publicar."
	exit 1
}
