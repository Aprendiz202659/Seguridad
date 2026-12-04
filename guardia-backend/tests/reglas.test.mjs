// Pruebas de autenticación y permisos de firestore.rules. Se ejecutan contra el emulador (no tocan tu Firebase real).
//   cd guardia-backend/tests && npm install && cd .. && npx firebase emulators:exec --only firestore "node --test tests/reglas.test.mjs"
import { readFileSync } from "node:fs";
import { before, after, beforeEach, describe, it } from "node:test";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";

let env;
const SEMILLA = {
  "admins/super1":     { rol: "superadmin", activo: true },
  "admins/gestor1":    { rol: "admin", activo: true, permisos: { gestionarUsuarios: true } },
  "admins/lector1":    { rol: "admin", activo: true, permisos: {} },
  "admins/registra1":  { rol: "admin", activo: true, permisos: { registrarEquipos: true } },
  "admins/inactivo1":  { rol: "admin", activo: false, permisos: { registrarEquipos: true, gestionarUsuarios: true } },
  "usuarios/jperez":   { correo: "j@x.com", uid: "super1" },
  "usuarios/gestorx":  { correo: "g@x.com", uid: "gestor1" },
  "usuarios/lectorx":  { correo: "l@x.com", uid: "lector1" },
  "dispositivos/111":  { uid: "dev1", puesto: "Puesto 1", bateria: 50, appsBloqueadas: [] },
  "dispositivos/222":  { uid: "dev2", puesto: "Puesto 2", bateria: 60 },
  "config/app":        { versionCode: 1 },
  "config/general":    { correoSoporte: "a@b.co" },
  "actas/a1":          { puesto: "Puesto 1", cedula: "123" },
  "correos/c1":        { puesto: "Puesto 1", correo: "x.segunal@gmail.com", password: "enc1:xx" },
  "otra/x":            { a: 1 },
};

before(async () => {
  env = await initializeTestEnvironment({ projectId: "demo-seguridad", firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") } });
});
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (c) => {
    const db = c.firestore();   // una sola vez por contexto: pedir firestore() varias veces da error
    for (const [ruta, d] of Object.entries(SEMILLA)) await db.doc(ruta).set(d);
  });
});

const bases = new Map();   // una conexión por usuario, reutilizada entre pruebas
const como = (uid) => {
  const k = uid ?? "(sin sesión)";
  if (!bases.has(k)) bases.set(k, (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore());
  return bases.get(k);
};

describe("Sin iniciar sesión", () => {
  it("no lee nada del panel", async () => {
    const db = como(null);
    for (const r of ["admins/super1", "dispositivos/111", "config/app", "config/general", "actas/a1", "correos/c1"]) await assertFails(db.doc(r).get());
  });
  it("solo puede consultar UN nombre de usuario (login), no listarlos", async () => {
    const db = como(null);
    await assertSucceeds(db.doc("usuarios/jperez").get());
    await assertFails(db.collection("usuarios").get());
  });
  it("no escribe nada", async () => {
    const db = como(null);
    await assertFails(db.doc("admins/yo").set({ rol: "superadmin", activo: true }));
    await assertFails(db.doc("usuarios/yo").set({ correo: "a@b.co", uid: "yo" }));
    await assertFails(db.doc("config/app").set({ versionCode: 99 }));
  });
});

describe("Cuenta creada por un extraño (sesión válida pero sin perfil de administrador)", () => {
  it("solo lee la versión de la app", async () => {
    const db = como("intruso");
    await assertSucceeds(db.doc("config/app").get());
    for (const r of ["config/general", "dispositivos/111", "actas/a1", "correos/c1", "admins/super1"]) await assertFails(db.doc(r).get());
  });
  it("no puede darse permisos ni crear usuarios", async () => {
    const db = como("intruso");
    await assertFails(db.doc("admins/intruso").set({ rol: "superadmin", activo: true }));
    await assertFails(db.doc("admins/intruso").set({ activo: true }));            // sin «rol» = superadmin
    await assertFails(db.doc("dispositivos/333").set({ uid: "intruso" }));
  });
});

describe("Administrador desactivado", () => {
  it("pierde todo acceso aunque conserve sus permisos", async () => {
    const db = como("inactivo1");
    await assertFails(db.doc("dispositivos/111").get());
    await assertFails(db.doc("actas/a1").get());
    await assertFails(db.doc("correos/c1").get());
    await assertFails(db.doc("admins/lector1").set({ rol: "admin", activo: true }));
  });
});

describe("Administrador sin permisos especiales", () => {
  it("ve equipos pero no actas, correos ni configuración de soporte ajena", async () => {
    const db = como("lector1");
    await assertSucceeds(db.doc("dispositivos/111").get());
    await assertSucceeds(db.doc("config/general").get());
    await assertFails(db.doc("actas/a1").get());
    await assertFails(db.doc("correos/c1").get());
  });
  it("no modifica equipos ni configuración", async () => {
    const db = como("lector1");
    await assertFails(db.doc("dispositivos/111").update({ appsBloqueadas: ["x"] }));
    await assertFails(db.doc("dispositivos/111").update({ desbloqueoHasta: 9e12 }));
    await assertFails(db.doc("config/general").set({ correoSoporte: "mal@x.co" }));
    await assertFails(db.doc("correos/c2").set({ puesto: "x" }));
  });
  it("lee su propio perfil pero no el de otros", async () => {
    const db = como("lector1");
    await assertSucceeds(db.doc("admins/lector1").get());
    await assertFails(db.doc("admins/super1").get());
  });
  it("no puede subirse el rol a sí mismo", async () => {
    await assertFails(como("lector1").doc("admins/lector1").update({ rol: "superadmin" }));
  });
});

describe("Quien registra equipos", () => {
  it("lee actas y maneja correos", async () => {
    const db = como("registra1");
    await assertSucceeds(db.doc("actas/a1").get());
    await assertSucceeds(db.doc("correos/c1").get());
    await assertSucceeds(db.doc("correos/c2").set({ puesto: "Nuevo", correo: "n.segunal@gmail.com", password: "enc1:yy" }));
  });
  it("cambia plan y renovación, pero no las apps bloqueadas", async () => {
    const db = como("registra1");
    await assertSucceeds(db.doc("dispositivos/111").update({ plan: "5 GB", diaRenovacion: 15 }));
    await assertFails(db.doc("dispositivos/111").update({ appsBloqueadas: ["a.b.c"] }));
  });
});

describe("Gestor de usuarios (no superadmin): escalada de privilegios", () => {
  it("puede crear un administrador normal", async () => {
    await assertSucceeds(como("gestor1").doc("admins/nuevo").set({ rol: "admin", activo: true, permisos: { verMapa: true } }));
  });
  it("NO puede crear superadmins (ni sin campo rol)", async () => {
    const db = como("gestor1");
    await assertFails(db.doc("admins/n1").set({ rol: "superadmin", activo: true }));
    await assertFails(db.doc("admins/n2").set({ activo: true }));
  });
  it("NO puede dar el permiso de gestionar usuarios", async () => {
    await assertFails(como("gestor1").doc("admins/n3").set({ rol: "admin", activo: true, permisos: { gestionarUsuarios: true } }));
  });
  it("NO puede ascender a otro usuario a superadmin", async () => {
    await assertFails(como("gestor1").doc("admins/lector1").update({ rol: "superadmin" }));
  });
  it("NO puede modificar, desactivar ni borrar al superadmin", async () => {
    const db = como("gestor1");
    await assertFails(db.doc("admins/super1").update({ activo: false }));
    await assertFails(db.doc("admins/super1").delete());
  });
  it("NO puede editarse ni borrarse a sí mismo", async () => {
    const db = como("gestor1");
    await assertFails(db.doc("admins/gestor1").update({ permisos: { gestionarUsuarios: true, desbloqueoTotal: true } }));
    await assertFails(db.doc("admins/gestor1").delete());
  });
  it("NO puede redirigir el nombre de usuario del superadmin", async () => {
    const db = como("gestor1");
    await assertFails(db.doc("usuarios/jperez").update({ correo: "atacante@x.com" }));
    await assertFails(db.doc("usuarios/jperez").delete());
  });
  it("sí puede crear el nombre de usuario de uno nuevo", async () => {
    await assertSucceeds(como("gestor1").doc("usuarios/nuevo").set({ correo: "n@x.com", uid: "nuevo" }));
  });
});

describe("Superadministrador", () => {
  it("puede todo lo del panel", async () => {
    const db = como("super1");
    await assertSucceeds(db.doc("admins/otro").set({ rol: "superadmin", activo: true }));
    await assertSucceeds(db.doc("config/app").set({ versionCode: 2, url: "https://seguridad-c1729.web.app/apk/seguridad-2.apk" }));
    await assertSucceeds(db.doc("config/general").set({ correoSoporte: "ok@x.co" }));
    await assertSucceeds(db.doc("correos/c1").get());
    await assertSucceeds(db.doc("actas/a1").get());
    await assertSucceeds(db.doc("dispositivos/111").update({ appsBloqueadas: ["a.b"], desbloqueoHasta: 0 }));
  });
  it("las colecciones desconocidas siguen cerradas", async () => {
    await assertFails(como("super1").doc("otra/x").get());
    await assertFails(como("super1").doc("otra/y").set({ a: 1 }));
  });
});

describe("Celular (cuenta del equipo)", () => {
  it("lee y actualiza solo SU documento", async () => {
    const db = como("dev1");
    await assertSucceeds(db.doc("dispositivos/111").get());
    await assertFails(db.doc("dispositivos/222").get());
    await assertSucceeds(db.doc("dispositivos/111").update({ bateria: 40, proteccion: "completa" }));
    await assertFails(db.doc("dispositivos/222").update({ bateria: 1 }));
  });
  it("no puede cambiar datos que no le corresponden", async () => {
    const db = como("dev1");
    await assertFails(db.doc("dispositivos/111").update({ puesto: "Otro" }));
    await assertFails(db.doc("dispositivos/111").update({ uid: "dev2" }));
    await assertFails(db.doc("dispositivos/111").update({ desbloqueoHasta: 9e12 }));
    await assertFails(db.doc("dispositivos/111").update({ ajustesHasta: 9e12 }));
  });
  it("sube su lista de apps; no la de otro; no crea ni borra equipos", async () => {
    const db = como("dev1");
    await assertSucceeds(db.doc("dispositivos/111/apps/lista").set({ apps: [] }));
    await assertFails(db.doc("dispositivos/222/apps/lista").set({ apps: [] }));
    await assertFails(db.doc("dispositivos/333").set({ uid: "dev1" }));
    await assertFails(db.doc("dispositivos/111").delete());
  });
  it("lee la versión de la app, pero nada administrativo", async () => {
    const db = como("dev1");
    await assertSucceeds(db.doc("config/app").get());
    for (const r of ["config/general", "admins/super1", "actas/a1", "correos/c1"]) await assertFails(db.doc(r).get());
  });
});

describe("Informe de evasión: QR robado, revocación y bitácora", () => {
  it("un equipo NO crea ubicaciones ni uso (colecciones cerradas)", async () => {
    const db = como("dev1");
    await assertFails(db.doc("dispositivos/111/ubicaciones/u1").set({ lat: 1 }));
    await assertFails(db.doc("dispositivos/111/uso/2026-01-01").set({ a: 1 }));
  });
  it("un equipo no puede poner valores inventados en 'proteccion' ni listas enormes", async () => {
    const db = como("dev1");
    await assertFails(db.doc("dispositivos/111").update({ proteccion: "todo-bien" }));
    await assertFails(db.doc("dispositivos/111").update({ appsBloqueadas: Array.from({ length: 400 }, (_, i) => "p" + i) }));
    await assertSucceeds(db.doc("dispositivos/111").update({ proteccion: "completa" }));
  });
  it("equipo revocado: su credencial ya no escribe", async () => {
    await env.withSecurityRulesDisabled(async (c) => { await c.firestore().doc("dispositivos/111").update({ revocado: true }); });
    await assertFails(como("dev1").doc("dispositivos/111").update({ bateria: 10 }));
  });
  it("solo el superadmin revoca; el de 'registrarEquipos' no", async () => {
    await assertSucceeds(como("super1").doc("dispositivos/111").update({ revocado: true }));
    await assertFails(como("registra1").doc("dispositivos/222").update({ revocado: true }));
  });
  it("borrar equipos: solo superadmin", async () => {
    await assertFails(como("registra1").doc("dispositivos/111").delete());
    await assertSucceeds(como("super1").doc("dispositivos/111").delete());
  });
  it("bitácora: un admin agrega con su propio uid; no edita, no borra, no lee; el super sí lee", async () => {
    await assertFails(como("dev1").collection("bitacora").add({ uid: "dev1", accion: "x" }));
    await assertFails(como(null).collection("bitacora").add({ uid: "x", accion: "x" }));
    await assertFails(como("lector1").collection("bitacora").get());
    await assertSucceeds(como("super1").collection("bitacora").get());
  });
});
