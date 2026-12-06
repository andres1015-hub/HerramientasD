# HerramientasD

Aplicación web para gestionar **inventario, pedidos (paquetes) y su seguimiento con códigos QR**.
Está hecha con Spring Boot 4 y vistas Thymeleaf renderizadas en el servidor, con PostgreSQL como base de datos.

## Funcionalidades

- **Inicio de sesión y registro** por DNI, con roles y una sola sesión activa por usuario.
- **Catálogo de productos**: búsqueda, filtros por tipo y estado, y alertas de stock bajo.
- **Gestión de productos** (administrador): alta, edición, activar o desactivar, y entradas, salidas y ajustes de stock.
- **Empaquetador**: arma un pedido con varios productos, descuenta el stock y genera un QR por cada línea. El número de pedido se asigna automáticamente (`PED-000123`).
- **Pedidos**: estados `Enviado` → `Recibido` / `Cancelado` (al cancelar se devuelve el stock), y **escáner QR con cámara**.
- **Movimientos de stock** y **auditoría** de todas las operaciones.
- **Panel** con indicadores y **exportación a CSV** de productos, pedidos y movimientos.
- **API REST** documentada con OpenAPI/Swagger, protegida por sesión y CSRF.

## Roles

| Rol | Puede |
|-----|-------|
| `ADMINISTRADOR` | Todo: usuarios, productos, stock, pedidos de todos, auditoría, reportes y CSV. |
| `USER` | Empaquetador, escáner QR, ver el catálogo y **solo sus propios** pedidos. |
| `PROVEEDOR` | Ver el catálogo y los pedidos, y gestionar su cuenta. No empaqueta ni escanea. |

El registro público solo permite crear cuentas `USER` o `PROVEEDOR`. El primer administrador se crea como se explica abajo.

## Requisitos

- **Docker** y Docker Compose, o bien:
- **Java 21** y **PostgreSQL 16** para ejecutar sin Docker. Maven viene incluido en el proyecto (`mvnw`).

## Puesta en marcha con Docker (recomendado)

1. Crea tu archivo de configuración y completa las contraseñas:

   ```bash
   cp .env.example .env
   ```

   Como mínimo define `POSTGRES_PASSWORD`, `ADMIN_INICIAL_DNI` (8 dígitos) y `ADMIN_INICIAL_PASSWORD` (12 a 100 caracteres).

2. Levanta la base de datos y la aplicación:

   ```bash
   docker compose up -d --build
   ```

3. Abre <http://localhost:8080> e inicia sesión con el DNI y la contraseña del administrador inicial.

pgAdmin es opcional (define `PGADMIN_PASSWORD` en `.env`): `docker compose --profile herramientas up -d`, y luego <http://localhost:5050>.

## Despliegue en producción (servidor con Docker)

Pensado para un VPS (DigitalOcean, Hetzner, Contabo…) con Docker instalado. El perfil `produccion` añade **Caddy**, que obtiene y renueva solo el certificado HTTPS, y un servicio de **copias diarias** de la base de datos.

1. **Dominio:** crea un registro DNS de tipo `A` que apunte tu dominio (o subdominio) a la IP del servidor, y abre los puertos 80 y 443.
2. **Código:** en el servidor, `git clone` del repositorio y `cp .env.example .env`.
3. **Configuración** en `.env`:

   | Variable | Valor |
   |----------|-------|
   | `POSTGRES_PASSWORD` | una contraseña larga y aleatoria |
   | `ADMIN_INICIAL_DNI` / `ADMIN_INICIAL_PASSWORD` | el primer administrador |
   | `DOMINIO` | `herramientas.midominio.com` |
   | `APP_URL_PUBLICA` | `https://herramientas.midominio.com` |
   | `SESSION_COOKIE_SECURE` | `true` |

4. **Arranque:**

   ```bash
   docker compose --profile produccion up -d --build
   ```

5. Abre `https://<tu dominio>`. El primer arranque puede tardar un minuto mientras Caddy obtiene el certificado.

Para **actualizar** a una versión nueva: `git pull` y repite el paso 4.

Qué queda protegido:

- PostgreSQL y la app solo escuchan en `127.0.0.1`; desde internet solo se entra por Caddy, con HTTPS.
- Swagger está apagado (`SWAGGER_ENABLED=false`).
- El login se bloquea 15 minutos tras 5 intentos fallidos con un mismo DNI, o tras 20 desde una misma IP.
- Las fechas se guardan en hora de Lima (`APP_ZONA_HORARIA`), aunque el servidor esté en UTC.
- Docker reinicia la app si deja de responder (`HEALTHCHECK` sobre `/actuator/health`).

**Copias de seguridad:** se guardan en `./backups` (una al arrancar y luego cada 24 h; se conservan `BACKUP_DIAS` días). Conviene copiarlas también fuera del servidor. Para restaurar una:

```bash
gunzip -c backups/herramientasd_AAAA-MM-DD_HHMM.sql.gz | docker compose exec -T postgres-db psql -U postgres -d Proyecto_HDesarrollo
```

### Render (recomendado para empezar)

El repositorio incluye un *Blueprint* (`render.yaml`) que crea la base de datos PostgreSQL y la aplicación de una vez:

1. Entra en <https://dashboard.render.com> e inicia sesión con GitHub.
2. **New → Blueprint** y elige este repositorio (rama `main`).
3. Render pide `ADMIN_INICIAL_DNI` (8 dígitos) y `ADMIN_INICIAL_PASSWORD` (mínimo 8 caracteres): son los datos del primer administrador.
4. Pulsa **Apply**. La primera compilación tarda unos minutos; cuando el servicio `herramientasd` aparezca como *Live*, abre su URL `https://herramientasd….onrender.com` e inicia sesión con ese DNI.

No hace falta configurar nada más: la app toma la conexión de la base de datos (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`), la URL pública de los QR (`RENDER_EXTERNAL_URL`) y el puerto (`PORT`) que pone Render, y como Render ya sirve por HTTPS, la cámara del escáner funciona en el móvil. Cada `push` a `main` vuelve a desplegar.

Limitaciones del plan gratuito:

- La app se **duerme** tras ~15 minutos sin visitas; la siguiente visita tarda alrededor de un minuto en responder.
- La base de datos gratuita **caduca a los 30 días** y no tiene copias de seguridad. Para uso real, cambia la base de datos a un plan de pago en el panel (o exporta los datos antes con `pg_dump`).
- Si usas un dominio propio, añade en el panel `APP_URL_PUBLICA=https://tu-dominio` para que los QR lo usen.

### Otras plataformas gestionadas (Railway…)

Usan el `Dockerfile` directamente y ponen ellas el HTTPS y la base de datos. Define en su panel:

- la base de datos con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`, o por piezas con `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD`;
- `APP_URL_PUBLICA` (la URL `https://` que te asignen);
- `SESSION_COOKIE_SECURE=true` y `FORWARD_HEADERS_STRATEGY=framework`;
- `ADMIN_INICIAL_DNI` y `ADMIN_INICIAL_PASSWORD`.

La app respeta la variable `PORT` que inyectan estas plataformas.

## Ejecución sin Docker

Con PostgreSQL corriendo y la base `Proyecto_HDesarrollo` creada:

```bash
# Linux / macOS
export SPRING_DATASOURCE_PASSWORD=tu-contrasena
export ADMIN_INICIAL_DNI=12345678
export ADMIN_INICIAL_PASSWORD=una-contrasena-larga
./mvnw spring-boot:run
```

```powershell
# Windows (PowerShell)
$env:SPRING_DATASOURCE_PASSWORD = "tu-contrasena"
$env:ADMIN_INICIAL_DNI = "12345678"
$env:ADMIN_INICIAL_PASSWORD = "una-contrasena-larga"
.\mvnw.cmd spring-boot:run
```

## Primer administrador

Al arrancar, `Config/AdministradorInicial` comprueba si existe algún `ADMINISTRADOR` activo:

- Si **no existe** y están definidas `ADMIN_INICIAL_DNI` y `ADMIN_INICIAL_PASSWORD`, lo crea. Si ese DNI ya era una cuenta, la promueve a administrador.
- Si **ya existe**, no hace nada y **nunca** cambia contraseñas.

Después del primer arranque puedes quitar `ADMIN_INICIAL_PASSWORD` del entorno.

## Perfiles

| Perfil | Uso |
|--------|-----|
| *(ninguno)* | Producción. No crea datos de ejemplo y no muestra el SQL. |
| `dev` | Desarrollo: muestra el SQL, los logs en nivel DEBUG y activa Swagger. |
| `demo` | Carga las cuentas administrador `12345678` y `01234567`, cuya contraseña es `DEMO_ADMIN_PASSWORD`, además de un producto y un pedido de ejemplo. **No usar en producción.** |
| `test` | Lo usan las pruebas automáticas (H2 en memoria). |

Se activan con `SPRING_PROFILES_ACTIVE`, por ejemplo `SPRING_PROFILES_ACTIVE=demo`.

## Variables de entorno

| Variable | Por defecto | Descripción |
|----------|-------------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/Proyecto_HDesarrollo` | Conexión a PostgreSQL. |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | Usuario de la base de datos. |
| `SPRING_DATASOURCE_PASSWORD` | *(vacío)* | Contraseña de la base de datos. |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | *(vacío)* | Alternativa por piezas a `SPRING_DATASOURCE_*` (la usa Render). |
| `SERVER_PORT` / `PORT` | `8080` | Puerto HTTP de la aplicación. |
| `APP_URL_PUBLICA` | *(vacío; en Render, `RENDER_EXTERNAL_URL`)* | URL pública `https://…`; los QR la incluyen para abrirse con la cámara del móvil. |
| `APP_ZONA_HORARIA` | `America/Lima` | Zona horaria de las fechas guardadas. |
| `SWAGGER_ENABLED` | `false` | Activa `/swagger-ui.html` y `/v3/api-docs`. |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75` | Opciones de la JVM en el contenedor. |
| `DOMINIO` | *(vacío)* | Solo con el perfil `produccion`: dominio para el HTTPS de Caddy. |
| `APP_BIND` | `127.0.0.1` | Interfaz donde Docker publica la app (`0.0.0.0` = toda la red). |
| `BACKUP_DIAS` | `14` | Días que se conservan las copias de la base de datos. |
| `ADMIN_INICIAL_DNI` / `ADMIN_INICIAL_PASSWORD` | *(vacío)* | Primer administrador (ver arriba). |
| `DEMO_ADMIN_PASSWORD` | *(vacío)* | Solo con el perfil `demo`. |
| `SESSION_COOKIE_SECURE` | `false` | `true` cuando se sirve por HTTPS. |
| `FORWARD_HEADERS_STRATEGY` | `native` | `framework` en plataformas con proxy propio (Render). |
| `SPRING_JPA_SHOW_SQL` | `false` | Muestra las consultas SQL en el log. |

## Base de datos y migraciones

El esquema lo gestiona **Flyway** (`src/main/resources/db/migration`) y Hibernate no crea ni altera tablas (`ddl-auto=none`).

- Para cambiar el esquema, añade un archivo nuevo `V<n>__descripcion.sql`. Nunca edites una migración ya aplicada.
- Las bases creadas por versiones antiguas con `ddl-auto=update` se adoptan solas (`baseline-on-migrate`).

## Escáner QR y HTTPS

Los navegadores solo permiten usar la cámara en **HTTPS** o en `localhost`. En producción, el perfil `produccion` (Caddy) da HTTPS automático. Si usas otro proxy inverso (Nginx, Traefik…), la aplicación ya respeta las cabeceras `X-Forwarded-*`.

Hay dos formas de leer el QR de un pedido:

- **Escáner de la app** (Pedidos → «Escanear QR con cámara»): funciona con los QR nuevos y con los antiguos.
- **Cámara normal del móvil o Google Lens:** con `APP_URL_PUBLICA` definida, el QR contiene el enlace completo (`https://…/operaciones/paquetes?detalle=…&recepcion=1`). Si no hay sesión iniciada, pide el login y luego abre el pedido.

**Confirmar la recepción.** Leer el QR nunca marca el pedido por sí solo: abre una ventana que pide confirmar.

- Solo **quien hizo el pedido** puede confirmarlo como `Recibido`; ni siquiera un administrador puede hacerlo en su nombre.
- Los demás ven un aviso del estado del pedido. El administrador sí puede cancelarlo.
- En la API, `POST /api/detalle/qr/recibir` exige `"confirmado": true` y aplica la misma regla.

El lector usa la API nativa `BarcodeDetector` cuando el navegador la tiene. Si no (Firefox, Safari, Chrome o Edge en Windows y Linux), carga automáticamente la librería incluida `html5-qrcode`.

## API y documentación

Swagger está apagado por defecto. Se activa con el perfil `dev` o con `SWAGGER_ENABLED=true`:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Salud: <http://localhost:8080/actuator/health>

La API (`/api/...` y `/api/v1/...`) usa la misma sesión que la web y exige el token CSRF en las peticiones que modifican datos. Las navegaciones directas desde la barra de direcciones se bloquean.

## Pruebas

```bash
./mvnw test
```

Las pruebas usan H2 en memoria (perfil `test`) y no necesitan PostgreSQL. GitHub Actions las ejecuta en cada push y pull request (`.github/workflows/ci.yml`).

## Estructura

```
src/main/java/com/example/ProyectoDesarrollo/
├── Config/        Arranque: administrador inicial, datos demo, OpenAPI, request id
├── Controllers/   Controladores web (Thymeleaf) y API/ (REST)
├── DTO/           Objetos de entrada y salida
├── Exceptions/    Errores de negocio y manejadores globales (web y API)
├── Models/        Entidades JPA
├── Repositories/  Repositorios Spring Data
├── Security/      Spring Security y filtros
├── Services/      Lógica de negocio y permisos (@PreAuthorize)
└── Util/          CSV y paginación
src/main/resources/
├── db/migration/  Migraciones Flyway
├── static/        CSS y JavaScript
└── templates/     Vistas Thymeleaf
```
