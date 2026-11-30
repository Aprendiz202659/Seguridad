/* Utilidades comunes */

export const $ = (id) => document.getElementById(id);

export const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;" }[c]));

/** Fecha de hoy en hora LOCAL (con toISOString saldría la de mañana después de las 7 p. m. en Colombia). */
export const hoyISO = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };

export const fechaDMA = (iso) => iso ? iso.split("-").reverse().join("/") : "";
