/* Sesión e inicio de sesión */
import { renderCorreo } from "./correo.js";
import { olvidarLlave } from "./claveMaestra.js";
import { auth, db, collection, doc, getDoc, onAuthStateChanged, onSnapshot, signInWithEmailAndPassword, signOut } from "./firebase.js";
import { $ } from "./util.js";
import { S } from "./estado.js";
import { ir, render } from "./navegacion.js";
import { aplicarPermisosUI, can } from "./permisos.js";
import { renderUsuarios } from "./usuarios.js";
import { renderActas, revisarActas } from "./actas.js";

/* ---------- Sesión ---------- */
onAuthStateChanged(auth, async (user) => {
  if (!user) { $("login").hidden = false; $("app").hidden = true; if (S.unsub) S.unsub(); if (S.unsubUsuarios) S.unsubUsuarios(); if (S.unsubActas) S.unsubActas(); return; }
  const snapAdm = await getDoc(doc(db, "admins", user.uid));
  if (!snapAdm.exists() || snapAdm.data().activo === false) {
    $("loginErr").textContent = snapAdm.exists() ? "Cuenta desactivada. Habla con el administrador." : "Esta cuenta no es de administrador.";
    await signOut(auth); return;
  }
  S.yo = { uid: user.uid, ...snapAdm.data() };
  aplicarPermisosUI();
  $("login").hidden = true; $("app").hidden = false;
  const visible = S.yo.usuario || S.yo.nombre || "Administrador";
  $("userNombre").textContent = visible; $("correo").textContent = S.yo.cargo || user.email || ""; $("avatar").textContent = visible[0].toUpperCase();
  $("aFechaTic").value = new Date().toISOString().slice(0, 10); $("aAcc").value = "Vidrio templado y estuche";
  ir("inicio");
  S.unsub = onSnapshot(collection(db, "dispositivos"), (snap) => {
    S.equipos = snap.docs.map((d) => ({ imei: d.id, ...d.data() }));
    S.datosListos = true;
    render();
  });
  if (can("gestionarUsuarios")) S.unsubUsuarios = onSnapshot(collection(db, "admins"), (snap) => {
    S.usuarios = snap.docs.map((d) => ({ uid: d.id, ...d.data() }));
    if (S.vista === "usuarios") renderUsuarios();
  });
  if (can("registrarEquipos") || can("confirmarActas")) S.unsubActas = onSnapshot(collection(db, "actas"), (snap) => {
    S.actas = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => (b.creadoEn?.toMillis?.() || 0) - (a.creadoEn?.toMillis?.() || 0));
    revisarActas();
    if (S.vista === "actas") renderActas();
  });
  if (can("registrarEquipos")) S.unsubCorreos = onSnapshot(collection(db, "correos"), (snap) => {
    S.correos = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => (b.creadoEn?.toMillis?.() || 0) - (a.creadoEn?.toMillis?.() || 0));
    if (S.vista === "correo") renderCorreo();
  });
  getDoc(doc(db, "config", "general")).then((c) => { if (c.exists()) S.correoSoporte = c.data().correoSoporte || ""; }).catch(() => {});
});

$("btnLogin").onclick = async () => {
  $("loginErr").textContent = "";
  try {
    let id = $("email").value.trim();
    if (!id.includes("@")) {   // entra con nombre de usuario: se busca su correo corporativo
      const m = await getDoc(doc(db, "usuarios", id.toLowerCase()));
      if (!m.exists()) throw new Error("no existe");
      id = m.data().correo;
    }
    await signInWithEmailAndPassword(auth, id, $("pass").value);
  } catch { $("loginErr").textContent = "Usuario o contraseña incorrectos."; }
};

$("pass").addEventListener("keydown", (e) => { if (e.key === "Enter") $("btnLogin").click(); });

$("btnSalir").onclick = () => { olvidarLlave(); signOut(auth); };

/* Mostrar u ocultar la contraseña (ojo) */
$("btnOjo").onclick = () => {
  const ver = $("pass").type === "password";
  $("pass").type = ver ? "text" : "password";
  $("ojoUse").setAttribute("href", ver ? "#i-ojo" : "#i-ojo-off");
};
