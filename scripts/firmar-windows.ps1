# SPDX-License-Identifier: GPL-3.0-only
# Firma el APK en este PC con la clave original. Si la clave viene en un ZIP, se extrae a una carpeta temporal que se borra al terminar.
param([string]$Clave)
$raiz = Split-Path $PSScriptRoot
$sinFirmar = Join-Path $raiz 'build-direct\Nexo-0.8.0-beta.1-unsigned.apk'
$firmado = Join-Path $raiz 'build-direct\AD5X-Control-Center-Community-v0.8.0-beta.1.apk'
$temporal = "$firmado.tmp"
$esperado = '351bfc141ccd3d4c29fe4cfe378166e42ee4c2a26245fad8fdebb06633823352'
$java = "$env:ProgramFiles\Android\Android Studio\jbr\bin\java.exe"
$firmador = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools\*\lib\apksigner.jar" -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName
if (-not $firmador -or -not (Test-Path $java)) { Write-Host 'No encuentro las herramientas de Android Studio.' -ForegroundColor Red; exit 1 }
if (-not (Test-Path $sinFirmar)) { Write-Host 'No encuentro el APK sin firmar.' -ForegroundColor Red; exit 1 }
if (Test-Path $firmado) { Write-Host "Ya existe un APK firmado: $firmado" -ForegroundColor Yellow; exit 1 }
if (-not $Clave) {
    Add-Type -AssemblyName System.Windows.Forms
    $ventana = New-Object System.Windows.Forms.OpenFileDialog
    $ventana.Title = 'Elige tu clave de firma original o el ZIP que la contiene'
    $ventana.Filter = 'Claves de firma o ZIP|*.zip;*.jks;*.keystore;*.p12;*.pfx|Todos los archivos|*.*'
    # Sin un dueño en primer plano, la ventana puede quedar oculta.
    $delante = New-Object System.Windows.Forms.Form -Property @{ TopMost = $true; ShowInTaskbar = $false; Opacity = 0; StartPosition = 'CenterScreen' }
    $delante.Show(); $delante.Activate()
    $respuesta = $ventana.ShowDialog($delante)
    $delante.Dispose()
    if ($respuesta -ne 'OK') { Write-Host 'Cancelado. No se ha firmado nada.'; exit 1 }
    $Clave = $ventana.FileName
}
$carpeta = $null
try {
    if ($Clave -like '*.zip') {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        try { $zip = [IO.Compression.ZipFile]::OpenRead($Clave) } catch { Write-Host 'No se puede abrir el ZIP.' -ForegroundColor Red; exit 1 }
        try {
            Write-Host 'El ZIP contiene:'
            $zip.Entries | Where-Object Name | ForEach-Object { Write-Host "  $($_.FullName)" }
            $claves = @($zip.Entries | Where-Object { $_.Name -match '\.(jks|keystore|p12|pfx)$' })
            if (-not $claves) { Write-Host 'No veo ninguna clave de firma en este ZIP.' -ForegroundColor Red; exit 1 }
            $elegida = $claves[0]
            if ($claves.Count -gt 1) {
                for ($i = 0; $i -lt $claves.Count; $i++) { Write-Host "  [$($i + 1)] $($claves[$i].FullName)" }
                $n = 0
                if (-not [int]::TryParse((Read-Host 'Hay varias claves. Escribe el número de la que quieres usar'), [ref]$n) -or $n -lt 1 -or $n -gt $claves.Count) { Write-Host 'Número no válido.' -ForegroundColor Red; exit 1 }
                $elegida = $claves[$n - 1]
            }
            $carpeta = Join-Path $env:TEMP "nexo-firma-$([guid]::NewGuid())"
            New-Item -ItemType Directory $carpeta | Out-Null
            $Clave = Join-Path $carpeta ('clave' + [IO.Path]::GetExtension($elegida.Name))
            try { [IO.Compression.ZipFileExtensions]::ExtractToFile($elegida, $Clave) } catch { Write-Host 'No se puede extraer la clave. Puede que el ZIP tenga contraseña.' -ForegroundColor Red; exit 1 }
            Write-Host "Uso la clave: $($elegida.FullName)"
        } finally { $zip.Dispose() }
    }
    Write-Host 'Escribe la contraseña de tu clave cuando la pida (no se verá al escribir).'
    & $java -jar $firmador sign --v4-signing-enabled false --ks $Clave --out $temporal $sinFirmar
    if ($LASTEXITCODE -ne 0) { Write-Host 'No se ha podido firmar. Revisa la clave y la contraseña.' -ForegroundColor Red; exit 1 }
    $datos = & $java -jar $firmador verify --print-certs $temporal
    if ($LASTEXITCODE -ne 0 -or -not ($datos -match "certificate SHA-256 digest: $esperado")) {
        Write-Host 'Esta NO es la clave de tus versiones publicadas. No se ha guardado el APK.' -ForegroundColor Red
        $datos | Select-String 'certificate DN' | ForEach-Object { Write-Host "La que has elegido es: $($_.Line)" }
        Write-Host 'La original es: CN=AD5X Control Center Community Release'; exit 1
    }
    Move-Item -LiteralPath $temporal -Destination $firmado
    Write-Host "Firmado correctamente: $firmado" -ForegroundColor Green
    Write-Host "SHA-256: $((Get-FileHash -LiteralPath $firmado).Hash.ToLower())"
} finally {
    if (Test-Path $temporal) { Remove-Item -LiteralPath $temporal -Confirm:$false }
    if ($carpeta) { Remove-Item -LiteralPath $carpeta -Recurse -Force -Confirm:$false }
}
