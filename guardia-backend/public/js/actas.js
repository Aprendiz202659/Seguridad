/* Actas de entrega (formulario y lista) */
import { APPS_POR_DEFECTO, DOMINIO_EQUIPOS, firebaseConfig } from "./config.js";
import { auth, db, Timestamp, addDoc, collection, createUserWithEmailAndPassword, deleteDoc, doc, getAuth, getDoc, initializeApp, serverTimestamp, setDoc, signOut, updateDoc } from "./firebase.js";
import { $, esc, fechaDMA, hoyISO } from "./util.js";
import { S } from "./estado.js";
import { toast } from "./alertas.js";
import { can, esSuper } from "./permisos.js";
import { correoActa, correoActas, generarActaPDF, generarActasSeparadas } from "./actaPdf.js";
import { claveEquipo, passwordEquipo, toB64 } from "./cripto.js";
import { mostrarDialogoQR } from "./qr.js";
import { crearCorreoPuesto } from "./correo.js";

$("btnLimpiar").onclick = () => {
  $("formActa").reset(); $("aFechaTic").value = hoyISO(); $("aAcc").value = "Vidrio templado y estuche"; $("regErr").textContent = "";
};

$("formActa").onsubmit = async (ev) => {
  ev.preventDefault(); $("regErr").textContent = "";
  const a = {
    fechaTic: $("aFechaTic").value, equipo: $("aEquipo").value.trim(),
    condicion: $("aEstado").value, tipo: $("aTipo").value, imei1: $("aImei1").value.trim(), imei2: $("aImei2").value.trim(),
    sim: $("aSim").value, linea: $("aLinea").value.trim(), plan: $("aPlan").value.trim(),
    responsable: $("aResp").value.trim(), cedula: $("aCedula").value.trim(), puesto: $("aPuesto").value.trim(), accesorios: $("aAcc").value.trim(),
    proyecto: $("aProyecto").value.trim(), marcaCliente: $("aMarca").value.trim(), agencia: $("aAgencia").value.trim(),
    diaRenovacion: $("aRenov").value ? parseInt($("aRenov").value, 10) : ""
  };
  try {
    if (a.diaRenovacion !== "" && (a.diaRenovacion < 1 || a.diaRenovacion > 31)) throw new Error("El día de renovación debe estar entre 1 y 31.");
    if (!/^[0-9]{15}$/.test(a.imei1)) throw new Error("El IMEI 1 debe tener 15 dígitos.");
    if (a.imei2 && !/^[0-9]{15}$/.test(a.imei2)) throw new Error("El IMEI 2 debe tener 15 dígitos (o déjalo vacío).");
    if ((await getDoc(doc(db, "dispositivos", a.imei1))).exists()) throw new Error("Ese IMEI ya está registrado como equipo. Si es una reposición, elimina antes el equipo anterior.");
    const ref = await addDoc(collection(db, "actas"), { ...a, estado: "pendiente", creadoEn: serverTimestamp(), creadoPor: auth.currentUser?.email || "", creadoPorNombre: S.yo?.nombre || "" });
    S.actaReciente = { id: ref.id, ...a };
    S.actasSesion.push(S.actaReciente);
    generarActaPDF(S.actaReciente);
    let msgCorreo = "";
    if (a.tipo === "puesto_nuevo") {
      try { const c = await crearCorreoPuesto(a, ref.id); msgCorreo = ` Correo del puesto: ${c.correo} (ver pestaña Correo).`; }
      catch (e) { msgCorreo = " No se pudo crear el correo del puesto: " + e.message; }
    }
    $("actaOkTxt").textContent = `El acta de ${a.puesto} se generó y se descargó. Llevas ${S.actasSesion.length} acta(s) en esta tanda.${msgCorreo}`;
    $("dlgActaOk").showModal();
    $("btnLimpiar").click();
  } catch (e) { $("regErr").textContent = e.message; }
};

$("actaDesc").onclick = () => S.actasSesion.length && descargar(S.actasSesion);

$("actaMail").onclick = () => S.actasSesion.length && correoActas(S.actasSesion);

$("actaFin").onclick = () => { S.actasSesion = []; $("dlgActaOk").close(); };

export const seleccionadas = () => S.actas.filter((a) => S.seleccion.has(a.id));

$("filasActas").addEventListener("change", (ev) => {
  const c = ev.target.closest(".selAct"); if (!c) return;
  if (c.checked) S.seleccion.add(c.dataset.i); else S.seleccion.delete(c.dataset.i);
  $("selCont").textContent = S.seleccion.size ? `${S.seleccion.size} seleccionada(s)` : "";
});

$("selTodas").onchange = (ev) => { S.actas.forEach((a) => ev.target.checked ? S.seleccion.add(a.id) : S.seleccion.delete(a.id)); renderActas(); };

/* Un solo botón: pregunta dónde guardar. Una acta → «Guardar como»; varias → se elige la carpeta y cada una queda en su PDF. */
const descargar = (l) => l.length === 1 ? generarActaPDF(l[0]) : generarActasSeparadas(l);
$("btnPdfSel").onclick = () => { const l = seleccionadas(); if (!l.length) return alert("Marca al menos un acta."); descargar(l); };

$("btnMailSel").onclick = () => { const l = seleccionadas(); if (!l.length) return alert("Marca al menos un acta."); correoActas(l); };

const puedeEliminar = () => can("registrarEquipos") || can("confirmarActas");

$("btnDelSel").onclick = async () => {
  const l = seleccionadas(); if (!l.length) return alert("Marca al menos un acta.");
  if (!puedeEliminar()) return alert("No tienes permiso para eliminar actas.");
  if (!confirm(`¿Eliminar ${l.length} acta(s)? Esta acción no se puede deshacer.\n\nLos equipos ya vinculados NO se borran.`)) return;
  let fallos = 0;
  for (const a of l) {
    try { await deleteDoc(doc(db, "actas", a.id)); S.seleccion.delete(a.id); S.actasSesion = S.actasSesion.filter((x) => x.id !== a.id); }
    catch { fallos++; }
  }
  if (fallos) alert(`No se pudieron eliminar ${fallos} acta(s) (permisos).`); else toast(`${l.length} acta(s) eliminada(s).`, "actas");
  renderActas();
};

export function revisarActas() {
  const pend = S.actas.filter((a) => a.estado !== "confirmada");
  $("cntActas").textContent = pend.length; $("cntActas").hidden = !pend.length;
  if (can("confirmarActas")) {
    if (S.actasVistas === null) { if (pend.length) toast(`${pend.length} acta(s) pendiente(s) de confirmación.`, "actas"); }
    else pend.forEach((a) => { if (!S.actasVistas.has(a.id)) toast(`Nueva acta pendiente: ${a.puesto} (IMEI ${a.imei1}).`, "actas"); });
  }
  S.actasVistas = new Set(pend.map((a) => a.id));
}

export function renderActas() {
  $("cardSoporte").hidden = !esSuper();
  if (!$("correoSoporte").value) $("correoSoporte").value = S.correoSoporte;
  $("filasActas").innerHTML = S.actas.map((a) => {
    const pend = a.estado !== "confirmada";
    return `<tr><td><input type="checkbox" class="selAct" data-i="${esc(a.id)}" ${S.seleccion.has(a.id) ? "checked" : ""} style="width:auto"></td><td>${esc(fechaDMA(a.fechaTic))}</td><td><b>${esc(a.puesto)}</b><br><span class="mut" style="font-size:12px">${esc([a.proyecto, a.marcaCliente, a.agencia].filter(Boolean).join(" · "))}</span></td><td>${esc(a.equipo)}</td>
      <td>${esc(a.imei1)}${a.imei2 ? "<br>" + esc(a.imei2) : ""}</td><td>${esc(a.linea)}</td><td>${esc(a.responsable)}</td>
      <td><span class="pill ${pend ? "pend" : "ok"}">${pend ? "Pendiente" : "Confirmada"}</span></td>
      <td><div class="acc"><button class="s" data-ac="pdf" data-i="${esc(a.id)}">Acta PDF</button><button class="s" data-ac="mail" data-i="${esc(a.id)}">Correo</button>
      ${pend && can("confirmarActas") ? `<button class="p" data-ac="ok" data-i="${esc(a.id)}">Confirmar y vincular</button>` : ""}${puedeEliminar() ? `<button class="s" data-ac="del" data-i="${esc(a.id)}">Eliminar</button>` : ""}</div></td></tr>`;
  }).join("");
  $("vacioActas").hidden = S.actas.length > 0;
  $("selCont").textContent = S.seleccion.size ? `${S.seleccion.size} seleccionada(s)` : "";
}

$("btnGuardarSoporte").onclick = async () => {
  const v = $("correoSoporte").value.trim();
  try { await setDoc(doc(db, "config", "general"), { correoSoporte: v }, { merge: true }); S.correoSoporte = v; alert("Correo de soporte guardado."); }
  catch (e) { alert("No se pudo guardar: " + e.message); }
};

export async function confirmarActa(a) {
  const imei = a.imei1;
  const clave = await claveEquipo(imei);   // pide la clave maestra (da error si falta)
  if ((await getDoc(doc(db, "dispositivos", imei))).exists()) throw new Error("Ese IMEI ya está registrado como equipo.");
  if (!confirm(`¿Confirmar el acta de ${a.puesto} y vincular el equipo ${imei}?`)) return;
  const secAuth = getAuth(initializeApp(firebaseConfig, "sec" + Date.now()));
  const password = await passwordEquipo(imei), email = `${imei}@${DOMINIO_EQUIPOS}`;
  const cred = await createUserWithEmailAndPassword(secAuth, email, password);
  const uid = cred.user.uid;
  await signOut(secAuth);
  await setDoc(doc(db, "dispositivos", imei), {
    puesto: a.puesto, linea: a.linea, modelo: a.equipo, plan: a.plan || "", diaRenovacion: a.diaRenovacion || "", proyecto: a.proyecto || "", marcaCliente: a.marcaCliente || "", agencia: a.agencia || "", responsable: a.responsable, imei2: a.imei2 || "",
    fechaEntrega: Timestamp.fromDate(new Date((a.fechaEquipo || a.fechaTic || hoyISO()) + "T12:00:00")),
    appsBloqueadas: APPS_POR_DEFECTO, uid, creadoEn: serverTimestamp(), actaId: a.id
  });
  await updateDoc(doc(db, "actas", a.id), { estado: "confirmada", confirmadaEn: serverTimestamp(), confirmadaPor: auth.currentUser?.email || "" });
  mostrarDialogoQR(JSON.stringify({ imei, email, password, claveEquipo: toB64(clave) }), "Equipo vinculado: " + a.puesto);
}

$("filasActas").onclick = async (ev) => {
  const b = ev.target.closest("[data-ac]"); if (!b) return;
  const a = S.actas.find((x) => x.id === b.dataset.i); if (!a) return;
  try {
    if (b.dataset.ac === "pdf") generarActaPDF(a);
    else if (b.dataset.ac === "mail") correoActa(a);
    else if (b.dataset.ac === "del") { if (confirm("¿Eliminar esta acta?")) { await deleteDoc(doc(db, "actas", a.id)); S.seleccion.delete(a.id); } }
    else if (b.dataset.ac === "ok") await confirmarActa(a);
  } catch (e) { alert("No se pudo completar: " + (e.code === "auth/email-already-in-use" ? "ese IMEI ya tiene un usuario en Authentication; bórralo en la consola." : e.message)); }
};
