/* Navegación entre vistas */
import { $ } from "./util.js";
import { S } from "./estado.js";
import { TITULOS } from "./config.js";
import { requiereAtencion } from "./estadoEquipos.js";
import { asegurarMapa, renderMapa } from "./mapas.js";
import { renderInicio, renderResumen } from "./inicio.js";
import { renderEquipos } from "./equipos.js";
import { renderApps } from "./aplicaciones.js";
import { renderAlertas, revisarAlertas } from "./alertas.js";
import { renderConsumo } from "./consumo.js";
import { renderControl } from "./control.js";
import { renderUsuarios } from "./usuarios.js";
import { renderActas } from "./actas.js";
import { renderInformes } from "./informes.js";
import { renderCorreo } from "./correo.js";
import { llenarListas } from "./grupos.js";

/* ---------- Navegación ---------- */
document.querySelectorAll("#menu a").forEach((a) => a.onclick = () => ir(a.dataset.v));

export function ir(v) {
  S.vista = v;
  document.querySelectorAll("#menu a").forEach((a) => a.classList.toggle("on", a.dataset.v === v || (v === "registrar" && a.dataset.v === "registrar")));
  document.querySelectorAll(".vista").forEach((s) => s.hidden = s.id !== "v-" + v);
  $("titulo").textContent = TITULOS[v][0]; $("crumb").textContent = TITULOS[v][1];
  if (v === "mapa") asegurarMapa("grande", "mapaGrande");
  render();
}

$("btnNuevo").onclick = () => ir("registrar");

export function render() {
  const n = S.equipos.filter(requiereAtencion).length;
  $("cntAlertas").textContent = n; $("cntAlertas").hidden = !n;
  renderResumen();
  ({ inicio: renderInicio, equipos: renderEquipos, mapa: renderMapa, apps: renderApps, consumo: renderConsumo, control: renderControl, usuarios: renderUsuarios, actas: renderActas, informes: renderInformes, correo: renderCorreo, registrar: llenarListas, alertas: renderAlertas }[S.vista] || (() => {}))();
  revisarAlertas();
}
