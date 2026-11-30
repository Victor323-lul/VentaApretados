/* =========================================================================
 * Heladería Lorena — Web App Instalable para iOS (iPhone / iPad)
 * Respeta la arquitectura en 4 capas: Dominio -> Persistencia -> Negocio -> UI
 * ========================================================================= */

const UMBRAL_STOCK_BAJO = 5;

// ======================== CAPA 1: DOMINIO ========================

class Apretado {
  constructor(sabor, precioUnitario, cantidadDisponible) {
    this.sabor = sabor;
    this.precioUnitario = precioUnitario;
    this.cantidadDisponible = cantidadDisponible;
  }

  hayCantidad(cantidad) {
    return cantidad >= 0 && this.cantidadDisponible >= cantidad;
  }

  descontar(cantidad) {
    if (this.cantidadDisponible - cantidad < 0) return;
    this.cantidadDisponible -= cantidad;
  }

  reabastecer(cantidad) {
    this.cantidadDisponible += cantidad;
  }
}

class Movimiento {
  constructor(sabor, cantidad, monto, fechaHora = new Date().toISOString()) {
    if (!sabor || !sabor.trim()) throw new Error("El sabor es obligatorio.");
    if (cantidad <= 0) throw new Error("La cantidad debe ser mayor a 0.");
    if (monto <= 0) throw new Error("El monto debe ser mayor a 0.");
    this.sabor = sabor.trim();
    this.cantidad = cantidad;
    this.monto = monto;
    this.fechaHora = fechaHora;
  }
}

class IngresoVenta extends Movimiento {
  getImpactoBalance() {
    return this.monto;
  }

  getResumen() {
    return `Venta de ${this.cantidad} x ${this.sabor} (+${formatearMoneda(this.monto)})`;
  }
}

class PerdidaMerma extends Movimiento {
  constructor(sabor, cantidad, monto, motivo, fechaHora) {
    super(sabor, cantidad, monto, fechaHora);
    if (!motivo || !motivo.trim()) throw new Error("El motivo de la pérdida es obligatorio.");
    this.motivo = motivo.trim();
  }

  getImpactoBalance() {
    return -this.monto;
  }

  getResumen() {
    return `Pérdida de ${this.cantidad} x ${this.sabor} (-${formatearMoneda(this.monto)}) — Motivo: ${this.motivo}`;
  }
}

class CobroNormal {
  calcularTotal(apretado, cantidad) {
    return apretado.precioUnitario * cantidad;
  }
}

class CobroPromocion {
  constructor(cantidadPromo, precioPromo) {
    if (cantidadPromo <= 0) throw new Error("La cantidad mínima de la promoción debe ser mayor a 0.");
    if (precioPromo <= 0) throw new Error("El precio promocional debe ser mayor a 0.");
    this.cantidadPromo = cantidadPromo;
    this.precioPromo = precioPromo;
  }

  calcularTotal(_apretado, cantidad) {
    if (cantidad < this.cantidadPromo) {
      throw new Error(`Esta promoción requiere llevar al menos ${this.cantidadPromo} unidades.`);
    }
    return this.precioPromo * cantidad;
  }
}

// ======================== CAPA 2: PERSISTENCIA HÍBRIDA (LOCAL + FIREBASE NUBE) ========================

const FIREBASE_ENDPOINT = "https://heladeria-lorena-default-rtdb.firebaseio.com/heladeria.json";

function calcularHuella(inventario, movimientos) {
  const pInv = inventario.map((a) => `${a.sabor}|${a.precioUnitario}|${a.cantidadDisponible};`).join("");
  const pMov = movimientos.map((m) => `${m instanceof IngresoVenta ? "V" : "P"}|${m.sabor}|${m.cantidad}|${m.monto};`).join("");
  return `${pInv}#${pMov}`;
}

class LocalStorageApretadosRepository {
  constructor() {
    this.claveInv = "heladeria_lorena_inventario_v1";
    this.claveMov = "heladeria_lorena_movimientos_v1";
    this.ultimaHuella = "";
    this.subiendo = false;
  }

  serializarEstado(inventario, movimientos) {
    return {
      actualizadoEn: new Date().toISOString().replace("Z", ""),
      inventario: inventario.map((a) => ({
        sabor: a.sabor,
        precioUnitario: a.precioUnitario,
        cantidadDisponible: a.cantidadDisponible
      })),
      movimientos: movimientos.map((m) => ({
        tipo: m instanceof IngresoVenta ? "VENTA" : "PERDIDA",
        sabor: m.sabor,
        cantidad: m.cantidad,
        monto: m.monto,
        fechaHora: m.fechaHora,
        motivo: m instanceof PerdidaMerma ? m.motivo : ""
      }))
    };
  }

  guardarSoloLocal(datosInv, datosMov) {
    localStorage.setItem(this.claveInv, JSON.stringify(datosInv));
    localStorage.setItem(this.claveMov, JSON.stringify(datosMov));
  }

  guardar(inventario, movimientos) {
    try {
      const estado = this.serializarEstado(inventario, movimientos);
      this.guardarSoloLocal(estado.inventario, estado.movimientos);
      this.ultimaHuella = calcularHuella(inventario, movimientos);

      this.subiendo = true;
      fetch(FIREBASE_ENDPOINT, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(estado)
      })
        .catch(() => {})
        .finally(() => {
          this.subiendo = false;
        });
    } catch (_err) {
      throw new Error("No se pudo guardar en el almacenamiento del dispositivo.");
    }
  }

  cargarInventario() {
    const raw = localStorage.getItem(this.claveInv);
    if (!raw) return [];
    const lista = JSON.parse(raw);
    return lista.map((item) => new Apretado(item.sabor, Number(item.precioUnitario), Number(item.cantidadDisponible)));
  }

  cargarMovimientos() {
    const raw = localStorage.getItem(this.claveMov);
    if (!raw) return [];
    const lista = JSON.parse(raw);
    return lista.map((m) =>
      m.tipo === "VENTA"
        ? new IngresoVenta(m.sabor, Number(m.cantidad), Number(m.monto), m.fechaHora)
        : new PerdidaMerma(m.sabor, Number(m.cantidad), Number(m.monto), m.motivo || "Merma", m.fechaHora)
    );
  }

  async comprobarCambiosRemotos() {
    if (this.subiendo) return null;
    try {
      const res = await fetch(FIREBASE_ENDPOINT, { cache: "no-store" });
      if (!res.ok) return null;
      const data = await res.json();

      if (!data) {
        const invLocal = this.cargarInventario();
        const movLocal = this.cargarMovimientos();
        if (invLocal.length || movLocal.length) {
          const estado = this.serializarEstado(invLocal, movLocal);
          await fetch(FIREBASE_ENDPOINT, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(estado)
          });
          this.ultimaHuella = calcularHuella(invLocal, movLocal);
        }
        return null;
      }

      const arrInv = Array.isArray(data.inventario)
        ? data.inventario
        : data.inventario ? Object.values(data.inventario) : [];
      const arrMov = Array.isArray(data.movimientos)
        ? data.movimientos
        : data.movimientos ? Object.values(data.movimientos) : [];

      const invRemoto = arrInv
        .filter((i) => i && i.sabor)
        .map((i) => new Apretado(String(i.sabor), Number(i.precioUnitario), Number(i.cantidadDisponible)));

      const movRemoto = arrMov
        .filter((m) => m && m.sabor)
        .map((m) =>
          String(m.tipo).toUpperCase() === "VENTA"
            ? new IngresoVenta(String(m.sabor), Number(m.cantidad), Number(m.monto), m.fechaHora)
            : new PerdidaMerma(String(m.sabor), Number(m.cantidad), Number(m.monto), m.motivo || "Merma", m.fechaHora)
        );

      const huellaRemota = calcularHuella(invRemoto, movRemoto);
      if (huellaRemota === this.ultimaHuella) return null;

      this.ultimaHuella = huellaRemota;
      const serializado = this.serializarEstado(invRemoto, movRemoto);
      this.guardarSoloLocal(serializado.inventario, serializado.movimientos);
      return { inventario: invRemoto, movimientos: movRemoto };
    } catch (_e) {
      return null;
    }
  }

  generarCsvMovimientos(movimientos) {
    const escapar = (v) => (/[",\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
    const filas = ["tipo,sabor,cantidad,monto,fechaHora,motivo"];
    for (const m of movimientos) {
      const tipo = m instanceof IngresoVenta ? "VENTA" : "PERDIDA";
      const motivo = m instanceof PerdidaMerma ? m.motivo : "";
      filas.push(`${tipo},${escapar(m.sabor)},${m.cantidad},${m.monto},${m.fechaHora},${escapar(motivo)}`);
    }
    return filas.join("\n");
  }
}

// ======================== CAPA 3: NEGOCIO ========================

class GestorApretado {
  constructor(repositorio) {
    this.inventario = [];
    this.movimientos = [];
    this.reglaCobro = new CobroNormal();
    this.repositorio = repositorio;
  }

  guardar() {
    if (this.repositorio) this.repositorio.guardar(this.inventario, this.movimientos);
  }

  cargar() {
    if (!this.repositorio) return;
    this.inventario = this.repositorio.cargarInventario();
    this.movimientos = this.repositorio.cargarMovimientos();
  }

  buscarSabor(sabor) {
    if (!sabor || !sabor.trim()) return null;
    const buscado = sabor.trim().toLowerCase();
    return this.inventario.find((a) => a.sabor.toLowerCase() === buscado) || null;
  }

  agregarSabor(sabor, precioUnitario, cantidadDisponible) {
    if (!sabor || !sabor.trim()) throw new Error("El sabor es obligatorio.");
    if (precioUnitario <= 0) throw new Error("El precio unitario debe ser mayor a 0.");
    if (cantidadDisponible < 0) throw new Error("La cantidad inicial no puede ser negativa.");
    const limpio = sabor.trim();
    if (this.buscarSabor(limpio)) {
      throw new Error(`Ya existe un apretado registrado con el sabor: ${limpio}`);
    }
    this.inventario.push(new Apretado(limpio, precioUnitario, cantidadDisponible));
  }

  eliminarSabor(sabor) {
    if (!sabor || !sabor.trim()) throw new Error("El sabor es obligatorio.");
    const buscado = sabor.trim().toLowerCase();
    const idx = this.inventario.findIndex((a) => a.sabor.toLowerCase() === buscado);
    if (idx === -1) throw new Error(`No existe el sabor: ${sabor}`);
    this.inventario.splice(idx, 1);
  }

  vender(sabor, cantidad) {
    if (cantidad <= 0) throw new Error("La cantidad a vender debe ser mayor a 0.");
    const ap = this.buscarSabor(sabor);
    if (!ap) throw new Error(`No existe el sabor: ${sabor}`);
    if (!ap.hayCantidad(cantidad)) {
      throw new Error(`Stock insuficiente para ${ap.sabor}. Disponible: ${ap.cantidadDisponible}`);
    }
    const monto = this.reglaCobro.calcularTotal(ap, cantidad);
    const venta = new IngresoVenta(ap.sabor, cantidad, monto);
    ap.descontar(cantidad);
    this.movimientos.push(venta);
    return venta;
  }

  reabastecer(sabor, cantidad) {
    if (cantidad <= 0) throw new Error("La cantidad a reabastecer debe ser mayor a 0.");
    const ap = this.buscarSabor(sabor);
    if (!ap) throw new Error(`No existe el sabor: ${sabor}`);
    ap.reabastecer(cantidad);
  }

  registrarPerdida(sabor, cantidad, motivo) {
    if (cantidad <= 0) throw new Error("La cantidad de pérdida debe ser mayor a 0.");
    if (!motivo || !motivo.trim()) throw new Error("El motivo de la pérdida es obligatorio.");
    const ap = this.buscarSabor(sabor);
    if (!ap) throw new Error(`No existe el sabor: ${sabor}`);
    if (!ap.hayCantidad(cantidad)) {
      throw new Error(`Stock insuficiente para ${ap.sabor}. Disponible: ${ap.cantidadDisponible}`);
    }
    const monto = ap.precioUnitario * cantidad;
    const perdida = new PerdidaMerma(ap.sabor, cantidad, monto, motivo);
    ap.descontar(cantidad);
    this.movimientos.push(perdida);
    return perdida;
  }

  eliminarMovimiento(indice) {
    if (indice < 0 || indice >= this.movimientos.length) {
      throw new Error("El movimiento seleccionado no es válido.");
    }
    this.movimientos.splice(indice, 1);
  }

  limpiarMovimientos() {
    this.movimientos = [];
  }

  getTotalIngresos() {
    return this.movimientos
      .filter((m) => m instanceof IngresoVenta)
      .reduce((acc, m) => acc + m.monto, 0);
  }

  getTotalPerdidas() {
    return this.movimientos
      .filter((m) => m instanceof PerdidaMerma)
      .reduce((acc, m) => acc + m.monto, 0);
  }

  getBalance() {
    return this.movimientos.reduce((acc, m) => acc + m.getImpactoBalance(), 0);
  }
}

// ======================== CAPA 4: UI INTERACTIVA iOS ========================

function formatearMoneda(monto) {
  const entero = Math.round(monto) === monto;
  return "₡" + monto.toLocaleString("en-US", {
    minimumFractionDigits: entero ? 0 : 2,
    maximumFractionDigits: 2
  });
}

const repo = new LocalStorageApretadosRepository();
const gestor = new GestorApretado(repo);
let saborSeleccionado = null;
let saborPendienteEliminar = null;
let accionConfirmarMov = null;
let modoPromoSeleccionadoEnModal = false;

const el = (id) => document.getElementById(id);

function mostrarBanner(texto, tipo = "info") {
  const banner = el("bannerEstado");
  banner.className = `status-banner ${tipo === "ok" ? "banner-ok" : tipo === "warn" ? "banner-warn" : "banner-info"}`;
  banner.textContent = texto;
}

function mostrarAviso(titulo, mensaje) {
  el("lblTituloAviso").textContent = titulo;
  el("lblMensajeAviso").textContent = mensaje;
  el("modalAviso").classList.remove("hidden");
}

function refrescarUI() {
  const ingresos = gestor.getTotalIngresos();
  const perdidas = gestor.getTotalPerdidas();
  const balance = gestor.getBalance();

  el("lblIngresos").textContent = formatearMoneda(ingresos);
  el("lblPerdidas").textContent = formatearMoneda(perdidas);
  el("lblBalance").textContent = (balance < 0 ? "-" : "") + formatearMoneda(Math.abs(balance));

  const btnCobro = el("btnReglaCobro");
  if (gestor.reglaCobro instanceof CobroPromocion) {
    btnCobro.textContent = `Promo: ${gestor.reglaCobro.cantidadPromo}+ a ${formatearMoneda(gestor.reglaCobro.precioPromo)}`;
    btnCobro.className = "pill-btn pill-green";
  } else {
    btnCobro.textContent = "Cobro: Normal ▾";
    btnCobro.className = "pill-btn pill-blue";
  }

  el("btnHistorial").textContent = `Historial (${gestor.movimientos.length})`;

  const inv = gestor.inventario;
  if (saborSeleccionado && !gestor.buscarSabor(saborSeleccionado)) {
    saborSeleccionado = inv.length ? inv[0].sabor : null;
  } else if (!saborSeleccionado && inv.length) {
    saborSeleccionado = inv[0].sabor;
  }

  const contenedor = el("listaSabores");
  contenedor.innerHTML = "";

  if (!inv.length) {
    const div = document.createElement("div");
    div.className = "empty-state";
    div.textContent = "Aún no hay sabores registrados. Toca '+ Sabor' arriba a la derecha para agregar Coco, Mora, Maní, etc.";
    contenedor.appendChild(div);
  } else {
    for (const ap of inv) {
      const activo = saborSeleccionado && ap.sabor.toLowerCase() === saborSeleccionado.toLowerCase();
      const card = document.createElement("div");
      const estadoClase = ap.cantidadDisponible === 0 ? "empty-stock" : ap.cantidadDisponible <= UMBRAL_STOCK_BAJO ? "low-stock" : "";
      card.className = `flavor-card ${estadoClase} ${activo ? "selected" : ""}`;

      const badgeClase = ap.cantidadDisponible === 0 ? "badge-empty" : ap.cantidadDisponible <= UMBRAL_STOCK_BAJO ? "badge-low" : "badge-ok";
      const badgeTexto = ap.cantidadDisponible === 0
        ? "⛔ Agotado (0)"
        : ap.cantidadDisponible <= UMBRAL_STOCK_BAJO
        ? `⚠️ Poco: ${ap.cantidadDisponible}`
        : `✅ Disp: ${ap.cantidadDisponible}`;

      const infoDiv = document.createElement("div");
      const nombreP = document.createElement("p");
      nombreP.className = "flavor-name";
      nombreP.textContent = `${activo ? "● " : ""}${ap.sabor}`;
      const precioP = document.createElement("p");
      precioP.className = "flavor-price";
      precioP.textContent = `Precio unitario: ${formatearMoneda(ap.precioUnitario)}`;
      infoDiv.append(nombreP, precioP);

      const badgeSpan = document.createElement("span");
      badgeSpan.className = `stock-badge ${badgeClase}`;
      badgeSpan.textContent = badgeTexto;

      const btnDelete = document.createElement("button");
      btnDelete.type = "button";
      btnDelete.className = "delete-flavor-btn";
      btnDelete.setAttribute("aria-label", `Eliminar ${ap.sabor}`);
      btnDelete.textContent = "✕";
      btnDelete.addEventListener("click", (ev) => {
        ev.stopPropagation();
        saborPendienteEliminar = ap.sabor;
        const extra = ap.cantidadDisponible > 0 ? `\nActualmente tiene ${ap.cantidadDisponible} unidad(es) en stock.` : "";
        el("lblMensajeEliminar").textContent =
          `¿Seguro que deseas eliminar '${ap.sabor}' del inventario?${extra}\n(El historial anterior se conservará).`;
        el("modalEliminarSabor").classList.remove("hidden");
      });

      const rightDiv = document.createElement("div");
      rightDiv.className = "flavor-right";
      rightDiv.append(badgeSpan, btnDelete);

      card.append(infoDiv, rightDiv);
      card.addEventListener("click", () => {
        saborSeleccionado = ap.sabor;
        refrescarUI();
      });
      contenedor.appendChild(card);
    }
  }

  actualizarPanelInferior();
}

function actualizarPanelInferior() {
  const ap = saborSeleccionado ? gestor.buscarSabor(saborSeleccionado) : null;
  el("btnVender").disabled = !ap;
  el("btnReabastecer").disabled = !ap;
  el("btnPerdida").disabled = !ap;

  if (!ap) {
    el("lblSaborActivo").textContent = "Agrega o elige un sabor";
    el("lblTotalEstimado").textContent = "Total: ₡0";
    return;
  }

  el("lblSaborActivo").textContent = `${ap.sabor} (${ap.cantidadDisponible} disp.)`;
  const cant = parseInt(el("inputCantidad").value, 10);
  if (!cant || cant <= 0) {
    el("lblTotalEstimado").textContent = "Indica cant. > 0";
    return;
  }

  try {
    const total = gestor.reglaCobro.calcularTotal(ap, cant);
    el("lblTotalEstimado").textContent = `Cobrar: ${formatearMoneda(total)}`;
  } catch (_e) {
    el("lblTotalEstimado").textContent = "Mín. promo no alcanzado";
  }
}

function leerCantidadValida() {
  const cant = parseInt(el("inputCantidad").value, 10);
  if (!cant || cant <= 0) {
    mostrarAviso("Cantidad no válida", "Escribe una cantidad mayor a 0 (por ejemplo 1, 2 o 3).");
    return null;
  }
  return cant;
}

function manejarErrorStock(titulo, ap, mensajeOriginal) {
  let msg = mensajeOriginal;
  if (mensajeOriginal.toLowerCase().includes("stock insuficiente")) {
    msg = ap.cantidadDisponible === 0
      ? `Ya no quedan apretados de ${ap.sabor}.\nToca '+ Reabastecer' cuando ingresen más unidades.`
      : `Solo quedan ${ap.cantidadDisponible} apretado(s) de ${ap.sabor} disponibles.\nAjusta la cantidad a ${ap.cantidadDisponible} o menos.`;
  }
  mostrarBanner(`${titulo}: ${mensajeOriginal}`, "warn");
  mostrarAviso(titulo, msg);
}

// Eventos principales
window.addEventListener("DOMContentLoaded", () => {
  try {
    gestor.cargar();
    if (!gestor.inventario.length) {
      mostrarBanner("Bienvenida. Toca '+ Sabor' para agregar tus sabores.", "info");
    } else {
      saborSeleccionado = gestor.inventario[0].sabor;
      mostrarBanner(`Datos listos (${gestor.inventario.length} sabores cargados).`, "ok");
    }
  } catch (_e) {
    mostrarBanner("Listo para comenzar.", "info");
  }
  refrescarUI();

  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  }

  repo.ultimaHuella = calcularHuella(gestor.inventario, gestor.movimientos);
  const ejecutarCicloNube = async () => {
    const remoto = await repo.comprobarCambiosRemotos();
    if (remoto) {
      gestor.inventario = remoto.inventario;
      gestor.movimientos = remoto.movimientos;
      refrescarUI();
      mostrarBanner("☁ Actualizado automáticamente desde otro dispositivo", "ok");
    }
  };
  ejecutarCicloNube();
  setInterval(ejecutarCicloNube, 4000);

  el("btnMenos").addEventListener("click", () => {
    const actual = parseInt(el("inputCantidad").value, 10) || 1;
    el("inputCantidad").value = Math.max(1, actual - 1);
    actualizarPanelInferior();
  });

  el("btnMas").addEventListener("click", () => {
    const actual = parseInt(el("inputCantidad").value, 10) || 1;
    el("inputCantidad").value = actual + 1;
    actualizarPanelInferior();
  });

  el("inputCantidad").addEventListener("input", actualizarPanelInferior);

  document.querySelectorAll(".preset-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      el("inputCantidad").value = btn.dataset.qty;
      actualizarPanelInferior();
    });
  });

  // Venta rápida
  el("btnVender").addEventListener("click", () => {
    const ap = gestor.buscarSabor(saborSeleccionado);
    if (!ap) return;
    const cant = leerCantidadValida();
    if (!cant) return;
    try {
      const venta = gestor.vender(ap.sabor, cant);
      gestor.guardar();
      el("inputCantidad").value = "1";
      refrescarUI();
      mostrarBanner(`✓ Venta: ${venta.cantidad} x ${venta.sabor} — Cobrar ${formatearMoneda(venta.monto)}`, "ok");
    } catch (err) {
      manejarErrorStock("No se pudo vender", ap, err.message);
    }
  });

  // Reabastecer
  el("btnReabastecer").addEventListener("click", () => {
    const ap = gestor.buscarSabor(saborSeleccionado);
    if (!ap) return;
    const cant = leerCantidadValida();
    if (!cant) return;
    try {
      gestor.reabastecer(ap.sabor, cant);
      gestor.guardar();
      el("inputCantidad").value = "1";
      refrescarUI();
      mostrarBanner(`✓ Stock actualizado: +${cant} en ${ap.sabor} (Total: ${ap.cantidadDisponible})`, "info");
    } catch (err) {
      mostrarAviso("Revisa la cantidad", err.message);
    }
  });

  // Pérdida / Merma
  el("btnPerdida").addEventListener("click", () => {
    const ap = gestor.buscarSabor(saborSeleccionado);
    if (!ap) return;
    const cant = leerCantidadValida();
    if (!cant) return;
    if (!ap.hayCantidad(cant)) {
      manejarErrorStock("Stock insuficiente", ap, `Stock insuficiente para ${ap.sabor}.`);
      return;
    }
    el("lblGuiaPerdida").textContent = `Baja de ${cant} unidad(es) de ${ap.sabor}. Elige o escribe el motivo:`;
    el("txtMotivoPerdida").value = "Bolsa rota";
    el("modalPerdida").classList.remove("hidden");
  });

  document.querySelectorAll(".chip-motivo").forEach((chip) => {
    chip.addEventListener("click", () => {
      el("txtMotivoPerdida").value = chip.dataset.motivo;
    });
  });

  el("btnCancelarPerdida").addEventListener("click", () => el("modalPerdida").classList.add("hidden"));
  el("btnConfirmarPerdida").addEventListener("click", () => {
    const ap = gestor.buscarSabor(saborSeleccionado);
    const cant = parseInt(el("inputCantidad").value, 10) || 1;
    const motivo = el("txtMotivoPerdida").value.trim();
    if (!motivo) {
      mostrarAviso("Falta el motivo", "Indica brevemente el motivo de la pérdida.");
      return;
    }
    try {
      const perdida = gestor.registrarPerdida(ap.sabor, cant, motivo);
      gestor.guardar();
      el("modalPerdida").classList.add("hidden");
      el("inputCantidad").value = "1";
      refrescarUI();
      mostrarBanner(`Pérdida: ${perdida.cantidad} x ${perdida.sabor} (-${formatearMoneda(perdida.monto)}) • ${perdida.motivo}`, "warn");
    } catch (err) {
      manejarErrorStock("No se pudo registrar", ap, err.message);
    }
  });

  // Nuevo Sabor
  el("btnNuevoSabor").addEventListener("click", () => {
    el("txtNuevoNombre").value = "";
    el("txtNuevoPrecio").value = "500";
    el("txtNuevoStock").value = "10";
    el("modalNuevoSabor").classList.remove("hidden");
  });
  el("btnCancelarSabor").addEventListener("click", () => el("modalNuevoSabor").classList.add("hidden"));
  el("btnGuardarSabor").addEventListener("click", () => {
    const nombre = el("txtNuevoNombre").value.trim();
    const precio = parseFloat(el("txtNuevoPrecio").value);
    const stock = parseInt(el("txtNuevoStock").value, 10);
    if (!nombre) {
      mostrarAviso("Falta el nombre", "Escribe el nombre del sabor.");
      return;
    }
    if (isNaN(precio) || precio <= 0) {
      mostrarAviso("Precio inválido", "Ingresa un precio mayor a 0.");
      return;
    }
    if (isNaN(stock) || stock < 0) {
      mostrarAviso("Cantidad inválida", "Ingresa una cantidad entera mayor o igual a 0.");
      return;
    }
    try {
      gestor.agregarSabor(nombre, precio, stock);
      gestor.guardar();
      saborSeleccionado = nombre;
      el("modalNuevoSabor").classList.add("hidden");
      refrescarUI();
      mostrarBanner(`✓ Sabor agregado: ${nombre} (${stock} disponibles).`, "ok");
    } catch (err) {
      mostrarAviso("No se pudo agregar", err.message);
    }
  });

  // Regla de Cobro
  const actualizarSegmentoPromo = (esPromo) => {
    modoPromoSeleccionadoEnModal = esPromo;
    el("segNormal").classList.toggle("active", !esPromo);
    el("segPromo").classList.toggle("active", esPromo);
    el("bloqueCamposPromo").classList.toggle("hidden", !esPromo);
  };
  el("segNormal").addEventListener("click", () => actualizarSegmentoPromo(false));
  el("segPromo").addEventListener("click", () => actualizarSegmentoPromo(true));

  el("btnReglaCobro").addEventListener("click", () => {
    const esPromo = gestor.reglaCobro instanceof CobroPromocion;
    if (esPromo) {
      el("txtPromoMin").value = gestor.reglaCobro.cantidadPromo;
      el("txtPromoPrecio").value = gestor.reglaCobro.precioPromo;
    }
    actualizarSegmentoPromo(esPromo);
    el("modalReglaCobro").classList.remove("hidden");
  });
  el("btnCancelarCobro").addEventListener("click", () => el("modalReglaCobro").classList.add("hidden"));
  el("btnAplicarCobro").addEventListener("click", () => {
    try {
      if (!modoPromoSeleccionadoEnModal) {
        gestor.reglaCobro = new CobroNormal();
        mostrarBanner("Modo cambiado a Cobro Normal.", "info");
      } else {
        const min = parseInt(el("txtPromoMin").value, 10);
        const precio = parseFloat(el("txtPromoPrecio").value);
        gestor.reglaCobro = new CobroPromocion(min, precio);
        mostrarBanner(`✓ Promoción activa: ${min}+ uds a ${formatearMoneda(precio)} c/u.`, "ok");
      }
      el("modalReglaCobro").classList.add("hidden");
      refrescarUI();
    } catch (err) {
      mostrarAviso("Datos de promoción inválidos", err.message);
    }
  });

  // Historial, eliminación de movimientos y exportación CSV
  const renderizarModalHistorial = () => {
    const cont = el("contenedorHistorial");
    cont.innerHTML = "";
    el("btnVaciarHistorial").disabled = !gestor.movimientos.length;

    if (!gestor.movimientos.length) {
      const p = document.createElement("p");
      p.className = "sheet-subtitle";
      p.textContent = "Todavía no hay movimientos registrados.";
      cont.appendChild(p);
    } else {
      for (let i = gestor.movimientos.length - 1; i >= 0; i--) {
        const indiceReal = i;
        const m = gestor.movimientos[i];
        const item = document.createElement("div");
        item.className = `history-item ${m instanceof IngresoVenta ? "history-sale" : "history-loss"}`;

        const textos = document.createElement("div");
        const resumen = document.createElement("strong");
        resumen.textContent = m.getResumen();
        const fecha = document.createElement("span");
        fecha.className = "history-date";
        fecha.textContent = new Date(m.fechaHora).toLocaleString("es-CR");
        textos.append(resumen, fecha);

        const btnDelMov = document.createElement("button");
        btnDelMov.type = "button";
        btnDelMov.className = "delete-flavor-btn";
        btnDelMov.setAttribute("aria-label", "Eliminar movimiento");
        btnDelMov.textContent = "✕";
        btnDelMov.addEventListener("click", () => {
          el("lblTituloConfirmarMov").textContent = "Eliminar Movimiento";
          el("lblMensajeConfirmarMov").textContent = `¿Deseas eliminar este movimiento?\n\n${m.getResumen()}`;
          accionConfirmarMov = () => {
            gestor.eliminarMovimiento(indiceReal);
            gestor.guardar();
            refrescarUI();
            renderizarModalHistorial();
            mostrarBanner("Movimiento eliminado del historial.", "warn");
          };
          el("modalConfirmarMov").classList.remove("hidden");
        });

        item.append(textos, btnDelMov);
        cont.appendChild(item);
      }
    }
  };

  el("btnHistorial").addEventListener("click", () => {
    renderizarModalHistorial();
    el("modalHistorial").classList.remove("hidden");
  });
  el("btnCerrarHistorial").addEventListener("click", () => el("modalHistorial").classList.add("hidden"));

  el("btnVaciarHistorial").addEventListener("click", () => {
    if (!gestor.movimientos.length) return;
    el("lblTituloConfirmarMov").textContent = "Vaciar Historial";
    el("lblMensajeConfirmarMov").textContent =
      "¿Seguro que deseas borrar todos los movimientos?\nIngresos, pérdidas y balance volverán a ₡0.";
    accionConfirmarMov = () => {
      gestor.limpiarMovimientos();
      gestor.guardar();
      refrescarUI();
      renderizarModalHistorial();
      mostrarBanner("Historial de movimientos vaciado.", "warn");
    };
    el("modalConfirmarMov").classList.remove("hidden");
  });

  el("btnCancelarConfirmarMov").addEventListener("click", () => {
    accionConfirmarMov = null;
    el("modalConfirmarMov").classList.add("hidden");
  });

  el("btnAceptarConfirmarMov").addEventListener("click", () => {
    const fn = accionConfirmarMov;
    accionConfirmarMov = null;
    el("modalConfirmarMov").classList.add("hidden");
    if (fn) fn();
  });

  el("btnExportarCsv").addEventListener("click", () => {
    const csv = repo.generarCsvMovimientos(gestor.movimientos);
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "movimientos.csv";
    a.click();
    URL.revokeObjectURL(url);
  });

  el("btnCerrarAviso").addEventListener("click", () => el("modalAviso").classList.add("hidden"));

  el("btnCancelarEliminar").addEventListener("click", () => {
    saborPendienteEliminar = null;
    el("modalEliminarSabor").classList.add("hidden");
  });

  el("btnConfirmarEliminar").addEventListener("click", () => {
    if (!saborPendienteEliminar) return;
    try {
      const eliminado = saborPendienteEliminar;
      gestor.eliminarSabor(eliminado);
      gestor.guardar();
      if (saborSeleccionado && saborSeleccionado.toLowerCase() === eliminado.toLowerCase()) {
        saborSeleccionado = null;
      }
      saborPendienteEliminar = null;
      el("modalEliminarSabor").classList.add("hidden");
      refrescarUI();
      mostrarBanner(`Sabor eliminado del inventario: ${eliminado}`, "warn");
    } catch (err) {
      el("modalEliminarSabor").classList.add("hidden");
      mostrarAviso("No se pudo eliminar", err.message);
    }
  });
});
