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
| `dev` | Desarrollo: muestra el SQL y los logs en nivel DEBUG. |
| `demo` | Carga las cuentas administrador `12345678` y `01234567`, cuya contraseña es `DEMO_ADMIN_PASSWORD`, además de un producto y un pedido de ejemplo. **No usar en producción.** |
| `test` | Lo usan las pruebas automáticas (H2 en memoria). |

Se activan con `SPRING_PROFILES_ACTIVE`, por ejemplo `SPRING_PROFILES_ACTIVE=demo`.

## Variables de entorno

| Variable | Por defecto | Descripción |
|----------|-------------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/Proyecto_HDesarrollo` | Conexión a PostgreSQL. |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | Usuario de la base de datos. |
| `SPRING_DATASOURCE_PASSWORD` | *(vacío)* | Contraseña de la base de datos. |
| `SERVER_PORT` | `8080` | Puerto HTTP de la aplicación. |
| `ADMIN_INICIAL_DNI` / `ADMIN_INICIAL_PASSWORD` | *(vacío)* | Primer administrador (ver arriba). |
| `DEMO_ADMIN_PASSWORD` | *(vacío)* | Solo con el perfil `demo`. |
| `SESSION_COOKIE_SECURE` | `false` | `true` cuando se sirve por HTTPS. |
| `SPRING_JPA_SHOW_SQL` | `false` | Muestra las consultas SQL en el log. |

## Base de datos y migraciones

El esquema lo gestiona **Flyway** (`src/main/resources/db/migration`) y Hibernate no crea ni altera tablas (`ddl-auto=none`).

- Para cambiar el esquema, añade un archivo nuevo `V<n>__descripcion.sql`. Nunca edites una migración ya aplicada.
- Las bases creadas por versiones antiguas con `ddl-auto=update` se adoptan solas (`baseline-on-migrate`).

## Escáner QR y HTTPS

Los navegadores solo permiten usar la cámara en **HTTPS** o en `localhost`. Para escanear desde un móvil u otro equipo, publica la aplicación detrás de un proxy inverso con HTTPS (Nginx, Caddy, Traefik…) y define `SESSION_COOKIE_SECURE=true`. La aplicación ya respeta las cabeceras `X-Forwarded-*`.

El lector usa la API nativa `BarcodeDetector` cuando el navegador la tiene. Si no (Firefox, Safari, Chrome o Edge en Windows y Linux), carga automáticamente la librería incluida `html5-qrcode`.

## API y documentación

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
