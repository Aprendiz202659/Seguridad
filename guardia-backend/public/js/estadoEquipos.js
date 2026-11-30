/* Estado de cada equipo */
import { MINUTOS_SIN_REPORTAR } from "./config.js";
import { alertasDe } from "./alertas.js";

/* ---------- Estado de cada equipo ---------- */
export function estadoDe(e) {
  const t = e.ultimoReporte?.toMillis?.();
  if (!t) return { k: "pend", txt: "Pendiente" };
  return (Date.now() - t) / 60000 > MINUTOS_SIN_REPORTAR ? { k: "mal", txt: "Sin reportar" } : { k: "ok", txt: "En línea" };
}

export function hace(ms) {
  if (!ms) return "—";
  const m = Math.round((Date.now() - ms) / 60000);
  return m < 1 ? "hace segundos" : m < 60 ? `hace ${m} min` : m < 1440 ? `hace ${Math.round(m / 60)} h` : `hace ${Math.round(m / 1440)} d`;
}

export const horaTxt = (ms) => new Date(ms).toLocaleTimeString("es-CO", { hour: "2-digit", minute: "2-digit" });

export const fechaTxt = (ms) => new Date(ms).toLocaleString("es-CO", { dateStyle: "short", timeStyle: "short" });

export const proteccionPill = (e) => e.proteccion === "desbloqueado" ? '<span class="pill pend">Desbloqueado</span>' : e.proteccion === "completa" ? '<span class="pill ok">Completa</span>'
  : e.proteccion === "respaldo" ? '<span class="pill pend">Respaldo</span>'
  : e.proteccion === "ninguna" ? '<span class="pill mal">Sin bloqueo</span>' : '<span class="pill" style="color:var(--mut)">—</span>';

export const ajustesPill = (e) => (e.ajustesHasta || 0) > Date.now() ? '<span class="pill pend">Habilitados</span>' : '<span class="pill ok">Bloqueados</span>';

export const requiereAtencion = (e) => alertasDe(e).length > 0;

export const pill = (e) => { const s = estadoDe(e); return `<span class="pill ${s.k}">${s.txt}</span>`; };
