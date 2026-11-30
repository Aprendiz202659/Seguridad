/* Correos de los puestos nuevos: se generan solos al registrar un puesto nuevo */
import { auth, db, addDoc, collection, deleteDoc, doc, serverTimestamp, updateDoc } from "./firebase.js";
import { $, esc, fechaDMA } from "./util.js";
import { S } from "./estado.js";
import { toast } from "./alertas.js";
import { can } from "./permisos.js";
import { hmac, maestra, toB64, b64 } from "./cripto.js";

const DOMINIO = ".segunal@gmail.com";
const limpio = (t) => String(t || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^A-Za-z0-9 ]+/g, " ").trim();
const azar = (n) => crypto.getRandomValues(new Uint32Array(1))[0] % n;

/** araelretiro.segunal@gmail.com: nombre del puesto sin espacios ni tildes + «.segunal». Gmail admite 30 letras como máximo. */
export function correoDePuesto(puesto, existentes = []) {
  const base = limpio(puesto).toLowerCase().replace(/ /g, "").slice(0, 21) || "puesto";
  let correo = base + DOMINIO, n = 1;
  const usados = new Set(existentes.map((x) => x.toLowerCase()));
  while (usados.has(correo)) { n++; correo = base.slice(0, 21 - String(n).length) + n + DOMINIO; }
  return correo;
}

/** Nombre del puesto en mayúscula inicial + 4 números al azar + uno de * + / (ej. AraElRetiro4821*). */
export function passwordDePuesto(puesto) {
  let nombre = limpio(puesto).split(/\s+/).map((w) => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase()).join("").slice(0, 14);
  if (nombre.length < 4) nombre += "Seg";
  const numeros = String(1000 + azar(9000));
  return nombre + numeros + "*+/"[azar(3)];
}

/* Las contraseñas de los correos NO se guardan en claro en Firebase: se cifran (AES-GCM) con una llave derivada de la clave maestra.
   Solo se pueden ver en un navegador que tenga la clave maestra puesta. */
const claveAes = async () => crypto.subtle.importKey("raw", await hmac(maestra(), new TextEncoder().encode("correos-v1")), "AES-GCM", false, ["encrypt", "decrypt"]);

export async function cifrar(texto) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, await claveAes(), new TextEncoder().encode(texto)));
  return `enc1:${toB64(iv)}:${toB64(ct)}`;
}

export async function descifrar(valor) {
  if (!String(valor).startsWith("enc1:")) return valor;   // registros anteriores, sin cifrar
  const [, iv, ct] = valor.split(":");
  try { return new TextDecoder().decode(await crypto.subtle.decrypt({ name: "AES-GCM", iv: b64(iv) }, await claveAes(), b64(ct))); }
  catch { throw new Error("No se pudo descifrar: revisa que la clave maestra sea la correcta."); }
}

export async function crearCorreoPuesto(a, actaId) {
  const correo = correoDePuesto(a.puesto, S.correos.map((c) => c.correo));
  const password = passwordDePuesto(a.puesto);
  await addDoc(collection(db, "correos"), { puesto: a.puesto, agencia: a.agencia || "", correo, password: await cifrar(password), actaId: actaId || "", creada: false,
    creadoEn: serverTimestamp(), creadoPor: auth.currentUser?.email || "" });
  return { correo, password };
}

const verClave = new Map();   // id → contraseña ya descifrada (solo en memoria)

export function renderCorreo() {
  if (!$("filasCorreo")) return;
  $("filasCorreo").innerHTML = S.correos.map((c) => {
    const ver = verClave.has(c.id);
    return `<tr><td><b>${esc(c.puesto)}</b>${c.agencia ? `<br><span class="mut" style="font-size:12px">${esc(c.agencia)}</span>` : ""}</td>
      <td>${esc(c.correo)} <button class="s" data-c="cp-correo" data-i="${esc(c.id)}">Copiar</button></td>
      <td><code>${ver ? esc(verClave.get(c.id)) : "••••••••••"}</code> <button class="s" data-c="ver" data-i="${esc(c.id)}">${ver ? "Ocultar" : "Ver"}</button> <button class="s" data-c="cp-pass" data-i="${esc(c.id)}">Copiar</button></td>
      <td><label class="sw" style="margin:0"><input type="checkbox" data-c="creada" data-i="${esc(c.id)}" ${c.creada ? "checked" : ""}><span></span></label></td>
      <td>${esc(fechaDMA((c.creadoEn?.toDate?.() || new Date()).toISOString().slice(0, 10)))}</td>
      <td><button class="s" data-c="del" data-i="${esc(c.id)}">Eliminar</button></td></tr>`;
  }).join("");
  $("vacioCorreo").hidden = S.correos.length > 0;
}

$("filasCorreo")?.addEventListener("click", async (ev) => {
  const b = ev.target.closest("button[data-c]"); if (!b) return;
  const c = S.correos.find((x) => x.id === b.dataset.i); if (!c) return;
  try {
    if (b.dataset.c === "ver") { if (verClave.has(c.id)) verClave.delete(c.id); else verClave.set(c.id, await descifrar(c.password)); renderCorreo(); }
    else if (b.dataset.c === "cp-correo") { await navigator.clipboard.writeText(c.correo); toast("Correo copiado.", "correo"); }
    else if (b.dataset.c === "cp-pass") { await navigator.clipboard.writeText(await descifrar(c.password)); toast("Contraseña copiada.", "correo"); }
    else if (b.dataset.c === "del" && confirm(`¿Eliminar el correo de ${c.puesto}?\nNo borra la cuenta de Gmail, solo este registro.`)) await deleteDoc(doc(db, "correos", c.id));
  } catch (e) { alert("No se pudo completar: " + e.message); }
});

$("filasCorreo")?.addEventListener("change", async (ev) => {
  const cb = ev.target.closest("input[data-c='creada']"); if (!cb) return;
  try { await updateDoc(doc(db, "correos", cb.dataset.i), { creada: cb.checked }); }
  catch (e) { alert("No se pudo guardar: " + e.message); cb.checked = !cb.checked; }
});

export const puedeCorreo = () => can("registrarEquipos");
