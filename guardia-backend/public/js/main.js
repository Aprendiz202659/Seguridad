/* Punto de entrada del panel */
import "./estado.js";
import "./config.js";
import "./firebase.js";
import "./util.js";
import "./sesion.js";
import "./estadoEquipos.js";
import "./navegacion.js";
import "./mapas.js";
import "./inicio.js";
import "./equipos.js";
import "./aplicaciones.js";
import "./alertas.js";
import "./consumo.js";
import "./permisos.js";
import "./control.js";
import "./usuarios.js";
import "./actaPdf.js";
import "./actas.js";
import "./grupos.js";
import "./datosEquipo.js";
import "./informes.js";
import "./correo.js";
import "./inactividad.js";
import "./cripto.js";
import "./qr.js";
import "./claveMaestra.js";

/* Botones «Cerrar» / «Cancelar» de los cuadros de diálogo (antes eran atributos onclick, que la política de seguridad no permite) */
document.addEventListener("click", (ev) => { const b = ev.target.closest("[data-cerrar]"); if (b) b.closest("dialog")?.close(); });
