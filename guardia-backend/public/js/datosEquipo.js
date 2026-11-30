/* Editar proyecto, marca, agencia, plan y renovación de un equipo */
import { $ } from "./util.js";
import { S } from "./estado.js";
import { db, doc, updateDoc } from "./firebase.js";
import { can } from "./permisos.js";

let imeiActual = null;

export function abrirDatos(imei) {
  if (!can("registrarEquipos") && !can("confirmarActas")) return alert("No tienes permiso para editar los datos del equipo.");
  const e = S.equipos.find((x) => x.imei === imei); if (!e) return;
  imeiActual = imei;
  $("datosTit").textContent = `Datos del equipo · ${e.puesto || imei}`;
  $("dProyecto").value = e.proyecto || ""; $("dMarca").value = e.marcaCliente || ""; $("dAgencia").value = e.agencia || "";
  $("dPlan").value = e.plan || ""; $("dRenov").value = e.diaRenovacion || ""; $("datosErr").textContent = "";
  $("dlgDatos").showModal();
}

$("datosOk").onclick = async () => {
  const dia = $("dRenov").value ? parseInt($("dRenov").value, 10) : "";
  if (dia !== "" && (dia < 1 || dia > 31)) { $("datosErr").textContent = "El día de renovación debe estar entre 1 y 31."; return; }
  try {
    await updateDoc(doc(db, "dispositivos", imeiActual), {
      proyecto: $("dProyecto").value.trim(), marcaCliente: $("dMarca").value.trim(), agencia: $("dAgencia").value.trim(),
      plan: $("dPlan").value.trim(), diaRenovacion: dia
    });
    $("dlgDatos").close();
  } catch (e) { $("datosErr").textContent = "No se pudo guardar: " + e.message; }
};
