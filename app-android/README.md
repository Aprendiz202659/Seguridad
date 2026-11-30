# Seguridad – app Android (com.seguridadnacional.seguridad)

## 1. Crear el proyecto en Android Studio
New Project -> Empty Views Activity (o "No Activity"), Kotlin,
Name: Seguridad, Package name: com.seguridadnacional.seguridad, Minimum SDK: API 28.
Copia estos archivos sobre app/src/main/ (reemplaza AndroidManifest.xml y crea la carpeta res/xml).
Borra MainActivity y layouts que genere Android Studio si chocan con los nuestros.

## 2. Firebase
Consola Firebase -> Configuración del proyecto -> Agregar app -> Android.
Paquete: com.seguridadnacional.seguridad  -> descarga google-services.json
y colócalo en  app/google-services.json

## 3. Gradle (Kotlin DSL)
build.gradle.kts (raíz del proyecto), en plugins:
    id("com.google.gms.google-services") version "4.4.2" apply false

app/build.gradle.kts:
    plugins { ...; id("com.google.gms.google-services") }
    dependencies {
        implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
        implementation("com.google.firebase:firebase-auth")
        implementation("com.google.firebase:firebase-firestore")
        implementation("com.google.android.gms:play-services-location:21.3.0")
        implementation("androidx.security:security-crypto:1.1.0-alpha06")
    }

## 4. Probar sin Device Owner (primera prueba)
Instala la app en un celular, registra un equipo en el panel (IMEI real o de prueba),
pega el JSON del cuadro "Equipo registrado" en la app y pulsa Enrolar.
Concede el permiso de ubicación. En 1-2 minutos el equipo pasa a "En línea" en el panel.

## 5. Probar como Device Owner (celular recién formateado, sin cuentas)
    adb shell dpm set-device-owner com.seguridadnacional.seguridad/.AdminReceiver
Redmi: activar también "Depuración USB (ajustes de seguridad)".
OJO: una vez Device Owner no se puede desinstalar sin el código. Usa un equipo de prueba.
