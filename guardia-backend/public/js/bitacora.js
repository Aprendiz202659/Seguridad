/* Bitácora en el servidor (solo se agrega; las reglas impiden editar o borrar) */
import { auth, db, addDoc, collection, serverTimestamp } from "./firebase.js";

export async function registrar(accion, imei, detalle = "") {
  try {
    await addDoc(collection(db, "bitacora"), {
      uid: auth.currentUser.uid, email: auth.currentUser.email || "",
      accion, imei: imei || "", detalle: String(detalle).slice(0, 200), en: serverTimestamp()
    });
  } catch (e) { console.warn("bitácora", e.message); }
}
