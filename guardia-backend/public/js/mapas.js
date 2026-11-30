/* Mapas */
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { estadoDe, fechaTxt, pill } from "./estadoEquipos.js";
import { abrirApps } from "./aplicaciones.js";

/* ---------- Mapas ---------- */
export const mapas = {};

export function asegurarMapa(clave, id) {
  if (!mapas[clave]) {
    const m = L.map(id).setView([4.711, -74.072], 11);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19, attribution: "© OpenStreetMap" }).addTo(m);
    mapas[clave] = { m, capa: L.layerGroup().addTo(m), ajustado: false };
  }
  setTimeout(() => mapas[clave].m.invalidateSize(), 80);
}

export function pintar(clave, filtro, alClic) {
  const mp = mapas[clave]; if (!mp) return;
  mp.capa.clearLayers();
  const pts = [];
  S.equipos.filter(filtro).forEach((e) => {
    const u = e.ubicacion; if (!u) return;
    const icon = L.divIcon({ className: "", html: `<span class="pin ${estadoDe(e).k}"></span>`, iconSize: [20, 20], iconAnchor: [10, 10] });
    L.marker([u.lat, u.lng], { icon }).addTo(mp.capa).on("click", () => alClic(e));
    pts.push([u.lat, u.lng]);
  });
  if (pts.length && !mp.ajustado) { mp.m.fitBounds(pts, { padding: [40, 40], maxZoom: 16 }); mp.ajustado = true; }
}

/* ---------- Mapa ---------- */
export function renderMapa() {
  const f = $("fMapa").value;
  pintar("grande", (e) => !f || estadoDe(e).k === f, (e) => { S.mapaSel = e.imei; renderMapa(); });
  const e = S.equipos.find((x) => x.imei === S.mapaSel);
  $("selMapa").innerHTML = e ? `<b>${esc(e.puesto)}</b><br>${pill(e)}<br><br>IMEI: ${esc(e.imei)}<br>Línea: ${esc(e.linea)}<br>
    <span class="mut">Última actualización: ${e.ultimoReporte?.toMillis ? fechaTxt(e.ultimoReporte.toMillis()) : "—"}</span><br><br>
    <button class="p" id="btnDet" style="width:100%">Ver detalles</button>` : '<span class="mut">Toca un marcador para ver el equipo.</span>';
  if (e) $("btnDet").onclick = () => abrirApps(e.imei);
}

$("fMapa").onchange = () => { mapas.grande && (mapas.grande.ajustado = false); renderMapa(); };
