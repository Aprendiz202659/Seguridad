/* Configuración y constantes */
import { S } from "./estado.js";

export const firebaseConfig = {
  apiKey: "AIzaSyAwOVrhLC1BB4XKOMhqmMJ6wHd8Mc5LJVo",
  authDomain: "seguridad-c1729.firebaseapp.com",
  projectId: "seguridad-c1729",
  appId: "1:370008205193:web:b0d6248889c9ea0744e358"
};

export const MINUTOS_SIN_REPORTAR = 10;

export const DOMINIO_EQUIPOS = "equipos.seguridad.app";

export const PASO_SEGUNDOS = 3600;

      // debe coincidir con UnlockCode.kt
export const POR_PAGINA = 8;

// Lista inicial de apps bloqueadas (igual a la de la app). Se cambia después desde «Aplicaciones».
export const APPS_POR_DEFECTO = ["com.google.android.youtube", "com.facebook.katana", "com.facebook.orca", "com.instagram.android",
  "com.zhiliaoapp.musically", "com.android.vending", "com.google.android.apps.photos", "com.netflix.mediaclient"];

export const TITULOS = {
  inicio: ["Panel de Control", "Resumen general de equipos y registros"], consumo: ["Consumo de Datos", "Consumo › Equipos"], control: ["Control del Equipo", "Control › Permisos"], usuarios: ["Usuarios", "Usuarios › Permisos"], actas: ["Actas de Entrega", "Actas › Entrega de equipos"], equipos: ["Gestión de Equipos", "Equipos › Lista"],
  mapa: ["Mapa de Dispositivos", "Mapa › Vista"], apps: ["Aplicaciones y Reglas", "Aplicaciones › Gestión"],
  informes: ["Informes", "Informes › Filtros"], correo: ["Correo", "Correo › Puestos nuevos"], alertas: ["Alertas", "Alertas › Pendientes"], registrar: ["Registrar Equipo", "Equipos › Registrar"]
};
