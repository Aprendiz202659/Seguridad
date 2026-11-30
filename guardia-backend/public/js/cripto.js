/* Criptografía (misma lógica que UnlockCode.kt) */
import { PASO_SEGUNDOS } from "./config.js";
import { $ } from "./util.js";

/* ---------- Criptografía: misma lógica que UnlockCode.kt ---------- */
export const b64 = (s) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));

export const toB64 = (u8) => btoa(String.fromCharCode(...u8));

export async function hmac(keyBytes, msgBytes) {
  const k = await crypto.subtle.importKey("raw", keyBytes, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return new Uint8Array(await crypto.subtle.sign("HMAC", k, msgBytes));
}

export function maestra() {
  const m = $("maestra").value.trim();
  if (!m) throw new Error("Escribe la clave maestra arriba.");
  return b64(m);
}

export const claveEquipo = async (imei) => hmac(maestra(), new TextEncoder().encode(imei));

export async function passwordEquipo(imei) {
  const h = await hmac(maestra(), new TextEncoder().encode("pw:" + imei));
  return toB64(h.slice(0, 18)).replace(/[+/=]/g, "x");
}

export async function codigoDe(claveBytes, contador) {
  const buf = new ArrayBuffer(8);
  new DataView(buf).setBigUint64(0, BigInt(contador));
  const h = await hmac(claveBytes, new Uint8Array(buf));
  const o = h[h.length - 1] & 0x0f;
  const n = ((h[o] & 0x7f) << 24) | (h[o + 1] << 16) | (h[o + 2] << 8) | h[o + 3];
  return String(n % 1000000).padStart(6, "0");
}

export async function mostrarCodigo(imei) {
  try {
    const clave = await claveEquipo(imei);
    const ahora = Math.floor(Date.now() / 1000), cont = Math.floor(ahora / PASO_SEGUNDOS);
    $("dlgTitulo").textContent = "Código de desbloqueo";
    $("dlgCod").textContent = await codigoDe(clave, cont);
    $("dlgInfo").textContent = `Equipo ${imei}. Cambia en ${Math.ceil(((cont + 1) * PASO_SEGUNDOS - ahora) / 60)} min.`;
    $("dlgCodigo").showModal();
  } catch (e) { alert(e.message); }
}
