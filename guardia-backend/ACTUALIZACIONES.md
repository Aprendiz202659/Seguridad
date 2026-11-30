# Cómo actualizar la app en los celulares

## Una sola vez: llave de firma (keystore)
Android solo instala una actualización si está firmada con la MISMA llave que la app instalada.
1. Android Studio → Build → Generate Signed Bundle / APK → APK → Create new… (guarda `seguridad.jks`).
2. Guarda el archivo y las contraseñas en al menos DOS lugares seguros. Si se pierde, los celulares ya entregados
   no podrán actualizarse (y la app no se desinstala sin código).
3. Instala en los celulares SIEMPRE un APK firmado con esa llave (no el de depuración).

## Cada versión nueva
1. En `app/build.gradle.kts` sube `versionCode` (2, 3, 4…) y cambia `versionName` (ej. "1.1").
2. Genera el APK firmado (release).
3. Cópialo a `guardia-backend/public/apk/seguridad-<versionCode>.apk` (ej. `seguridad-2.apk`).
4. `firebase deploy --only firestore:rules,hosting`
5. (El menú del panel se retiró; el código está en `extras/`. Para reactivarlo, copia `extras/actualizacion.js` a `public/js/` y el bloque de `extras/menu_actualizacion_app.html.txt` a la vista Equipos.) En el panel → Equipos → "Actualización de la aplicación del celular": escribe el mismo versionCode y el nombre, pulsa **Publicar versión**.
   El panel comprueba que el APK exista y guarda su huella SHA-256.
6. Los celulares con Device Owner la descargan e instalan solos (revisan cada ~3 h, o al abrir el vigilante). En el panel la columna
   "Versión app" muestra cuáles ya se actualizaron.

## Notas
- Los equipos sin Device Owner (modo respaldo) no se actualizan en silencio: requieren instalar el APK a mano.
- El celular solo acepta APK de https://*.web.app / *.firebaseapp.com y verifica la huella SHA-256.
- Cada APK nuevo queda en Hosting; borra los muy viejos para ahorrar espacio (Spark: 10 GB).
