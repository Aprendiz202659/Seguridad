# Panel de administración – Seguridad Nacional Ltda.

Panel web (Firebase Hosting) para registrar equipos, ver mapa y consumo, controlar bloqueos,
administrar usuarios y generar actas de entrega.

## Estructura
```
guardia-backend/
├── firestore.rules        Reglas de seguridad de la base de datos (roles y permisos)
├── firebase.json          Configuración de Hosting
└── public/
    ├── index.html         Estructura de la página (login, menú, vistas, diálogos)
    ├── css/
    │   └── estilos.css    Todos los estilos (tema azul oscuro)
    └── js/
        ├── main.js            Punto de entrada: carga todos los módulos
        ├── config.js          Constantes (proyecto Firebase, tiempos, apps por defecto, títulos)
        ├── firebase.js        Conexión con Firebase (único lugar que importa el SDK)
        ├── estado.js          Estado compartido (objeto S): equipos, usuario actual, actas...
        ├── util.js            Utilidades: $, esc, fechas
        ├── sesion.js          Inicio/cierre de sesión (usuario o correo) y listeners en vivo
        ├── estadoEquipos.js   Estado de cada equipo (en línea, sin reportar, batería)
        ├── navegacion.js      Cambio de vistas y render general
        ├── mapas.js           Mapas Leaflet (inicio y vista Mapa)
        ├── inicio.js          Vista Inicio
        ├── equipos.js         Lista de equipos y acciones
        ├── aplicaciones.js    Aplicaciones y reglas de bloqueo por equipo
        ├── alertas.js         Alertas dentro de la página y avisos
        ├── consumo.js         Consumo de datos
        ├── permisos.js        Permisos del usuario que entró al panel
        ├── control.js         Control del equipo: desbloqueo total, Ajustes, permisos del celular
        ├── usuarios.js        Crear / editar / eliminar usuarios del panel
        ├── actas.js           Registrar equipo, lista de actas, selección, eliminar, confirmar y vincular
        ├── actaPdf.js         Acta en PDF (mismo formato del original) y correo .eml para Outlook con los PDF adjuntos
        ├── grupos.js          Agrupar por marca / proyecto / agencia y calcular la renovación del plan
        ├── informes.js        Pestaña Informes: filtros y descarga en Excel (CSV)
        ├── datosEquipo.js     Editar proyecto, marca, agencia, plan y renovación de un equipo
        ├── cripto.js          Clave maestra, claves por equipo y código de desbloqueo (igual a UnlockCode.kt)
        ├── qr.js              Generación de códigos QR
        └── claveMaestra.js    Guardado de la clave maestra en el navegador
```

## Publicar
```
firebase deploy --only firestore:rules,hosting
```
Después abre el panel con Ctrl+F5 para limpiar la caché.

## Notas
- Los módulos usan `import`/`export`; hay que servir el sitio por HTTP (Hosting o `firebase serve`), no abrir el archivo con doble clic.
- Para cambiar colores: `css/estilos.css`. Para cambiar textos del acta: `js/actaPdf.js`.

- `extras/` guarda el menú de publicación de versiones de la app y el QR de configuración sin cable (retirados del panel; se pueden reactivar).
