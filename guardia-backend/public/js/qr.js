/* Códigos QR */
import { DOMINIO_EQUIPOS, firebaseConfig } from "./config.js";
import { $ } from "./util.js";
import { claveEquipo, passwordEquipo, toB64 } from "./cripto.js";
import { getAuth, initializeApp, signInWithEmailAndPassword, signOut } from "./firebase.js";

/* ---------- QR ---------- */
export function mostrarDialogoQR(datos, titulo, tam = 260, nivel = "M") {
  $("dlgEnrolTitulo").textContent = titulo; $("enrolDatos").textContent = datos; $("qr").innerHTML = "";
  new QRCode($("qr"), { text: datos, width: tam, height: tam, colorDark: "#000000", colorLight: "#ffffff", correctLevel: QRCode.CorrectLevel[nivel] });
  $("dlgEnrol").showModal();
}

$("dlgEnrol").addEventListener("close", () => { $("qr").innerHTML = ""; $("enrolDatos").textContent = ""; });

export async function mostrarQR(imei) {
  try {
    const clave = await claveEquipo(imei), password = await passwordEquipo(imei), email = `${imei}@${DOMINIO_EQUIPOS}`;
    const secAuth = getAuth(initializeApp(firebaseConfig, "sec" + Date.now()));
    try { await signInWithEmailAndPassword(secAuth, email, password); await signOut(secAuth); }
    catch { throw new Error("No se pudo generar el QR. Revisa que la clave maestra sea la correcta. Si el equipo se registró antes de que existiera este botón, bórralo (Firestore y Authentication) y regístralo otra vez."); }
    mostrarDialogoQR(JSON.stringify({ imei, email, password, claveEquipo: toB64(clave) }), "Sincronizar celular");
  } catch (e) { alert(e.message); }
}
