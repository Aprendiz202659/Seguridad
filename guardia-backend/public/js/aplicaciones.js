import { registrar } from "./bitacora.js";
/* Aplicaciones y reglas */
import { db, arrayRemove, arrayUnion, doc, getDoc, updateDoc } from "./firebase.js";
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { ir } from "./navegacion.js";
import { can } from "./permisos.js";

const AJ = "__ajustes__";

/* ---------- Aplicaciones y reglas ---------- */
export async function cargarApps() {
  S.appsLista = [];
  if (!S.appsImei) return;
  try { const s = await getDoc(doc(db, "dispositivos", S.appsImei, "apps", "lista")); S.appsLista = s.exists() ? (s.data().apps || []) : []; }
  catch { S.appsLista = []; }
}

export async function abrirApps(imei) { S.appsImei = imei; await cargarApps(); S.firmaOpciones = ""; ir("apps"); }

export function renderApps() {
  const firma = S.equipos.map((e) => e.imei + e.puesto).join("|");
  if (firma !== S.firmaOpciones) {
    S.firmaOpciones = firma;
    if (!S.appsImei && S.equipos.length) { S.appsImei = S.equipos[0].imei; cargarApps().then(renderApps); }
    $("appsEquipo").innerHTML = S.equipos.map((e) => `<option value="${esc(e.imei)}" ${e.imei === S.appsImei ? "selected" : ""}>${esc(e.puesto)} – ${esc(e.imei)}</option>`).join("");
  }
  const e = S.equipos.find((x) => x.imei === S.appsImei);
  const bloq = e?.appsBloqueadas || [];
  const q = $("appsBuscar").value.trim().toLowerCase();
  const conocidas = new Map(S.appsLista.map((a) => [a.paquete, a.nombre]));
  bloq.forEach((p) => { if (!conocidas.has(p)) conocidas.set(p, p); });
  let filas = [...conocidas].map(([paquete, nombre]) => ({ paquete, nombre, b: bloq.includes(paquete) }));
  // «Ajustes» del celular como una app más de la lista: encendido = pide código; apagado = abierto
  const ajBloq = !e || !((e.ajustesHasta || 0) > Date.now());
  filas.push({ paquete: AJ, nombre: "Ajustes (Configuración del celular)", b: ajBloq, ajustes: true });
  if (S.appsTab === "bloq") filas = filas.filter((a) => a.b); else if (S.appsTab === "perm") filas = filas.filter((a) => !a.b);
  filas = filas.filter((a) => !q || a.nombre.toLowerCase().includes(q) || a.paquete.toLowerCase().includes(q)).sort((a, b) => a.nombre.localeCompare(b.nombre));
  $("appsInfo").textContent = !e ? "Aún no hay equipos registrados."
    : S.appsLista.length ? `${S.appsLista.length} aplicaciones en el celular · ${bloq.length} bloqueadas` : "El celular aún no ha enviado su lista de aplicaciones.";
  $("filasApps").innerHTML = filas.map((a) => `<tr><td><b>${esc(a.nombre)}</b></td><td class="mut">${a.ajustes ? "Configuración del sistema" : esc(a.paquete)}</td>
    <td><span class="pill ${a.b ? "mal" : "ok"}">${a.b ? "Pide código" : "Permitida"}</span></td>
    <td><label class="sw" style="margin:0"><input type="checkbox" data-pkg="${esc(a.paquete)}" ${a.b ? "checked" : ""} ${can(a.ajustes ? "ajustes" : "editarApps") ? "" : "disabled"}><span></span></label></td></tr>`).join("");
}

$("appsEquipo").onchange = async (ev) => { S.appsImei = ev.target.value; await cargarApps(); renderApps(); };

$("appsBuscar").oninput = renderApps;

$("appsTabs").onclick = (ev) => {
  const b = ev.target.closest("button[data-t]"); if (!b) return;
  S.appsTab = b.dataset.t; document.querySelectorAll("#appsTabs button").forEach((x) => x.classList.toggle("on", x === b)); renderApps();
};

$("filasApps").addEventListener("change", async (ev) => {
  const cb = ev.target.closest("input[data-pkg]"); if (!cb) return;
  try {
    if (cb.dataset.pkg === AJ) {   // encendido = bloqueado (pide código); apagado = abierto hasta que lo vuelvas a encender
      await updateDoc(doc(db, "dispositivos", S.appsImei), { ajustesHasta: cb.checked ? 0 : Date.now() + 525600 * 60000 });
      registrar("ajustes_" + (cb.checked ? "bloqueados" : "habilitados"), S.appsImei);
      return;
    }
    await updateDoc(doc(db, "dispositivos", S.appsImei), { appsBloqueadas: cb.checked ? arrayUnion(cb.dataset.pkg) : arrayRemove(cb.dataset.pkg) });
  } catch (e) { alert("No se pudo guardar: " + e.message); cb.checked = !cb.checked; }
});
