/* Cierra la sesión sola si nadie toca el panel durante un rato */
import { auth, signOut } from "./firebase.js";
import { $ } from "./util.js";
import { olvidarLlave } from "./claveMaestra.js";

const MINUTOS = 30;
let ultimo = Date.now();
["mousemove", "keydown", "click", "touchstart", "scroll"].forEach((e) => document.addEventListener(e, () => { ultimo = Date.now(); }, { passive: true }));

setInterval(async () => {
  if (!auth.currentUser || Date.now() - ultimo < MINUTOS * 60000) return;
  olvidarLlave();
  try { await signOut(auth); $("loginErr").textContent = "La sesión se cerró por inactividad."; } catch {}
}, 30000);
