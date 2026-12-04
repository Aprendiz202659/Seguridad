/* Vista Equipos */
import { POR_PAGINA } from "./config.js";
import { esSuper } from "./permisos.js";
import { $, esc } from "./util.js";
import { planHtml, valorDe, SIN } from "./grupos.js";
import { abrirDatos } from "./datosEquipo.js";
import { S } from "./estado.js";
import { ajustesPill, estadoDe, hace, pill, proteccionPill } from "./estadoEquipos.js";
import { ir } from "./navegacion.js";
import { mapas } from "./mapas.js";
import { abrirApps } from "./aplicaciones.js";
import { abrirConsumo } from "./consumo.js";
import { mostrarCodigo } from "./cripto.js";
import { mostrarQR } from "./qr.js";

/* ---------- Equipos ---------- */
export function filtrados() {
  const q = $("busca").value.trim().toLowerCase(), f = $("fEstado").value;
  return S.equipos.filter((e) => (!f || estadoDe(e).k === f) &&
    (!q || [e.puesto, e.imei, e.linea].some((x) => String(x ?? "").toLowerCase().includes(q))));
}

export function renderEquipos() {
  const lista = filtrados(), pags = Math.max(1, Math.ceil(lista.length / POR_PAGINA));
  if (S.pagina > pags) S.pagina = pags;
  const vis = lista.slice((S.pagina - 1) * POR_PAGINA, S.pagina * POR_PAGINA);
  $("filasEquipos").innerHTML = vis.map((e) => {
    const b = e.bateria, col = b == null ? "#c5cedd" : b < 20 ? "var(--mal)" : b < 50 ? "var(--pend)" : "var(--ok)";
    return `<tr><td><b>${esc(e.puesto)}</b><br><span class="mut" style="font-size:12px">${esc([valorDe(e, "proyecto"), valorDe(e, "marca"), valorDe(e, "agencia")].filter((v) => v !== SIN).join(" · ") || "Sin proyecto / marca / agencia")}</span></td><td>${esc(e.linea)}</td><td>${esc(e.imei)}</td><td>${pill(e)}</td><td>${proteccionPill(e)}</td><td>${ajustesPill(e)}</td>
      <td>${b != null ? esc(b) + "%" : "—"}<span class="bar"><i style="width:${b ?? 0}%;background:${col}"></i></span></td>
      <td>${planHtml(e)}</td>
      <td>${hace(e.ultimoReporte?.toMillis?.())}</td>
      <td><div class="acc"><button class="s" data-a="mapa" data-i="${esc(e.imei)}">Mapa</button><button class="s" data-a="qr" data-i="${esc(e.imei)}">QR</button><button class="s" data-a="codigo" data-i="${esc(e.imei)}">Código</button>${esSuper() ? `<button class="s" data-a="codigoDes" data-i="${esc(e.imei)}">Desactivar</button>` : ""}<button class="s" data-a="apps" data-i="${esc(e.imei)}">Apps</button><button class="s" data-a="datos" data-i="${esc(e.imei)}">Datos</button></div></td></tr>`;
  }).join("");
  $("vacioEquipos").hidden = lista.length > 0;
  $("pInfo").textContent = lista.length ? `Mostrando ${(S.pagina - 1) * POR_PAGINA + 1}-${(S.pagina - 1) * POR_PAGINA + vis.length} de ${lista.length} equipos · Página ${S.pagina} de ${pags}` : "";
  $("pPrev").disabled = S.pagina <= 1; $("pNext").disabled = S.pagina >= pags;
}

$("busca").oninput = () => { S.pagina = 1; renderEquipos(); };

$("fEstado").onchange = () => { S.pagina = 1; renderEquipos(); };

$("pPrev").onclick = () => { S.pagina--; renderEquipos(); };

$("pNext").onclick = () => { S.pagina++; renderEquipos(); };

export function accion(ev) {
  const b = ev.target.closest("[data-a]"); if (!b) return;
  const i = b.dataset.i;
  ({ qr: () => mostrarQR(i), codigo: () => mostrarCodigo(i), codigoDes: () => esSuper() && mostrarCodigo(i, "desactivar"), apps: () => abrirApps(i), mapa: () => irMapa(i), consumo: () => abrirConsumo(i), datos: () => abrirDatos(i) })[b.dataset.a]?.();
}

$("filasEquipos").onclick = accion;

$("filasAlertas").onclick = accion;

export function irMapa(imei) {
  S.mapaSel = imei; ir("mapa");
  const e = S.equipos.find((x) => x.imei === imei);
  if (e?.ubicacion) setTimeout(() => mapas.grande.m.setView([e.ubicacion.lat, e.ubicacion.lng], 16), 150);
}
