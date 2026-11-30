/* Vista Inicio (dashboard con filtro por marca, proyecto o agencia) */
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { estadoDe } from "./estadoEquipos.js";
import { ir } from "./navegacion.js";
import { DIMS, SIN, valorDe, renovacion } from "./grupos.js";

let dim = "todas", rango = 30;
const COLORES = ["#2563eb", "#16a34a", "#f59e0b", "#dc2626", "#7c3aed", "#0891b2", "#db2777", "#65a30d", "#ea580c", "#475569"];

/** Gráfica de torta (dona) en SVG, con leyenda. items: [{ n, v, c }] */
function torta(id, items, titulo = "equipos") {
  const total = items.reduce((s, x) => s + x.v, 0), R = 40, L = 2 * Math.PI * R;
  let acum = 0;
  const arcos = total ? items.filter((x) => x.v).map((x) => {
    const largo = x.v / total * L, a = `<circle cx="60" cy="60" r="${R}" fill="none" stroke="${x.c}" stroke-width="22" stroke-dasharray="${largo.toFixed(2)} ${(L - largo).toFixed(2)}" stroke-dashoffset="${(-acum).toFixed(2)}" transform="rotate(-90 60 60)"><title>${esc(x.n)}: ${x.v}</title></circle>`;
    acum += largo; return a;
  }).join("") : `<circle cx="60" cy="60" r="${R}" fill="none" stroke="#e2e8f0" stroke-width="22"/>`;
  $(id).innerHTML = `<div class="torta grande"><svg viewBox="0 0 120 120">${arcos}<text x="60" y="62" text-anchor="middle" class="tot">${total}</text><text x="60" y="73" text-anchor="middle" class="sub">${titulo}</text></svg>
    <ul>${items.filter((x) => x.v).map((x) => `<li><i style="background:${x.c}"></i><span title="${esc(x.n)}">${esc(x.n)}</span><b>${x.v}</b><em class="mut" style="font-style:normal;width:38px;text-align:right">${Math.round(x.v * 100 / total)}%</em></li>`).join("") || '<li class="mut">Sin datos todavía</li>'}</ul></div>`;
}



/** Estado general de los equipos (banner y tarjetas). Se muestra en Alertas; las tarjetas de protección, batería y planes, en Inicio. */
export function renderResumen() {
  const lista = S.equipos;
  const tot = lista.length, ok = lista.filter((e) => estadoDe(e).k === "ok").length;
  const mal = lista.filter((e) => estadoDe(e).k === "mal").length, pend = tot - ok - mal;
  $("sTotal").textContent = tot; $("sOk").textContent = ok; $("sMal").textContent = mal; $("sPend").textContent = pend;
  $("sOkP").textContent = tot ? Math.round(ok * 100 / tot) + "%" : ""; $("sMalP").textContent = tot ? Math.round(mal * 100 / tot) + "%" : "";
  $("sProt").textContent = lista.filter((e) => e.proteccion === "completa").length;
  $("sFal").textContent = lista.filter((e) => (e.bloqueo?.fallidas || []).length > 0).length;
  $("sBat").textContent = lista.filter((e) => e.bateria != null && e.bateria < 20).length;
  $("sRen").textContent = lista.filter((e) => { const r = renovacion(e); return r && r.dias <= 7; }).length;
  $("banTxt").textContent = tot ? `${ok} de ${tot} equipos están reportando` : "Aún no hay equipos registrados";
  const bp = $("banPill"); bp.className = "pill " + (mal || pend ? "mal" : "ok");
  bp.textContent = tot && !mal && !pend ? "Todos los equipos reportan" : `${mal + pend} equipo(s) requieren atención`;

}


$("iDim").onchange = () => { dim = $("iDim").value; renderInicio(); };
$("iRango").onchange = () => { rango = parseInt($("iRango").value, 10); renderInicio(); };
$("iActualizar").onclick = () => renderInicio();
$("iDetalle").onclick = () => ir("informes");
$("iTodas").onclick = () => ir("equipos");

const MAX = 9;   // más de 9 porciones se agrupan en «Otros»
const DIA = 864e5;

/** Línea suave con área para las tarjetas (serie de valores). */
function spark(id, serie, color) {
  const w = 160, h = 40, max = Math.max(...serie, 1), min = Math.min(...serie, 0);
  const pts = serie.map((v, i) => [serie.length > 1 ? i * w / (serie.length - 1) : w / 2, h - 4 - (max === min ? 0 : (v - min) / (max - min) * (h - 10))]);
  const linea = pts.map((p, i) => (i ? "L" : "M") + p[0].toFixed(1) + " " + p[1].toFixed(1)).join(" ");
  $(id).innerHTML = `<defs><linearGradient id="g${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${color}" stop-opacity=".28"/><stop offset="1" stop-color="${color}" stop-opacity="0"/></linearGradient></defs>
    <path d="${linea} L${w} ${h} L0 ${h} Z" fill="url(#g${id})"/><path d="${linea}" fill="none" stroke="${color}" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" vector-effect="non-scaling-stroke"/>`;
}

const variacion = (id, ini, fin) => {
  const p = ini ? Math.round((fin - ini) * 100 / ini) : (fin > 0 ? 100 : 0);
  const el = $(id); el.textContent = `${p > 0 ? "↑" : p < 0 ? "↓" : "→"} ${Math.abs(p)}%`;
  el.style.color = p > 0 ? "#16a34a" : p < 0 ? "#dc2626" : "#64748b";
};

const cuando = (ms) => {
  const d = new Date(ms), hoy = new Date(); hoy.setHours(0, 0, 0, 0);
  const hora = d.toLocaleTimeString("es-CO", { hour: "2-digit", minute: "2-digit" });
  const dias = Math.floor((hoy - new Date(d).setHours(0, 0, 0, 0)) / DIA);
  return dias <= 0 ? `Hoy, ${hora}` : dias === 1 ? `Ayer, ${hora}` : `${d.toLocaleDateString("es-CO", { day: "2-digit", month: "short" })}, ${hora}`;
};

const ICO = {
  eq: '<svg viewBox="0 0 24 24"><path d="M17 1H7a2 2 0 00-2 2v18a2 2 0 002 2h10a2 2 0 002-2V3a2 2 0 00-2-2zm0 17H7V5h10z"/></svg>',
  acta: '<svg viewBox="0 0 24 24"><path d="M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8zm-1 7V3.5L18.5 9z"/></svg>',
  ok: '<svg viewBox="0 0 24 24"><path d="M12 2a10 10 0 100 20 10 10 0 000-20zm-2 15l-5-5 1.4-1.4L10 14.2l7.6-7.6L19 8z"/></svg>'
};

/* ---------- Inicio ---------- */
export function renderInicio() {
  renderResumen();
  const lista = S.equipos, tot = lista.length;
  const ok = lista.filter((e) => estadoDe(e).k === "ok").length, mal = lista.filter((e) => estadoDe(e).k === "mal").length, pend = tot - ok - mal;

  // ----- tarjetas con línea de tendencia (cuántos había cada día del periodo) -----
  const fin = new Date(); fin.setHours(23, 59, 59, 999);
  const dias = Array.from({ length: rango }, (_, i) => fin.getTime() - (rango - 1 - i) * DIA);
  const serie = (fn) => dias.map((t) => fn(lista.filter((e) => { const c = e.creadoEn?.toMillis?.(); return !c || c <= t; })));
  const distintos = (d) => (l) => new Set(l.map((e) => valorDe(e, d)).filter((v) => v !== SIN)).size;
  const defs = [["Eq", (l) => l.length, "#2563eb"], ["Ma", distintos("marca"), "#7c3aed"], ["Pr", distintos("proyecto"), "#16a34a"], ["Ag", distintos("agencia"), "#ea580c"]];
  defs.forEach(([k, fn, color]) => {
    const sr = serie(fn);
    $("k" + k).textContent = sr[sr.length - 1]; spark("sp" + k, sr, color); variacion("v" + k, sr[0], sr[sr.length - 1]);
  });

  // ----- una sola torta -----
  const clave = (e) => dim === "todas" ? ["marca", "proyecto", "agencia"].map((d) => valorDe(e, d)).filter((v) => v !== SIN).join(" · ") || SIN : valorDe(e, dim);
  $("iGrupoTit").textContent = dim === "todas" ? "Equipos por Marca · Proyecto · Agencia" : `Equipos por ${DIMS[dim][0]}`;
  const g = {}; lista.forEach((e) => { const k = clave(e); g[k] = (g[k] || 0) + 1; });
  let items = Object.entries(g).sort((a, b) => b[1] - a[1]);
  if (items.length > MAX + 1) items = [...items.slice(0, MAX), ["Otros", items.slice(MAX).reduce((s, x) => s + x[1], 0)]];
  torta("tGrupo", items.map(([n, v], j) => ({ n, v, c: n === SIN || n === "Otros" ? "#94a3b8" : COLORES[j % COLORES.length] })));

  // ----- estado general -----
  const pct = tot ? Math.round(ok * 100 / tot) : 0, R = 44, L = 2 * Math.PI * R;
  $("eAnillo").innerHTML = `<svg viewBox="0 0 120 120" width="150" height="150"><circle cx="60" cy="60" r="${R}" fill="none" stroke="#e2e8f0" stroke-width="11"/>
    <circle cx="60" cy="60" r="${R}" fill="none" stroke="#16a34a" stroke-width="11" stroke-linecap="round" stroke-dasharray="${(L * pct / 100).toFixed(1)} ${L.toFixed(1)}" transform="rotate(-90 60 60)"/>
    <text x="60" y="62" text-anchor="middle" style="font-size:22px;font-weight:700;fill:#1e293b">${pct}%</text><text x="60" y="76" text-anchor="middle" style="font-size:8px;fill:#64748b">Equipos activos</text></svg>`;
  $("eLeyenda").innerHTML = [["Activos", ok, "#16a34a"], ["Inactivos", mal, "#94a3b8"], ["Pendientes", pend, "#f59e0b"]]
    .map(([n, v, c]) => `<li><i style="background:${c}"></i><span>${n}</span><b>${v}</b></li>`).join("");

  // ----- sistema -----
  const falla = mal || pend;
  $("sisTxt").textContent = !tot ? "Aún no hay equipos registrados." : falla ? `${falla} equipo(s) requieren atención.` : "Todos los servicios funcionan correctamente.";
  $("sisPunto").style.background = falla ? "#f59e0b" : "#16a34a"; $("sisEst").textContent = falla ? "Revisar" : "En línea";

  // ----- actividad reciente (dentro del periodo) -----
  const desde = Date.now() - rango * DIA, ev = [];
  lista.forEach((e) => {
    const c = e.creadoEn?.toMillis?.(), r = e.ultimoReporte?.toMillis?.();
    if (c) ev.push({ t: c, ti: "Equipo registrado", d: e.puesto, c: "#2563eb", i: ICO.eq });
    if (r) ev.push({ t: r, ti: "Equipo sincronizado", d: e.puesto, c: "#16a34a", i: ICO.ok });
  });
  S.actas.forEach((a) => { const c = a.creadoEn?.toMillis?.(); if (c) ev.push({ t: c, ti: "Acta generada", d: a.puesto, c: "#f59e0b", i: ICO.acta }); });
  ev.sort((a, b) => b.t - a.t);
  $("actividad").innerHTML = ev.filter((x) => x.t >= desde).slice(0, 5).map((x) =>
    `<div class="ini-act"><span class="pt" style="background:${x.c}"></span><div><b>${esc(x.ti)}</b><small>${esc(x.d)} · ${cuando(x.t)}</small></div><span class="ico">${x.i}</span></div>`).join("")
    || '<p class="mut">Sin actividad en este periodo.</p>';
}
