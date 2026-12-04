/* Alertas dentro de la página */
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { estadoDe, hace, requiereAtencion } from "./estadoEquipos.js";
import { ir } from "./navegacion.js";

/* ---------- Alertas: se muestran dentro de la página ---------- */
export function alertasDe(e) {
  const a = [], st = estadoDe(e);
  if (st.k === "pend") a.push({ k: "pend", tipo: "pend", txt: "Aún no ha reportado" });
  if (st.k === "mal") a.push({ k: "mal", tipo: "sinrep", txt: `Sin reportar ${hace(e.ultimoReporte?.toMillis?.())}` });
  if (e.proteccion === "ninguna") a.push({ k: "mal", tipo: "sinbloqueo", txt: "No está bloqueando apps (accesibilidad apagada o sin protección)" });
  (e.consumo?.bloqueadasConsumiendo || []).forEach((x) =>
    a.push({ k: "mal", tipo: "consumo", det: x.p, txt: `App bloqueada consumiendo datos: ${x.n} (${x.kb} KB)` }));
  return a;
}

export const silenciado = () => { try { return localStorage.getItem("sn_mute") === "1"; } catch { return false; } };

export function pitar() {
  if (silenciado()) return;
  try {
    const c = new (window.AudioContext || window.webkitAudioContext)(), o = c.createOscillator(), g = c.createGain();
    o.connect(g); g.connect(c.destination); o.frequency.value = 880; g.gain.value = 0.15; o.start();
    setTimeout(() => { o.stop(); c.close(); }, 350);
  } catch {}
}

export function toast(msg, destino = "alertas") {
  const box = $("toasts");
  while (box.children.length >= 5) box.firstChild.remove();
  const d = document.createElement("div"); d.className = "toast";
  d.innerHTML = `<span>⚠ ${esc(msg)}</span><span style="white-space:nowrap"><button class="s" data-ver>Ver</button> <button class="s" data-x>✕</button></span>`;
  d.querySelector("[data-ver]").onclick = () => { ir(destino); d.remove(); };
  d.querySelector("[data-x]").onclick = () => d.remove();
  box.appendChild(d); pitar(); setTimeout(() => d.remove(), 20000);
}

export function revisarAlertas() {
  if (!S.datosListos) return;
  const claves = new Map();
  S.equipos.forEach((e) => alertasDe(e).forEach((a) => {
    if (a.k !== "pend" && a.tipo) claves.set(`${e.imei}|${a.tipo}|${a.det || ""}`, `${e.puesto}: ${a.txt}`);
  }));
  if (S.vistasAlertas === null) { if (claves.size) toast(`${claves.size} alerta(s) activa(s). Revisa la sección Alertas.`); }
  else claves.forEach((msg, k) => { if (!S.vistasAlertas.has(k)) toast(msg); });
  S.vistasAlertas = new Set(claves.keys());
  $("campanaN").textContent = claves.size;
  document.title = (claves.size ? `(${claves.size}) ` : "") + "Seguridad Nacional – Panel";
}

export function renderAlertas() {
  const l = S.equipos.filter(requiereAtencion);
  $("filasAlertas").innerHTML = l.map((e) => `<tr><td><b>${esc(e.puesto)}</b></td><td>${esc(e.linea)}</td><td>${esc(e.imei)}</td>
    <td>${alertasDe(e).map((a) => `<span class="pill ${a.k}">${esc(a.txt)}</span>`).join(" ")}</td>
    <td>${e.ubicacion ? `${e.ubicacion.lat.toFixed(5)}, ${e.ubicacion.lng.toFixed(5)}` : "—"}</td>
    <td><div class="acc">${e.ubicacion ? `<button class="s" data-a="mapa" data-i="${esc(e.imei)}">Ver en mapa</button>` : ""}<button class="s" data-a="consumo" data-i="${esc(e.imei)}">Consumo</button><button class="s" data-a="apps" data-i="${esc(e.imei)}">Apps</button></div></td></tr>`).join("");
  $("vacioAlertas").hidden = l.length > 0;
}

$("campana").onclick = () => ir("alertas");

export const pintarSonido = () => { $("btnSonido").textContent = silenciado() ? "🔇" : "🔊"; };

$("btnSonido").onclick = () => { try { localStorage.setItem("sn_mute", silenciado() ? "0" : "1"); } catch {} pintarSonido(); };

pintarSonido();
