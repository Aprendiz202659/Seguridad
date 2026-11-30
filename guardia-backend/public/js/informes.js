/* Informes: filtrar equipos por proyecto, marca y agencia, y descargar en Excel (CSV) */
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { estadoDe, hace } from "./estadoEquipos.js";
import { DIMS, valorDe, valoresDe, planHtml, planTxt } from "./grupos.js";

const SEL = { proyecto: "fProyecto", marca: "fMarca", agencia: "fAgencia" };
const filtros = () => Object.fromEntries(Object.entries(SEL).map(([d, id]) => [d, $(id).value]));

function llenarSelects() {
  Object.entries(SEL).forEach(([d, id]) => {
    const s = $(id), actual = s.value;
    s.innerHTML = `<option value="">Todos: ${DIMS[d][0].toLowerCase()}</option>` + valoresDe(d).map((v) => `<option ${v === actual ? "selected" : ""}>${esc(v)}</option>`).join("");
  });
}

export const filtrados = () => {
  const f = filtros(), est = $("fInfEstado").value;
  return S.equipos.filter((e) => Object.keys(SEL).every((d) => !f[d] || valorDe(e, d) === f[d]) && (!est || estadoDe(e).k === est));
};

export function renderInformes() {
  llenarSelects();
  const l = filtrados();
  const ok = l.filter((e) => estadoDe(e).k === "ok").length;
  $("infResumen").textContent = `${l.length} equipo(s) · ${ok} en línea · ${l.length - ok} sin reportar o pendientes`;
  $("filasInformes").innerHTML = l.map((e) => {
    const s = estadoDe(e);
    return `<tr><td><b>${esc(e.puesto)}</b></td><td>${esc(valorDe(e, "proyecto"))}</td><td>${esc(valorDe(e, "marca"))}</td><td>${esc(valorDe(e, "agencia"))}</td>
      <td>${esc(e.linea)}</td><td>${planHtml(e)}</td><td><span class="pill ${s.k}">${s.txt}</span></td><td>${e.bateria != null ? esc(e.bateria) + "%" : "—"}</td><td>${hace(e.ultimoReporte?.toMillis?.())}</td></tr>`;
  }).join("");
  $("vacioInformes").hidden = l.length > 0;
}

["fProyecto", "fMarca", "fAgencia", "fInfEstado"].forEach((id) => $(id).onchange = renderInformes);

$("btnCsv").onclick = () => {
  const l = filtrados();
  // Una celda que empiece por = + - @ se tomaría como fórmula en Excel: se le antepone un apóstrofo
  const c = (v) => { let t = String(v ?? ""); if (/^[=+\-@\t\r]/.test(t)) t = "'" + t; return `"${t.replace(/"/g, '""')}"`; };
  const filas = [["Puesto", "Proyecto", "Marca", "Agencia", "Línea", "IMEI", "Plan y renovación", "Estado", "Batería %", "Último reporte"],
    ...l.map((e) => [e.puesto, valorDe(e, "proyecto"), valorDe(e, "marca"), valorDe(e, "agencia"), e.linea, e.imei, planTxt(e), estadoDe(e).txt, e.bateria ?? "",
      e.ultimoReporte?.toMillis ? new Date(e.ultimoReporte.toMillis()).toLocaleString("es-CO") : ""])];
  const blob = new Blob(["﻿" + filas.map((f) => f.map(c).join(";")).join("\r\n")], { type: "text/csv;charset=utf-8" });
  const a = document.createElement("a"); a.href = URL.createObjectURL(blob);
  a.download = `Informe_equipos_${new Date().toISOString().slice(0, 10)}.csv`; a.click(); URL.revokeObjectURL(a.href);
};
