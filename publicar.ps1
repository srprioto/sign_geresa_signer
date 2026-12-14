param([switch]$Simular)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

function Leer-Git {
	param([string[]]$Argumentos)
	$resultado = & git @Argumentos
	if ($LASTEXITCODE -ne 0) { throw "Fallo git $($Argumentos -join ' ')" }
	return $resultado
}

function Ejecutar-Git {
	param([string[]]$Argumentos)
	Write-Host "> git $($Argumentos -join ' ')"
	& git @Argumentos
	if ($LASTEXITCODE -ne 0) { throw "Fallo git $($Argumentos[0])." }
}

function Pedir {
	param([string]$Texto, [string[]]$Opciones)
	while ($true) {
		$valor = (Read-Host $Texto).Trim()
		if ($Opciones) {
			if ($Opciones -contains $valor) { return $valor.ToLowerInvariant() }
		} elseif ($valor.Length -gt 0) { return $valor }
		Write-Host 'Entrada no valida. Intente nuevamente.'
	}
}

try {
	if (!(Test-Path pom.xml) -or !(Test-Path .github/workflows/release.yml)) { throw 'No se encontro pom.xml o release.yml.' }
	Write-Host "`nPUBLICADOR FIRMA GERESA - JAVA`n"
	if ($Simular) { Write-Host "MODO SIMULACION`n" }
	$rama = [string](Leer-Git @('branch', '--show-current'))
	if (!$rama.Trim()) { throw 'No hay rama activa.' }
	$remoto = [string](Leer-Git @('remote', 'get-url', 'origin'))
	$locales = @(Leer-Git @('tag', '--list', 'v*'))
	$remotas = @(Leer-Git @('ls-remote', '--tags', '--refs', 'origin', 'refs/tags/v*'))
	$tags = @($locales) + @($remotas | ForEach-Object { ($_ -split '\s+')[-1] -replace '^refs/tags/', '' })
	$versiones = @($tags | Where-Object { $_ -match '^v\d+\.\d+\.\d+$' } | ForEach-Object { [version]$_.Substring(1) } | Sort-Object -Descending)
	$actual = if ($versiones.Count -gt 0) { $versiones[0] } else { [version]'0.0.0' }
	Write-Host "Version actual: $actual`n"
	Write-Host "TIPO DE ACTUALIZACION`n"
	Write-Host '[1] MAJOR - Cambios incompatibles'
	Write-Host '[2] MINOR - Nuevas funcionalidades'
	Write-Host '[3] PATCH - Correccion de errores'
	$opcion = Pedir 'Seleccione una opcion (1/2/3)' @('1', '2', '3')
	$nueva = switch ($opcion) {
		'1' { "$($actual.Major + 1).0.0" }
		'2' { "$($actual.Major).$($actual.Minor + 1).0" }
		'3' { "$($actual.Major).$($actual.Minor).$($actual.Build + 1)" }
	}
	$tag = "v$nueva"
	if ($tags -contains $tag) { throw "La etiqueta $tag ya existe." }
	$comentario = Pedir 'Descripcion de los cambios'
	$mensaje = "$comentario ($tag)"
	Write-Host "`nRESUMEN`n"
	Write-Host "Version actual : $actual`nVersion nueva  : $nueva`nEtiqueta       : $tag`nRama           : $rama`nComentario     : $comentario"
	Write-Host "`nARCHIVOS PENDIENTES`n"
	Leer-Git @('status', '--short') | Out-Host
	if ((Pedir "Publicar ${tag}? (s/n)" @('s', 'n')) -eq 'n') { Write-Host 'Publicacion cancelada.'; exit 0 }
	if ($Simular) { Write-Host 'Simulacion completada. No se modifico ni publico nada.'; exit 0 }
	Write-Host "`nPUBLICANDO`n"
	$rutaPom = Join-Path $PSScriptRoot 'pom.xml'
	$contenidoPom = [IO.File]::ReadAllText($rutaPom)
	[xml]$xmlPom = $contenidoPom
	$versionPom = $xmlPom.DocumentElement.SelectSingleNode("*[local-name()='version']")
	if (!$versionPom -or $versionPom.InnerText -notmatch '^\d+\.\d+\.\d+$') { throw 'Version del POM no valida.' }
	$patron = [regex]'(<artifactId>firmador-signer</artifactId>\s*<version>)\d+\.\d+\.\d+(</version>)'
	if ($patron.Matches($contenidoPom).Count -ne 1) { throw 'No se pudo identificar la version del proyecto.' }
	$contenidoNuevo = $patron.Replace($contenidoPom, { param($m) $m.Groups[1].Value + $nueva + $m.Groups[2].Value }, 1)
	[IO.File]::WriteAllText($rutaPom, $contenidoNuevo, [Text.UTF8Encoding]::new($false))
	Write-Host "Version del POM actualizada: $nueva"
	Ejecutar-Git @('add', '.')
	& git diff --cached --quiet
	if ($LASTEXITCODE -eq 1) { Ejecutar-Git @('commit', '-m', $mensaje) }
	elseif ($LASTEXITCODE -ne 0) { throw 'Fallo git diff.' }
	Ejecutar-Git @('push', 'origin', $rama)
	Ejecutar-Git @('tag', '-a', $tag, '-m', $comentario)
	Ejecutar-Git @('push', 'origin', $tag)
	Write-Host "`nPUBLICACION ENVIADA`nEtiqueta: $tag"
	if ($remoto -match 'github\.com[:/](.+?)(?:\.git)?$') {
		$repo = $Matches[1]
		Write-Host "Actions: https://github.com/$repo/actions`nReleases: https://github.com/$repo/releases"
	}
	Write-Host 'GitHub Actions debe finalizar correctamente para generar la release.'
} catch {
	Write-Host "`nERROR: $_`nRevise git status y las etiquetas antes de reintentar." -ForegroundColor Red
	exit 1
}
