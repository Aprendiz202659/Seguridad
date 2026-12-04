# Auditoría de seguridad – Seguridad Nacional (panel + app)

Revisión hecha como lo haría un atacante: leyendo reglas de Firestore, panel web, app Android, APK y los archivos del proyecto.
No pude probar contra el Firebase real ni compilar la app; el panel se probó en navegador con datos simulados y la política de seguridad activa.

## Hallazgos corregidos

| # | Gravedad | Dónde | Problema | Arreglo |
|---|----------|-------|----------|---------|
| 1 | **Alta** | Reglas `admins` | Cualquiera con el permiso «gestionar usuarios» podía darse (o dar a otro) el rol superadmin, o editar/borrar al administrador original. | Solo un superadmin crea o modifica superadmins. Un gestor no puede darle a nadie «gestionar usuarios», ni editarse a sí mismo, ni tocar superadmins. |
| 2 | **Alta** | App (`MODO_PRUEBAS = true`) | Con ese valor la app NO bloquea el formateo, ni la depuración USB, ni la instalación de apps, ni protege con la cuenta de Google. Quien robara un celular podía formatearlo y quitar la protección. | Ahora es `false` (protección completa). Ver «Importante» abajo. |
| 3 | **Alta** | Actualizador de la app | Aceptaba cualquier `*.web.app`, es decir, el sitio de cualquier persona; la huella SHA-256 era opcional y seguía redirecciones. | Solo `seguridad-c1729.web.app` y `.firebaseapp.com`, huella SHA-256 **obligatoria**, sin redirecciones, tope de 80 MB. (Android además exige que el APK esté firmado con tu misma llave.) |
| 4 | Media | Clave maestra | Se guardaba para siempre en el navegador (`localStorage`). Con ella se calculan los códigos y claves de TODOS los celulares. | Se guarda solo mientras la pestaña esté abierta; se borra al cerrar sesión o por inactividad. |
| 5 | Media | Pestaña Correo | Las contraseñas de los correos quedaban en claro en Firebase. | Se cifran (AES-GCM) con una llave derivada de la clave maestra. Solo se ven con la clave maestra puesta. |
| 6 | Media | Panel | Sin protección contra scripts inyectados ni cabeceras de seguridad; librerías cargadas de un CDN externo. | Política de seguridad (CSP) y cabeceras en `firebase.json`; Leaflet, qrcode y jsPDF ahora se sirven desde `public/vendor/` (sin CDN). Se quitaron los `onclick` en línea. |
| 7 | Media | Sesión | La sesión quedaba abierta indefinidamente. | Se cierra sola a los 30 minutos sin actividad. |
| 8 | Media | Reglas `actas` | Cualquier administrador (incluso uno que solo ve el mapa) podía leer las actas, que llevan cédulas. | Solo quien registra equipos o confirma actas. |
| 9 | Media | Reglas `config`, `alertas` | Cualquier cuenta con sesión leía toda la configuración. | Los celulares solo leen `config/app`; el resto, solo administradores. `alertas` (sin uso) queda solo para superadmin; todo lo no listado queda cerrado. |
| 10 | Baja | Reglas `usuarios` | Un gestor podía reapuntar el nombre de usuario de un superadmin. | Solo se puede crear; cambiar o borrar requiere superadmin (o que no apunte a uno). |
| 11 | Baja | Informes (CSV) | Un valor que empezara por `=`, `+`, `-` o `@` se ejecutaba como fórmula al abrir en Excel. | Se antepone un apóstrofo. |
| 12 | Baja | App | Receptores `BootReceiver` y `ActualizacionReceiver` accesibles desde otras apps. | `exported="false"`. |
| 13 | Baja | Bloqueo por código | Abrir dos apps bloqueadas en menos de 1,2 s dejaba pasar la segunda. | El antirrebote ahora es por aplicación. |
| 14 | Baja | Ventana del código | Podía recibir toques si otra app la tapaba. | `filterTouchesWhenObscured`. |
| 15 | Baja | Caché | Archivos viejos y nuevos mezclados podían dejar el panel en blanco. | `Cache-Control: no-cache` para html/js/css. (La política de referencia es `strict-origin-when-cross-origin`: con `no-referrer` OpenStreetMap bloquea los mosaicos del mapa.) |

El resto del panel ya escapaba bien los textos (no encontré XSS) y los datos sensibles de la app van en `EncryptedSharedPreferences`.

## Importante antes de usar

1. **Celulares de prueba:** con `MODO_PRUEBAS = false` el celular queda sin depuración USB ni formateo. Para un celular de pruebas que vayas a reconfigurar por cable, cambia esa línea a `true` en `PolicyManager.kt` y genera un APK aparte; **nunca** entregues ese APK.
2. **Actualizaciones:** como `adb install` queda bloqueado en producción, las versiones nuevas deben llegar por el actualizador. El menú del panel se retiró; el código está en `extras/` (ver `ACTUALIZACIONES.md`). Ahora publicar sin la huella SHA-256 ya no instala nada.
3. **Reglas y panel:** `firebase deploy --only firestore:rules,hosting`. Después Ctrl+F5.
4. **Tu llave de firma (`llaves`, dentro de la carpeta SEGURIDAD):** sácala de la carpeta del proyecto, guárdala en dos lugares seguros y no la incluyas en zips que compartas. Quien la tenga (y su contraseña) puede firmar un APK que tus celulares aceptan como actualización. Si crees que alguien más la tuvo, cámbiala **antes** de entregar celulares reales (después ya no se puede sin reinstalar).

## Lo que debes hacer tú en la consola de Google (no se puede desde el código)

- **Claves de API** (Google Cloud → APIs y servicios → Credenciales): restringe la clave web a `seguridad-c1729.web.app/*` y `seguridad-c1729.firebaseapp.com/*`, y la de Android a `com.seguridadnacional.seguridad` + la huella SHA-1 de tu llave.
- **Authentication:** deja activo solo «Correo/contraseña»; activa la protección contra enumeración de correos y una política de contraseñas de 12 o más caracteres; revisa la lista de usuarios y borra los que no reconozcas.
- **Cuenta de Google dueña del proyecto** (`vigilanciaseguridad489@gmail.com` y la tuya): verificación en dos pasos.
- **Presupuesto y alertas** en Firebase (límites del plan Spark).

## Riesgos que quedan (por diseño)

- Una sola clave maestra deriva los códigos y claves de todos los celulares: protégela como una contraseña de banco.
- El código de desbloqueo vale 1 a 2 horas: quien lo vea puede usarlo en ese tiempo.
- La pantalla de inicio de sesión consulta `usuarios/<nombre>` sin sesión (para entrar con nombre de usuario): alguien que adivine un nombre de usuario puede ver su correo. No expone contraseñas.
- Los QR de vinculación contienen la clave del equipo: trátalos como secretos y no los dejes en pantalla ni los envíes por chat.
- La protección depende del servicio de accesibilidad y de que el celular sea Device Owner; un celular con root o sin Device Owner puede saltársela.
- `app/src/main/java/.../AppsActivity.kt` (solo en tu copia) no se usa en ninguna parte; puedes borrarla.

---
## Ronda 2 — "Vías de evasión" (commit 8239be8)

| # | Hallazgo | Estado |
|---|----------|--------|
| 1 | Código de abrir apps = código que desactiva el equipo | **Corregido.** `release()` ahora pide un código de DESACTIVACIÓN con clave derivada aparte (`HMAC(claveEquipo,"release-v1")`), solo vale la hora actual, contador de fallos propio, siempre se pide (sin sesión ni gracia). El panel lo muestra con el botón «Desactivar» (solo superadmin) y queda en bitácora. |
| 2 | Factory reset por recovery / FRP | **Sin cambio de código. Requiere prueba en hardware.** FRP solo existe en Android 11+ (API 30); en 9–10 no hay protección posible por DPM. Además puede necesitar el ID ofuscado de la cuenta, no el correo. Ahora la app reporta `version.sdk` para inventariar la flota. |
| 3 | QR = credencial sin revocación | **Mitigado.** Regla `revocado`: si el superadmin pone `revocado:true` en el equipo, su credencial deja de escribir. `ubicaciones` y `uso` cerradas; `proteccion` solo acepta 4 valores; `appsBloqueadas` máx. 300. *Pendiente a propósito:* el equipo aún puede editar `appsBloqueadas` porque la edición desde el celular es una función pedida; quitarla exige que el celular envíe una "solicitud" y el panel la apruebe. |
| 4 | Panel mostraba "completa" sin accesibilidad | **Corregido.** Owner sin servicio de accesibilidad = "ninguna" (alerta roja). El reporte incluye `accesibilidad` y `owner`. `configurar_celular.ps1` ahora hace `pm grant WRITE_SECURE_SETTINGS`. |
| 5 | `verificarBloqueo()` saturado | **Corregido.** Mide "servicio activo + app instalada". La detección por consumo ahora suma Wi‑Fi + móvil. |
| 6 | Ventanas menores | Bloqueo de desinstalación se aplica al ser Owner aunque no esté enrolado. `MODO_PRUEBAS` solo actúa en APK depurable. Borrar equipos: solo superadmin. Bitácora `bitacora` (solo-agregar) con desbloqueo total, ajustes y consulta de códigos. *Sin resolver:* root puede editar SharedPreferences (inherente a un equipo rooteado). |

Pruebas nuevas en `tests/reglas.test.mjs` (describe "Informe de evasión"). El código Android no se compiló aquí: compílalo y prueba en un celular.
