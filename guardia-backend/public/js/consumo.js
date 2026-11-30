/* Consumo de datos */
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { hace } from "./estadoEquipos.js";
import { accion } from "./equipos.js";

/* ---------- Consumo de datos ---------- */
export const mbTxt = (mb) => mb == null ? "—" : mb >= 1024 ? (mb / 1024).toFixed(2) + " GB" : Number(mb).toFixed(1) + " MB";

export function renderConsumo() {
  let total = 0, conAlerta = 0;
  $("filasConsumo").innerHTML = S.equipos.map((e) => {
    const c = e.consumo, bc = c?.bloqueadasConsumiendo || [];
    total += c?.movilHoyMB || 0; if (bc.length) conAlerta++;
    return `<tr><td><b>${esc(e.puesto)}</b></td><td>${mbTxt(c?.movilHoyMB)}</td><td>${mbTxt(c?.movilMesMB)}</td><td>${mbTxt(c?.wifiHoyMB)}</td>
      <td>${bc.length ? `<span class="pill mal">${bc.length} consumiendo</span> ${esc(bc.map((x) => x.n).join(", "))}` : c?.error ? '<span class="pill mal" title="' + esc(c.error) + '">No se pudo medir</span>' : c ? '<span class="pill ok">Sin consumo</span>' : '<span class="pill" style="color:var(--mut)">Sin datos</span>'}</td>
      <td>${c?.actualizado ? hace(c.actualizado) : "—"}</td>
      <td><button class="s" data-a="consumo" data-i="${esc(e.imei)}">Detalle</button></td></tr>`;
  }).join("");
  $("cTotal").textContent = mbTxt(total); $("cAlertas").textContent = conAlerta;
  $("vacioConsumo").hidden = S.equipos.length > 0;
}

export function abrirConsumo(imei) {
  const e = S.equipos.find((x) => x.imei === imei); if (!e) return;
  const c = e.consumo, bloq = e.appsBloqueadas || [];
  const consumiendo = new Set((c?.bloqueadasConsumiendo || []).map((x) => x.p));
  $("consTitulo").textContent = `Consumo – ${e.puesto}`;
  $("consResumen").textContent = c?.error
    ? `No se pudo medir el consumo (${c.error}). En la app del celular: Configuración → Medición de consumo de datos.`
    : c
    ? `Datos móviles hoy: ${mbTxt(c.movilHoyMB)} · este mes: ${mbTxt(c.movilMesMB)} · Wi-Fi hoy: ${mbTxt(c.wifiHoyMB)} · medido ${hace(c.actualizado)}`
    : "El celular aún no ha enviado mediciones de consumo.";
  $("consApps").innerHTML = (c?.apps || []).map((a) => `<tr><td><b>${esc(a.n)}</b><br><span class="mut">${esc(a.p)}</span></td><td>${mbTxt(a.mb)}</td>
    <td>${consumiendo.has(a.p) ? '<span class="pill mal">Bloqueada y consumiendo</span>' : bloq.includes(a.p) ? '<span class="pill ok">Bloqueada</span>' : '<span class="pill">Permitida</span>'}</td></tr>`).join("")
    || '<tr><td colspan="3" class="mut">Sin datos.</td></tr>';
  $("dlgConsumo").showModal();
}

$("filasConsumo").onclick = accion;
