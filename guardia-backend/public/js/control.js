import { registrar } from "./bitacora.js";
/* Control del equipo */
import { db, doc, updateDoc } from "./firebase.js";
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { horaTxt } from "./estadoEquipos.js";
import { cargarApps } from "./aplicaciones.js";
import { can } from "./permisos.js";

/* ---------- Control del equipo: desbloqueo total, Ajustes y permisos ---------- */
export const PERMISOS_CEL = [   // clave, nombre, permitido por defecto
  ["camara", "Cámara", true], ["capturas", "Capturas de pantalla", true], ["usb", "Archivos por USB", false],
  ["sd", "Tarjeta SD y medios externos", true], ["bluetooth", "Bluetooth", true], ["wifi", "Cambiar redes Wi-Fi", true],
  ["redesMoviles", "Cambiar redes móviles", true], ["roaming", "Datos en roaming", true],
  ["hotspot", "Compartir internet (hotspot)", true], ["llamadas", "Llamadas salientes", true], ["sms", "Mensajes SMS", true]
];

let firmaCtrl = "";

export function renderControl() {
  const firma = S.equipos.map((e) => e.imei + e.puesto).join("|");
  if (firma !== firmaCtrl) {
    firmaCtrl = firma;
    if (!S.appsImei && S.equipos.length) S.appsImei = S.equipos[0].imei;
    $("ctrlEquipo").innerHTML = S.equipos.map((e) => `<option value="${esc(e.imei)}" ${e.imei === S.appsImei ? "selected" : ""}>${esc(e.puesto)} – ${esc(e.imei)}</option>`).join("");
  }
  const e = S.equipos.find((x) => x.imei === S.appsImei);
  const dh = e?.desbloqueoHasta || 0, abierto = dh > Date.now();
  $("desbTxt").innerHTML = !e ? "" : abierto
    ? `<span class="pill pend">Desbloqueado</span> ${dh > Date.now() + 30 * 86400000 ? "hasta que lo restaures" : "hasta las " + horaTxt(dh)}`
    : '<span class="pill ok">Protección activa</span>';
  $("desbBox").querySelectorAll("button").forEach((b) => b.disabled = !e || !can("desbloqueoTotal"));
  const perm = e?.permisos || {};
  const html = PERMISOS_CEL.map(([k, t, def]) => `<div class="perm"><span>${esc(t)}</span><label class="sw" style="margin:0"><input type="checkbox" data-perm="${k}" ${(perm[k] ?? def) ? "checked" : ""} ${e && can("permisosCelular") ? "" : "disabled"}><span></span></label></div>`).join("");
  if ($("permGrid").dataset.h !== html) { $("permGrid").innerHTML = html; $("permGrid").dataset.h = html; }
}

$("ctrlEquipo").onchange = async (ev) => { S.appsImei = ev.target.value; S.firmaOpciones = ""; await cargarApps(); renderControl(); };

$("desbBox").onclick = async (ev) => {
  const b = ev.target.closest("[data-d]"); if (!b || !S.appsImei) return;
  const min = Number(b.dataset.d);
  if (min && !confirm("¿Desbloquear totalmente este celular? Quedará sin bloqueos hasta que lo restaures o venza el tiempo.")) return;
  try { await updateDoc(doc(db, "dispositivos", S.appsImei), { desbloqueoHasta: min ? Date.now() + min * 60000 : 0 }); registrar("desbloqueo_total", S.appsImei, min ? `${min} min` : "restaurar"); }
  catch (err) { alert("No se pudo guardar: " + err.message); }
};

$("permGrid").addEventListener("change", async (ev) => {
  const cb = ev.target.closest("input[data-perm]"); if (!cb || !S.appsImei) return;
  try { await updateDoc(doc(db, "dispositivos", S.appsImei), { ["permisos." + cb.dataset.perm]: cb.checked }); }
  catch (err) { alert("No se pudo guardar: " + err.message); cb.checked = !cb.checked; }
});
