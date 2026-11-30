/* Usuarios del panel */
import { firebaseConfig } from "./config.js";
import { auth, db, createUserWithEmailAndPassword, deleteDoc, doc, getAuth, getDoc, initializeApp, sendPasswordResetEmail, serverTimestamp, setDoc, signOut, updateDoc } from "./firebase.js";
import { $, esc } from "./util.js";
import { S } from "./estado.js";
import { PERMISOS, esSuperDe } from "./permisos.js";

/* ---------- Usuarios del panel ---------- */
export const VER = ["verEquipos", "verMapa", "verApps", "verConsumo", "verAlertas"];

export const TODOS = PERMISOS.map((p) => p[0]);

export const ROLES = {
  superadmin: ["Super administrador", TODOS],
  admin: ["Administrador", TODOS.filter((k) => k !== "gestionarUsuarios")],
  operador: ["Operador", [...VER, "editarApps", "ajustes"]],
  consulta: ["Solo consulta", VER],
  asistente: ["Asistente administrativa", ["verEquipos", "registrarEquipos"]],
  soporte: ["Soporte / TIC", [...VER, "editarApps", "ajustes", "desbloqueoTotal", "permisosCelular", "confirmarActas"]],
  personalizado: ["Personalizado", []]
};

let editandoUid = null;

export const marcarPermisos = (lista) => document.querySelectorAll("#uPermisos input").forEach((c) => c.checked = lista.includes(c.dataset.p));

export function abrirUsuario(uid) {
  editandoUid = uid; $("uErr").textContent = "";
  const u = uid ? S.usuarios.find((x) => x.uid === uid) : null;
  $("uTitulo").textContent = u ? `Editar usuario – ${u.nombre || u.correo || uid}` : "Crear usuario";
  $("uNombre").value = u?.nombre || ""; $("uCorreo").value = u?.correo || ""; $("uCorreo").disabled = !!u;
  $("uUsuario").value = u?.usuario || ""; $("uUsuario").disabled = !!u?.usuario; $("uCargo").value = u?.cargo || "";
  $("uClave").value = ""; $("uClaveBox").hidden = !!u;
  $("uRol").innerHTML = Object.entries(ROLES).map(([k, v]) => `<option value="${k}">${v[0]}</option>`).join("");
  $("uPermisos").innerHTML = PERMISOS.map(([k, t]) =>
    `<label style="display:flex;gap:8px;align-items:center;margin:6px 0;font-weight:400"><input type="checkbox" style="width:auto" data-p="${k}"> ${esc(t)}</label>`).join("");
  const rol = u ? (u.rol || "superadmin") : "operador";
  $("uRol").value = ROLES[rol] ? rol : "personalizado";
  marcarPermisos(u ? (esSuperDe(u) ? TODOS : TODOS.filter((k) => u.permisos?.[k] === true)) : ROLES.operador[1]);
  $("dlgUsuario").showModal();
}

$("uRol").onchange = () => { if ($("uRol").value !== "personalizado") marcarPermisos(ROLES[$("uRol").value][1]); };

$("uPermisos").onchange = () => { $("uRol").value = "personalizado"; };

$("uCancelar").onclick = () => $("dlgUsuario").close();

$("btnNuevoUsuario").onclick = () => abrirUsuario(null);

export const reUsuario = /^[a-z0-9._-]{3,30}$/;

export const reCorreo = /^[^@ ]+@[^@ ]+[.][^@ ]+$/;

$("uGuardar").onclick = async () => {
  $("uErr").textContent = "";
  const nombre = $("uNombre").value.trim(), usuario = $("uUsuario").value.trim().toLowerCase();
  const correo = $("uCorreo").value.trim().toLowerCase(), clave = $("uClave").value, rol = $("uRol").value, cargo = $("uCargo").value.trim();
  const permisos = Object.fromEntries(TODOS.map((k) => [k, !!document.querySelector(`#uPermisos input[data-p="${k}"]`).checked]));
  try {
    if (!nombre) throw new Error("Escribe el nombre.");
    if (!cargo) throw new Error("Escribe el cargo que tiene en la empresa.");
    if (usuario && !reUsuario.test(usuario)) throw new Error("El usuario solo puede tener letras minúsculas, números, punto, guion o guion bajo (3 a 30 caracteres).");
    if (editandoUid) {
      const u = S.usuarios.find((x) => x.uid === editandoUid);
      if (editandoUid === S.yo.uid && !permisos.gestionarUsuarios) throw new Error("No te quites a ti mismo el permiso de gestionar usuarios.");
      const cambios = { nombre, cargo, rol, permisos };
      if (!u?.correo && editandoUid === S.yo.uid) cambios.correo = auth.currentUser.email;
      if (usuario && !u?.usuario) {
        if ((await getDoc(doc(db, "usuarios", usuario))).exists()) throw new Error("Ese nombre de usuario ya existe.");
        await setDoc(doc(db, "usuarios", usuario), { correo: u?.correo || cambios.correo || "", uid: editandoUid });
        cambios.usuario = usuario;
      }
      await updateDoc(doc(db, "admins", editandoUid), cambios);
    } else {
      if (!usuario) throw new Error("Escribe el nombre de usuario.");
      if (!reCorreo.test(correo)) throw new Error("Correo no válido.");
      if (clave.length < 6) throw new Error("La contraseña debe tener al menos 6 caracteres.");
      if ((await getDoc(doc(db, "usuarios", usuario))).exists()) throw new Error("Ese nombre de usuario ya existe.");
      const secAuth = getAuth(initializeApp(firebaseConfig, "usr" + Date.now()));
      const cred = await createUserWithEmailAndPassword(secAuth, correo, clave);
      await signOut(secAuth);
      await setDoc(doc(db, "admins", cred.user.uid), { nombre, cargo, usuario, correo, rol, permisos, activo: true, creadoEn: serverTimestamp(), creadoPor: auth.currentUser?.email || "" });
      await setDoc(doc(db, "usuarios", usuario), { correo, uid: cred.user.uid });
    }
    $("dlgUsuario").close();
  } catch (e) {
    $("uErr").textContent = e.code === "auth/email-already-in-use"
      ? "Ese correo ya tiene una cuenta. Si era de un usuario eliminado, bórrala antes en Authentication." : e.message;
  }
};

export function renderUsuarios() {
  $("filasUsuarios").innerHTML = S.usuarios.map((u) => {
    const yoMismo = u.uid === S.yo?.uid, n = esSuperDe(u) ? TODOS.length : TODOS.filter((k) => u.permisos?.[k] === true).length;
    const rolTxt = (ROLES[u.rol || "superadmin"] || ROLES.personalizado)[0], off = u.activo === false;
    return `<tr><td><b>${esc(u.nombre || "—")}</b>${yoMismo ? ' <span class="mut">(tú)</span>' : ""}</td><td>${esc(u.usuario || "—")}</td><td>${esc(u.correo || "—")}</td><td>${esc(u.cargo || rolTxt)}</td>
      <td><span class="pill ${off ? "mal" : "ok"}">${off ? "Desactivado" : "Activo"}</span></td><td>${n} de ${TODOS.length}</td>
      <td><div class="acc"><button class="s" data-u="editar" data-i="${esc(u.uid)}">Permisos</button>
      <button class="s" data-u="activo" data-i="${esc(u.uid)}" ${yoMismo ? "disabled" : ""}>${off ? "Activar" : "Desactivar"}</button>
      <button class="s" data-u="clave" data-i="${esc(u.uid)}" ${u.correo ? "" : "disabled"}>Restablecer clave</button>
      <button class="s" data-u="borrar" data-i="${esc(u.uid)}" ${yoMismo ? "disabled" : ""}>Eliminar</button></div></td></tr>`;
  }).join("");
}

$("filasUsuarios").onclick = async (ev) => {
  const b = ev.target.closest("[data-u]"); if (!b) return;
  const u = S.usuarios.find((x) => x.uid === b.dataset.i); if (!u) return;
  try {
    if (b.dataset.u === "editar") abrirUsuario(u.uid);
    else if (b.dataset.u === "activo") await updateDoc(doc(db, "admins", u.uid), { activo: u.activo === false });
    else if (b.dataset.u === "clave") { await sendPasswordResetEmail(auth, u.correo); alert(`Se envió a ${u.correo} un enlace para crear una contraseña nueva.`); }
    else if (b.dataset.u === "borrar" && confirm(`¿Eliminar a ${u.nombre || u.correo}? Perderá el acceso al panel.`)) {
      if (u.usuario) await deleteDoc(doc(db, "usuarios", u.usuario));
      await deleteDoc(doc(db, "admins", u.uid));
    }
  } catch (e) { alert("No se pudo completar: " + e.message); }
};
