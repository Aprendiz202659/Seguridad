/* Agrupar equipos por marca / proyecto / agencia y calcular la renovación del plan */
import { S } from "./estado.js";
import { $, esc } from "./util.js";

export const DIMS = { marca: ["Marca", "marcaCliente"], proyecto: ["Proyecto", "proyecto"], agencia: ["Agencia", "agencia"] };
export const SIN = "Sin asignar";

export const valorDe = (e, dim) => String(e[DIMS[dim][1]] || "").trim() || SIN;
export const valoresDe = (dim) => [...new Set(S.equipos.map((e) => valorDe(e, dim)))].sort((a, b) => a.localeCompare(b, "es"));

/** Próxima renovación del plan según el día del mes registrado. */
export function renovacion(e) {
  const d = parseInt(e.diaRenovacion, 10);
  if (!d || d < 1 || d > 31) return null;
  const hoy = new Date(); hoy.setHours(0, 0, 0, 0);
  const en = (y, m) => new Date(y, m, Math.min(d, new Date(y, m + 1, 0).getDate()));
  let n = en(hoy.getFullYear(), hoy.getMonth());
  if (n < hoy) n = en(hoy.getFullYear(), hoy.getMonth() + 1);
  return { fecha: n, dias: Math.round((n - hoy) / 864e5), dia: d };
}

const dm = (f) => `${String(f.getDate()).padStart(2, "0")}/${String(f.getMonth() + 1).padStart(2, "0")}`;
const cuando = (r) => r.dias === 0 ? "hoy" : r.dias === 1 ? "mañana" : `en ${r.dias} días`;

export function planHtml(e) {
  const plan = e.plan ? esc(e.plan) : '<span class="mut">Sin plan</span>';
  const r = renovacion(e);
  if (!r) return `${plan}<br><span class="mut">Renovación sin definir</span>`;
  const col = r.dias <= 3 ? "var(--mal)" : r.dias <= 7 ? "var(--pend)" : "inherit";
  return `${plan}<br><span style="color:${col}">Renueva el día ${r.dia} · ${cuando(r)} (${dm(r.fecha)})</span>`;
}

export function planTxt(e) {
  const r = renovacion(e);
  return `${e.plan || "Sin plan"}${r ? ` · renueva el día ${r.dia} (${dm(r.fecha)})` : ""}`;
}

/** Sugerencias para los campos Proyecto / Marca / Agencia (lo que ya existe en equipos y actas). */
export function llenarListas() {
  const fuentes = [...S.equipos, ...S.actas];
  const lista = (campo) => [...new Set(fuentes.map((x) => String(x[campo] || "").trim()).filter(Boolean))].sort((a, b) => a.localeCompare(b, "es"));
  [["dlProyectos", "proyecto"], ["dlMarcas", "marcaCliente"], ["dlAgencias", "agencia"]].forEach(([id, campo]) => {
    $(id).innerHTML = lista(campo).map((v) => `<option value="${esc(v)}">`).join("");
  });
}
