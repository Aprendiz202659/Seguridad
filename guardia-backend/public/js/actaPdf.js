/* Acta en PDF y correo */
import { S } from "./estado.js";
import { fechaDMA, hoyISO } from "./util.js";
import { toast } from "./alertas.js";

/* ---------- Actas de entrega ---------- */
export const TEXTO_ACTA = [
  "La empresa está haciendo entrega de un equipo celular con el objetivo de permitir la comunicación interna y externa entre el personal de la compañía, bajo las siguientes condiciones:",
  "El equipo es entregado en condición de préstamo ya que el mismo será de SEGURIDAD NACIONAL LTDA. y es la empresa quien decide quién y hasta cuándo será usado este equipo. La responsabilidad del equipo será totalmente del empleado que lo use, por lo que ante pérdida o daño el empleado deberá de manera inmediata reponerlo en las mismas condiciones.",
  "El uso de este equipo es de manera exclusiva para realizar y recibir llamadas que sean de uso corporativo. Para su conservación debe usarlo con estuche protector.",
  "La empresa reconocerá mensualmente el 100% del valor del cargo fijo mensual y los valores adicionales que excedan el costo fijo mensual serán cubiertos por el empleado y/o la persona a cargo de la línea."
];

/* Mismo diseño que el acta original (hoja de Excel): tabla superior, recuadro con el texto y bloque de responsable. Medidas en mm. */
export function dibujarActa(p, a) {
  const L = 17.8, R = 190.5, T0 = 69.1, C1 = 82.8, C2 = 101.6, C3 = 145.0;
  const Y = [55.1, 60.7, 66.3, 71.6, 77.0, 82.6, 87.9, 93.5, 99.1];
  const FINO = 0.2, GRUESO = 0.7;
  const celda = (x1, y1, x2, y2, texto, o = {}) => {
    p.setLineWidth(FINO); p.rect(x1, y1, x2 - x1, y2 - y1);
    if (!texto) return;
    p.setFont("helvetica", o.b ? "bold" : "normal"); p.setFontSize(10.5);
    if (o.izq) p.text(String(texto), x1 + 1.2, y2 - 1.6); else p.text(String(texto), (x1 + x2) / 2, y2 - 1.6, { align: "center" });
  };
  p.setFont("helvetica", "bold"); p.setFontSize(15);
  p.text("ACTA DE ENTREGA DE  TELEFONOS CELULARES.", 103.4, 38.5, { align: "center" });
  p.setFontSize(10.5);
  ["FECHA DE ENTREGA TIC", "FECHA DE ENTREGA EQP", "EQUIPO ENTREGADO", "EQUIPO NUEVO", "PUESTO NUEVO", "IMEI", "SIM", "PLAN ASIGNADO"]
    .forEach((t, i) => p.text(t, 18.5, Y[i + 1] - 1.6));
  celda(T0, Y[0], R, Y[1], fechaDMA(a.fechaTic));
  celda(T0, Y[1], R, Y[2], "");
  celda(T0, Y[2], R, Y[3], a.equipo);
  celda(T0, Y[3], C2, Y[4], a.condicion === "nuevo" ? "X" : "", { b: true });
  celda(C2, Y[3], C3, Y[4], "EQUIPO USADO", { b: true, izq: true });
  celda(C3, Y[3], R, Y[4], a.condicion === "usado" ? "X" : "", { b: true });
  celda(T0, Y[4], C2, Y[5], a.tipo === "puesto_nuevo" ? "X" : "", { b: true });
  celda(C2, Y[4], C3, Y[5], "REPOSICION EQUIPO", { b: true, izq: true });
  celda(C3, Y[4], R, Y[5], a.tipo === "reposicion" ? "X" : "", { b: true });
  celda(T0, Y[5], R, Y[6], [a.imei1, a.imei2].filter(Boolean).join(" - "));
  celda(T0, Y[6], C1, Y[7], a.sim === "si" ? "SI: X" : "SI:", { b: true, izq: true });
  celda(C1, Y[6], C2, Y[7], a.sim === "no" ? "NO: X" : "NO:", { b: true, izq: true });
  celda(C2, Y[6], C3, Y[7], "NUMERO LINEA", { b: true, izq: true });
  celda(C3, Y[6], R, Y[7], a.linea);
  celda(T0, Y[7], R, Y[8], a.plan);
  p.setLineWidth(GRUESO); p.rect(T0, Y[0], R - T0, Y[8] - Y[0]);

  // recuadro grande con el texto
  p.setLineWidth(GRUESO); p.rect(L, 110.0, R - L, 113.0);
  p.setFont("helvetica", "normal"); p.setFontSize(10);
  let y = 137.5;
  TEXTO_ACTA.forEach((par) => p.splitTextToSize(par, R - L - 3).forEach((ln) => { p.text(ln, L + 1.2, y); y += 5.2; }));
  // accesorios
  p.setLineWidth(GRUESO); p.rect(L, 223.0, R - L, 8.9);
  if (a.accesorios) p.text("SE ENTREGA " + a.accesorios.toUpperCase(), (L + R) / 2, 228.7, { align: "center" });
  // responsable, cédula y puesto
  p.setLineWidth(GRUESO); p.rect(L, 231.9, T0 - L, 22.6);
  p.setFont("helvetica", "bold"); p.setFontSize(10.5);
  p.text("RESPONSABLE:", L + 0.8, 236.0); p.text("CEDULA:", L + 0.8, 241.7); p.text("PUESTO ASIGNADO:", L + 0.8, 252.6);
  celda(T0, 231.9, R, 237.5, a.responsable || "");
  celda(T0, 237.5, R, 243.1, a.cedula || "");
  p.setLineWidth(GRUESO); p.rect(T0, 243.1, R - T0, 11.4);
  p.setFont("helvetica", "normal"); p.text(a.puesto || "", (T0 + R) / 2, 250.3, { align: "center" });
}

/* Una acta por página. Si son varias, salen todas en UN solo PDF. */
/** Nombre de toda acta: ACTA CELULAR - PUESTO - CIUDAD (todo en mayúscula). La ciudad es la «agencia». */
export const tituloActa = (a) => ["ACTA CELULAR", a.puesto, a.agencia].map((t) => String(t || "").trim()).filter(Boolean).join(" - ").toUpperCase().replace(/[\\/:*?"<>|]+/g, " ").replace(/\s+/g, " ");
const nombreActa = (a) => `${tituloActa(a)}.pdf`;
const nuevoPdf = () => new window.jspdf.jsPDF({ unit: "mm", format: "letter" });

/**
 * Guarda un PDF preguntando dónde (ventana «Guardar como» de Chrome/Edge). Si el navegador no la tiene,
 * o el permiso del clic ya venció, se descarga a la carpeta de descargas como siempre.
 */
async function guardarComo(p, nombre) {
  if (window.showSaveFilePicker) {
    try {
      const h = await window.showSaveFilePicker({ suggestedName: nombre, types: [{ description: "PDF", accept: { "application/pdf": [".pdf"] } }] });
      const w = await h.createWritable(); await w.write(p.output("blob")); await w.close();
      return true;
    } catch (e) { if (e.name === "AbortError") return false; }
  }
  p.save(nombre); return true;
}

/** Un solo PDF con una acta por página. */
export async function generarActasPDF(lista) {
  const p = nuevoPdf();
  lista.forEach((a, i) => { if (i) p.addPage(); dibujarActa(p, a); });
  const nombre = lista.length === 1 ? nombreActa(lista[0]) : `ACTAS CELULAR - ${lista.length} PUESTOS - ${hoyISO()}.pdf`;
  p.setProperties({ title: nombre.replace(/\.pdf$/, "") });
  return guardarComo(p, nombre);
}

export const generarActaPDF = (a) => generarActasPDF([a]);

/** Un PDF por cada acta: se elige UNA carpeta y ahí quedan todos. Sin esa ventana, se descargan uno tras otro. */
export async function generarActasSeparadas(lista) {
  if (window.showDirectoryPicker) {
    try {
      const dir = await window.showDirectoryPicker({ mode: "readwrite" });
      for (const a of lista) {
        const p = nuevoPdf(); dibujarActa(p, a); p.setProperties({ title: tituloActa(a) });
        const w = await (await dir.getFileHandle(nombreActa(a), { create: true })).createWritable();
        await w.write(p.output("blob")); await w.close();
      }
      toast(`${lista.length} acta(s) guardadas en la carpeta elegida.`, "actas");
      return;
    } catch (e) { if (e.name === "AbortError") return; }
  }
  lista.forEach((a, i) => setTimeout(() => { const p = nuevoPdf(); dibujarActa(p, a); p.save(nombreActa(a)); }, i * 500));
}

/**
 * Correo para Outlook (el programa de correo predeterminado del computador) SOLO con la lista de puestos agregados.
 * No lleva adjuntos: se abre el borrador con destinatario, asunto y texto, y solo falta pulsar Enviar.
 */
export function correoActas(lista) {
  if (!lista.length) return;
  const uno = lista.length === 1;
  const asunto = uno ? `Equipo celular registrado – ${lista[0].puesto}` : `Equipos celulares registrados – ${lista.length} puestos`;
  const filas = lista.map((a, i) => `${i + 1}. ${[a.puesto, a.agencia].filter(Boolean).join(" - ").toUpperCase()}`).join("\r\n");
  const cuerpo = `Buen día,\r\n\r\nSe ${uno ? "agregó el siguiente puesto" : "agregaron los siguientes puestos"}:\r\n\r\n${filas}\r\n\r\nGracias.`;
  location.href = `mailto:${encodeURIComponent(S.correoSoporte || "")}?subject=${encodeURIComponent(asunto)}&body=${encodeURIComponent(cuerpo)}`;
  toast(`Se abrió el correo con ${lista.length} puesto(s). Revisa y pulsa Enviar.`, "actas");
}

export const correoActa = (a) => correoActas([a]);
