# Prompt para Codex — Rediseño visual con más vida (HerramientasD)

La funcionalidad del PR #25 (`frontend-diseno-dinamico` → `main`) está bien, pero **visualmente se ve demasiado simple**: fondo beige plano, todo en un solo verde, tarjetas de solo texto, 10 enlaces sueltos en la cabecera y el mismo subtítulo en todas las páginas. Quiero un frontend **vivo, colorido, moderno y llamativo** para presentarlo en clase, sin romper nada de lo que ya funciona.

## 0. Rama y reglas

- Sigue en la **misma rama `frontend-diseno-dinamico`** del repo `andres1015-hub/HerramientasD` (`git pull` primero). Los commits nuevos actualizan el PR #25 automáticamente.
- **No hagas merge**, ni `gh pr merge` ni auto-merge, ni push a `main` o `develop-2`, ni `--force`. El merge lo confirmo yo en clase.
- Alcance: `templates/**`, `static/css/**`, `static/js/**`, `static/img/**` (nuevo) y, solo si hace falta, cambios mínimos de *modelo de vista* en `OperacionesWebController`, por ejemplo pasar `usuarioActual`, `titulo` o `subtitulo` al modelo. **No toques** servicios, entidades, DTOs, enums, seguridad, migraciones ni `qr-scanner.js` / `html5-qrcode.min.js`.
- Sin CDNs (la demo puede ser sin internet). Íconos: SVG inline con los `<symbol>` que ya existen en `navegacion.html` (añade los que falten). Fuente: si puedes descargar **Plus Jakarta Sans** o **Inter** (licencia OFL) en `static/fonts/` con `@font-face`, úsala; si no, deja la pila del sistema.
- Mantén CSRF (`th:action`), accesibilidad (contraste AA, foco visible, objetivos ≥44 px) y `prefers-reduced-motion`. **El contenido debe verse aunque el JS falle**: nada puede quedar en `opacity:0` por defecto. Anima solo si JS añade la clase `.js-anim` a `<html>`, y usa `fill: 'both'` con duración corta.

## 1. Sistema visual nuevo (tokens en `legacy.css` / `:root`)

Conserva el verde como marca y añade acentos con significado:

```
--brand-900:#0f2a20; --brand-800:#163b2d; --brand-700:#1f513e; --brand-600:#285442; --brand-500:#2f7a5a;
--brand-300:#7cc6a0; --brand-100:#dff3e8; --brand-50:#f1faf5;
--accent-amber:#f0a83a;  /* alertas de stock / pendiente */
--accent-coral:#e2654b;  /* agotado / cancelado / peligro */
--accent-sky:#3b8fd9;    /* enviado / información */
--accent-violet:#7b61d1; /* usuarios / auditoría */
--paper:#f4f6f3; --surface:#ffffff; --ink:#17221d; --muted:#5b6862; --rule:#e2e7e3;
--radius-sm:8px; --radius:14px; --radius-lg:22px;
--shadow-sm:0 1px 2px rgb(16 40 30/.06),0 1px 1px rgb(16 40 30/.04);
--shadow-md:0 8px 24px rgb(16 40 30/.08),0 2px 6px rgb(16 40 30/.05);
--shadow-lg:0 20px 48px rgb(16 40 30/.14);
--ease-out:cubic-bezier(.23,1,.32,1);
```

- Fondo de página con un degradado sutil (`radial-gradient` verde muy claro en la esquina superior + `--paper`).
- Tarjetas: fondo blanco, `--radius`, `--shadow-sm`, y en hover `translateY(-3px)` + `--shadow-md` (200 ms `--ease-out`).
- Botones: radio de 10 px, primario con degradado `--brand-600 → --brand-500`, efecto `scale(.97)` al presionar e ícono a la izquierda. El secundario lleva borde y hover con tinte `--brand-50`.
- Inputs: radio de 10 px, fondo blanco y foco con anillo `0 0 0 4px var(--brand-100)` más borde `--brand-500`. Agrega íconos dentro de los inputs de búsqueda.
- **Pills de estado** reutilizables (`.pill .pill--sky|green|coral|amber|violet|gray`) con punto de color. Úsalas en todas las páginas para Activo/Inactivo, Enviado/Recibido/Cancelado, roles y stock.
- **Etiquetas amigables para los enums**: en las vistas no muestres el valor crudo. `ACTIVO`→"Activo", `INNACTIVO`→"Inactivo" (el enum del backend tiene esa errata; **no lo renombres**, solo traduce en la vista), `ELIMINADO`→"Eliminado", `ADMINISTRADOR`→"Administrador", etc. Hazlo con un fragmento `fragments/ui :: estado(valor)` o con `th:switch`.

## 2. Estructura: barra lateral en vez de 10 enlaces en fila

Reemplaza la cabecera horizontal de `fragments/navegacion.html` (cuando hay sesión) por un **layout con sidebar**:

- Sidebar fija a la izquierda (260 px) con fondo `--brand-900` y texto claro. Arriba va el logo: un ícono de caja dentro de un cuadrado redondeado con degradado, más "HerramientasD / Gestión interna".
- Enlaces con ícono SVG, agrupados con títulos pequeños:
  - **Operación:** Inicio, Empaquetador, Consultar QR, Paquetes
  - **Inventario:** Catálogo, Nuevo producto, Movimientos
  - **Administración:** Usuarios, Auditoría
  - Respeta los mismos `sec:authorize` de hoy.
- El enlace activo lleva un fondo `rgb(255 255 255/.08)`, una barra de 3 px `--brand-300` a la izquierda (animada) y el ícono en `--brand-300`.
- Abajo va la **tarjeta de usuario**: avatar con iniciales (círculo con degradado), nombre, pill de rol, enlace "Mi cuenta" y botón "Cerrar sesión" (form POST con CSRF). Pasa `usuarioActual` (nombre, apellido, rol) desde el controlador o usa `#authentication`.
- **Topbar** dentro del contenido con breadcrumb (`Operación / Catálogo`), un buscador global opcional y la fecha de hoy.
- Por debajo de 1024 px, la sidebar se convierte en un **drawer**: botón hamburguesa, overlay, `aria-expanded`, cierre con `Esc` y con clic fuera.
- Las páginas públicas (`/`, login, registro) siguen sin sidebar.

## 3. Cabecera de cada página (hero)

En `operaciones.html` sustituye el `h1` con ternarios encadenados y el subtítulo repetido "Consulta y administra tu operación." por:

- Un **banner hero** con degradado `--brand-800 → --brand-600`, formas decorativas (círculos o cuadros semitransparentes con CSS o SVG), un eyebrow, un título grande en blanco y un subtítulo **distinto por sección** que venga del controlador. Por ejemplo, panel: "Hola, {nombre}. Este es el pulso de tu operación hoy." y empaquetador: "Elige productos, revisa el total y genera los QR."
- A la derecha del hero, las **acciones principales** de la página: en Catálogo, "Nuevo producto"; en Paquetes, "Exportar CSV"; en el panel, "Preparar pedido".
- Quita el enlace "Inicio" suelto de la derecha porque ya está en la sidebar.

## 4. Página por página

**Panel (dashboard):**
- KPIs como tarjetas con un **ícono en círculo de color** según su significado:
  - Activos: verde
  - Inactivos: gris
  - Agotados: coral
  - Stock bajo: ámbar
  - Unidades: sky
  - Valor del inventario: violeta
  - Monto de paquetes: verde
- Cada KPI muestra el número grande con count-up, la etiqueta en minúsculas legibles (no todo en mayúsculas) y una barra o mini-indicador.
- La tarjeta destacada (valor del inventario) va con fondo en degradado de marca.
- "Usuarios por estado" y "Paquetes por estado": convierte las listas en **gráfico de dona con `conic-gradient`** + leyenda con pills y porcentajes.
- "Productos destacados": **barras horizontales** proporcionales a las unidades, con el nombre y el valor.
- Fila de **accesos rápidos**: tarjetas con ícono para Preparar pedido, Escanear QR, Nuevo producto y Ver paquetes.

**Catálogo (`productos.html`):**
- **Une los dos buscadores** ("Buscar por nombre" del servidor y "Buscar en esta página" del cliente) en un solo input con ícono, que filtra al instante y envía al servidor con Enter.
- Filtros en una barra compacta: selects como chips y "Bajo el mínimo" como toggle switch.
- Tarjeta de producto con:
  - Cabecera de color según el **tipo**: color derivado del nombre del tipo, con 6 tonos fijos.
  - Avatar con la inicial del producto, nombre y precio grande.
  - Pill de estado.
  - **Barra de stock** (stock vs mínimo ×3) en verde, ámbar o coral.
  - Acciones como íconos con tooltip.
- **Toggle de vista cuadrícula / lista**, guardado en `localStorage`.
- Estado vacío ilustrado: SVG simple de caja + texto + CTA.

**Nuevo producto (`gestion-productos.html`):** formulario en tarjeta a la izquierda y **vista previa en vivo** a la derecha con el mismo estilo de la tarjeta del catálogo (color por tipo, barra de stock), que se anima al escribir. Agrupa en secciones con ícono: "Datos", "Precio y stock".

**Empaquetador:**
- Layout de **dos columnas**. A la izquierda, buscador único + lista de productos como filas o tarjetas con avatar, stock en pill y stepper `−`/`+` grande; la fila se resalta con borde `--brand-500` cuando cantidad > 0.
- A la derecha, un **panel "Tu pedido" sticky**. Contiene:
  - El número de pedido.
  - Las líneas añadidas, que aparecen con animación.
  - El subtotal por línea y el total grande con count-up.
  - La tarjeta "Se enviará a" con ícono de pin y el enlace "Cambiar ubicación".
  - El botón "Crear pedido" a todo lo ancho, que pasa de deshabilitado a activo con una transición clara.
- Indicador de pasos arriba: **1 Productos → 2 Revisar → 3 Crear**, que se marca según el estado del formulario.
- En móvil, el panel del pedido pasa a ser una barra inferior desplegable.

**Paquetes:**
- Pills de estado de color: Enviado sky, Recibido verde, Cancelado coral.
- Hover en filas, código de pedido en monoespaciado tipo "ticket", total alineado a la derecha y fecha relativa ("hace 2 h") con la exacta en `title`.
- El detalle se muestra como **timeline** de estados, con las líneas y la dirección de envío.
- Filtros en barra compacta y los rangos de fecha juntos.

**Consultar QR:**
- Tarjeta principal grande con un **marco de escaneo animado**: esquinas en `--brand-300` y una línea que sube y baja, solo si se permite el movimiento.
- Tres pestañas: "Código", "Imagen" y "Cámara". El escáner de cámara existente queda dentro de su pestaña **sin modificar `qr-scanner.js`**; solo cambia el contenedor y los estilos.
- Corrige el botón del formulario de código: dice "Aplicar filtros" y debe decir **"Consultar"**.
- El resultado se muestra como tarjeta con check animado.

**Mi cuenta:**
- **Cabecera de perfil**: avatar grande con iniciales, nombre completo, DNI y pill de rol.
- Debajo van tres tarjetas con ícono: "Ubicación de envío" (mapa estilizado decorativo en CSS + dirección + "Cambiar ubicación"), "Datos personales" y "Seguridad".
- Agrega un medidor de fuerza para la contraseña nueva y un botón mostrar/ocultar.

**Inicio público (`/`) y Login / Registro:**
- `/` sin sesión: **landing** con un hero a pantalla dividida.
  - A la izquierda: título grande ("Empaqueta, rastrea y controla tu inventario."), subtítulo y los CTAs "Iniciar sesión" y "Crear cuenta".
  - A la derecha: una **ilustración SVG propia** (cajas apiladas + código QR + flechas, en tonos de marca) con una animación flotante suave.
  - Debajo, tres tarjetas de características con ícono: Inventario en tiempo real, Pedidos con QR, Control por roles.
- Login:
  - El panel izquierdo va en degradado `--brand-900 → --brand-600` con la misma ilustración y 3 viñetas con check. El panel derecho lleva el formulario en una tarjeta con sombra.
  - El input de DNI tiene `inputmode="numeric"` y contador de 8 dígitos, y la contraseña tiene botón mostrar/ocultar.
  - El botón "Ingresar" muestra un spinner al enviar.
  - Los mensajes de error aparecen con un pequeño *shake*, solo si se permite el movimiento.
- Registro: mismo estilo que el login. Agrupa los campos en 2 columnas en escritorio.

## 5. Microinteracciones (en `ui.js`, sin librerías)

- Los mensajes flash se convierten en **toasts** arriba a la derecha con ícono, barra de progreso y cierre. Mantén `role="status"` y `role="alert"`.
- Ripple o *press* en botones, transición suave al cambiar de página (fade del `main`) y skeleton al enviar filtros.
- Tooltips accesibles en botones de solo ícono (`aria-label` + tooltip CSS).
- **Modo oscuro** opcional: botón en la topbar que alterna `data-theme="dark"` (guardado en `localStorage`) y respeta `prefers-color-scheme`. Todos los colores deben salir de tokens.
- Nada de animaciones largas: 150–300 ms en la interfaz y hasta 600 ms en el count-up. Todo se desactiva con `prefers-reduced-motion: reduce`.

## 6. Verificación

- `mvnw.cmd -q test` en verde.
- Levanta la app y revisa con el admin demo cada vista: `/`, `/login`, `/registro`, panel, catálogo (cuadrícula y lista), nuevo producto, empaquetador (añadir, total, crear), paquetes y detalle, QR (las 3 pestañas), mi cuenta, usuarios, movimientos y auditoría.
- Revisa a **375 px, 768 px, 1024 px y 1440 px**, en modo claro y oscuro, sin errores en la consola. Confirma que, con el JS desactivado, todo el contenido sigue visible y los formularios funcionan.
- `git diff origin/develop-2 --stat` no debe tocar archivos fuera del alcance.

## 7. Commits y push (sin merge)

Haz commits pequeños en español:
- `style(frontend): nuevo sistema de diseño con tokens, sombras y pills de estado`
- `feat(frontend): layout con barra lateral, topbar y drawer móvil`
- `feat(frontend): hero por sección y dashboard con KPIs, donas y barras`
- `feat(frontend): catálogo con tarjetas por tipo, barra de stock y vista lista`
- `feat(frontend): empaquetador en dos columnas con resumen sticky y pasos`
- `feat(frontend): rediseño de QR, paquetes, mi cuenta, login, registro y landing`
- `feat(frontend): toasts, modo oscuro y microinteracciones`

Luego `git push` a `frontend-diseno-dinamico`. Agrega un comentario al PR #25 (`gh pr comment 25 --repo andres1015-hub/HerramientasD --body-file ...`) con el resumen del rediseño y capturas antes/después si puedes. **No hagas merge.** Pásame la URL del PR al terminar.
