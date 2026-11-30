/* Clave maestra */
import { $ } from "./util.js";
import { render } from "./navegacion.js";
import { b64 } from "./cripto.js";

/* ---------- Clave maestra: se recuerda solo mientras la pestaña siga abierta (sessionStorage) y se borra al salir o por inactividad ---------- */
export const LLAVE = "sn_clave_maestra";

export const llaveValida = (m) => { try { return b64(m.trim()).length === 32; } catch { return false; } };

export function refrescarLlave() {
  const ok = llaveValida($("maestra").value);
  $("maestra").hidden = ok; $("llaveOk").hidden = !ok; $("btnOlvidar").hidden = !ok;
}

try { localStorage.removeItem(LLAVE); } catch {}   // versiones anteriores la dejaban guardada para siempre
try { const g = sessionStorage.getItem(LLAVE); if (g && llaveValida(g)) $("maestra").value = g; } catch {}

$("maestra").addEventListener("input", () => {
  const m = $("maestra").value.trim();
  if (llaveValida(m)) { try { sessionStorage.setItem(LLAVE, m); } catch {} }
  refrescarLlave();
});

$("btnOlvidar").onclick = () => {
  try { sessionStorage.removeItem(LLAVE); } catch {}
  $("maestra").value = ""; refrescarLlave(); $("maestra").focus();
};

refrescarLlave();

setInterval(() => { if (!$("app").hidden) render(); }, 30000);

export function olvidarLlave() { try { sessionStorage.removeItem(LLAVE); } catch {} $("maestra").value = ""; refrescarLlave(); }
