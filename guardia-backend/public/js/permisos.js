/* Permisos del usuario del panel */
import { $ } from "./util.js";
import { S } from "./estado.js";

/* ---------- Permisos del usuario que entró al panel ---------- */
export const PERMISOS = [
  ["verEquipos", "Ver equipos (inicio y lista)"], ["verMapa", "Ver el mapa"], ["verApps", "Ver aplicaciones"],
  ["verConsumo", "Ver consumo de datos"], ["verAlertas", "Ver alertas"],
  ["registrarEquipos", "Registrar equipos y generar actas"], ["editarApps", "Bloquear y permitir aplicaciones"],
  ["ajustes", "Habilitar los Ajustes del celular"], ["desbloqueoTotal", "Desbloqueo total del celular"],
  ["permisosCelular", "Permisos del celular (cámara, archivos, red…)"], ["confirmarActas", "Confirmar actas y vincular equipos"], ["gestionarUsuarios", "Gestionar usuarios"]
];

export const esSuperDe = (u) => !u.rol || u.rol === "superadmin";

export const esSuper = () => !!S.yo && esSuperDe(S.yo);

export const can = (p) => esSuper() || S.yo?.permisos?.[p] === true;

export function aplicarPermisosUI() {
  const necesita = { inicio: "verEquipos", equipos: "verEquipos", mapa: "verMapa", apps: "verApps", consumo: "verConsumo",
    alertas: "verAlertas", usuarios: "gestionarUsuarios", registrar: "registrarEquipos", informes: "verEquipos", correo: "registrarEquipos" };
  document.querySelectorAll("#menu a").forEach((a) => {
    const v = a.dataset.v;
    a.hidden = v === "control" ? !(can("ajustes") || can("desbloqueoTotal") || can("permisosCelular"))
      : v === "actas" ? !(can("registrarEquipos") || can("confirmarActas")) : !can(necesita[v]);
  });
  $("btnNuevo").hidden = !can("registrarEquipos");
  $("campana").hidden = !can("verAlertas");
}
