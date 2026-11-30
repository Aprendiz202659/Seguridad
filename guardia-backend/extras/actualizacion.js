/* Publicación de nuevas versiones de la app del celular (auto-actualización) */
import { db, doc, getDoc, setDoc, serverTimestamp } from "./firebase.js";
import { $ } from "./util.js";
import { S } from "./estado.js";
import { mostrarDialogoQR } from "./qr.js";
import { esSuper } from "./permisos.js";

let publicada = null, cargada = false;

export function renderApp() {
  $("cardApp").hidden = !esSuper();
  if (!esSuper()) return;
  if (!cargada) {
    cargada = true;
    getDoc(doc(db, "config", "app")).then((d) => { publicada = d.exists() ? d.data() : null; renderApp(); }).catch(() => {});
  }
  const n = S.equipos.length;
  const al = publicada ? S.equipos.filter((e) => (e.version?.code || 0) >= publicada.versionCode).length : 0;
  $("appVersionInfo").textContent = publicada
    ? `Versión publicada: ${publicada.versionName} (código ${publicada.versionCode}) · ${al} de ${n} equipos ya la tienen`
    : "Aún no se ha publicado ninguna versión.";
}

async function sha256(buf) {
  const h = await crypto.subtle.digest("SHA-256", buf);
  return [...new Uint8Array(h)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

$("btnPublicarApp").onclick = async () => {
  const code = parseInt($("appCode").value, 10), name = $("appName").value.trim();
  if (!code || !name) return alert("Escribe el versionCode y el nombre de la versión.");
  if (publicada && code <= publicada.versionCode && !confirm("Ese versionCode no es mayor al publicado: los celulares NO se actualizarán. ¿Publicar de todos modos?")) return;
  const archivo = `apk/seguridad-${code}.apk`;
  const btn = $("btnPublicarApp"); btn.disabled = true; btn.textContent = "Verificando APK…";
  try {
    const r = await fetch(archivo, { cache: "no-store" });
    const tipo = r.headers.get("content-type") || "";
    if (!r.ok || tipo.includes("text/html")) throw new Error(`No se encontró ${archivo} en Hosting. Cópialo a public/apk/ y ejecuta firebase deploy --only hosting.`);
    const buf = await r.arrayBuffer();
    const datos = { versionCode: code, versionName: name, url: `${location.origin}/${archivo}`, sha256: await sha256(buf), tamano: buf.byteLength, publicadoEn: serverTimestamp() };
    await setDoc(doc(db, "config", "app"), datos);
    publicada = datos; renderApp();
    alert(`Versión ${name} publicada. Los equipos la instalarán automáticamente en las próximas horas.`);
  } catch (e) { alert(e.message); }
  btn.disabled = false; btn.textContent = "Publicar versión";
};

/* QR de configuración de fábrica: el celular nuevo (pantalla de bienvenida, 6 toques) descarga la app y la deja como Device Owner, sin cable ni computador. */
const aB64Url = (hex) => btoa(String.fromCharCode(...hex.match(/../g).map((h) => parseInt(h, 16)))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

$("btnQrConfig").onclick = () => {
  if (!publicada) return alert("Primero publica una versión (copia el APK a public/apk/, haz deploy y pulsa Publicar versión).");
  const q = {
    "android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME": "com.seguridadnacional.seguridad/.AdminReceiver",
    "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION": publicada.url,
    "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_CHECKSUM": aB64Url(publicada.sha256),
    "android.app.extra.PROVISIONING_SKIP_ENCRYPTION": true,
    "android.app.extra.PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED": true,
  };
  const ssid = $("qrWifi").value.trim();
  if (ssid) {
    q["android.app.extra.PROVISIONING_WIFI_SSID"] = ssid;
    const pw = $("qrWifiPass").value;
    q["android.app.extra.PROVISIONING_WIFI_SECURITY_TYPE"] = pw ? "WPA" : "NONE";
    if (pw) q["android.app.extra.PROVISIONING_WIFI_PASSWORD"] = pw;
  }
  mostrarDialogoQR(JSON.stringify(q), "QR de configuración del celular (pantalla de bienvenida)", 340, "L");
};
