# Configura un celular nuevo para Seguridad Nacional: instala la app, la vuelve Device Owner
# y concede por adb TODOS los permisos (sin tocar el celular).
#
# Uso (PowerShell, con el celular conectado por USB, recien formateado y SIN cuentas de Google):
#   .\configurar_celular.ps1
#   .\configurar_celular.ps1 -Apk "C:\SEGURIDAD\app-android\app\release\app-release.apk"

param(
  [string]$Apk = "C:\SEGURIDAD\app-android\app\release\app-release.apk",
  [string]$Sdk = "C:\PROGRAMAS\Android\Sdk"
)

$adb = Join-Path $Sdk "platform-tools\adb.exe"
$pkg = "com.seguridadnacional.seguridad"

function Paso($txt) { Write-Host "`n== $txt" -ForegroundColor Cyan }
function Adb { & $adb @args 2>&1 }

if (-not (Test-Path $adb)) { Write-Host "No se encontro adb en $adb. Cambia -Sdk." -ForegroundColor Red; exit 1 }
if (-not (Test-Path $Apk)) { Write-Host "No se encontro el APK en $Apk. Cambia -Apk." -ForegroundColor Red; exit 1 }

Paso "1. Buscando el celular"
$lista = (Adb devices) -join "`n"
if ($lista -notmatch "`tdevice") {
  Write-Host "No hay celular autorizado. Conectalo, activa Depuracion USB y acepta el aviso en pantalla." -ForegroundColor Red
  Write-Host $lista; exit 1
}
$serie = (Adb shell getprop ro.product.model) -join ""
Write-Host "Celular: $serie"

Paso "2. Instalando la app"
Adb install -r $Apk

Paso "3. Convirtiendo la app en Device Owner"
$r = (Adb shell dpm set-device-owner "$pkg/.AdminReceiver") -join " "
Write-Host $r
if ($r -notmatch "Success") {
  Write-Host "`nNo se pudo. Causas comunes: el celular tiene cuentas de Google o un segundo usuario/'apps duales'." -ForegroundColor Yellow
  Write-Host "Restablece el celular de fabrica y NO le agregues cuentas antes de este paso." -ForegroundColor Yellow
  $seguir = Read-Host "Continuar de todos modos con los permisos? (s/n)"
  if ($seguir -ne "s") { exit 1 }
}

Paso "4. Quitando el bloqueo de 'ajustes restringidos'"
Adb shell appops set $pkg ACCESS_RESTRICTED_SETTINGS allow | Out-Null

Paso "5. Concediendo permisos"
foreach ($p in "ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","ACCESS_BACKGROUND_LOCATION","POST_NOTIFICATIONS") {
  Adb shell pm grant $pkg "android.permission.$p" | Out-Null
}
Adb shell appops set $pkg GET_USAGE_STATS allow | Out-Null
Adb shell appops set $pkg RUN_IN_BACKGROUND allow | Out-Null
Adb shell appops set $pkg RUN_ANY_IN_BACKGROUND allow | Out-Null
Adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow | Out-Null

Paso "6. Activando el servicio de accesibilidad (es el que realmente bloquea las apps)"
# Permite a la app volver a activarlo sola si alguien lo apaga
Adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS | Out-Null
$servicio = "$pkg/$pkg.BloqueoService"
$actual = ((Adb shell settings get secure enabled_accessibility_services) -join "").Trim()
if ($actual -eq "null" -or $actual -eq "") { $nuevo = $servicio }
elseif ($actual -notmatch [regex]::Escape($servicio)) { $nuevo = "$actual`:$servicio" }
else { $nuevo = $actual }
Adb shell settings put secure enabled_accessibility_services $nuevo | Out-Null
Adb shell settings put secure accessibility_enabled 1 | Out-Null

Paso "7. Evitando que el celular cierre la app en segundo plano"
Adb shell dumpsys deviceidle whitelist "+$pkg" | Out-Null
Adb shell cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow | Out-Null

Paso "8. Abriendo la app"
Adb shell am start -n "$pkg/.MainActivity" | Out-Null

Write-Host "`nListo. En el celular: escanea el QR del equipo desde el panel." -ForegroundColor Green
Write-Host "En Honor, ademas, revisa Ajustes > Bateria > Inicio de aplicaciones > Seguridad > gestionar manualmente (3 opciones activadas)."
