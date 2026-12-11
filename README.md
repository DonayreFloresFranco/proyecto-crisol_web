# Crisol Empresas

Portal web B2B para gestionar solicitudes de cotización corporativas, cotizaciones, pedidos y su seguimiento. Implementa CU01–CU13 del documento funcional en un monolito modular Spring Boot y una SPA React. La aplicación usa PostgreSQL y no se conecta a los sistemas corporativos reales de Librerías Crisol.

## Stack y arquitectura

- Backend: Java 21, Spring Boot 3.5.16, Spring MVC, Spring Security, Spring Data JPA, Bean Validation y Flyway.
- Persistencia: PostgreSQL; Hibernate `ddl-auto: validate`, Flyway `clean-disabled` y transacciones Spring.
- Frontend: React 19.3.1, React Router 7.18.7, Vite 8.4.2 y Bootstrap 5.3.9; Fetch nativo conecta con la API.
- Pruebas: JUnit 5, Mockito, MockMvc y Failsafe para PostgreSQL; Vitest y Testing Library para React.

Backend organizado por módulos en `src/main/java/pe/edu/utp/crisol` (`acceso`, `catalog`, `solicitud`, `cotizacion`, `pedido`, `historial`, `reportes`, `config`, `common`). Migraciones en `src/main/resources/db/migration`, pruebas Java en `src/test/java`. Frontend en `frontend/src`, con `api`, `features` y `styles`.

## Requisitos

- JDK 21.
- PostgreSQL local; `psql` para crear rol y bases.
- Node.js 20.19+ o 22.12+ y npm 11 (desarrollo: Node 24.21.0).
- Los comandos `*.cmd` son para Windows PowerShell; adapte los comandos a su shell si corresponde.

## PostgreSQL y configuración local

Cree un rol de aplicación y dos bases independientes:

```sql
CREATE ROLE crisol_app LOGIN;
\password crisol_app
CREATE DATABASE crisol_empresas OWNER crisol_app;
CREATE ROLE crisol_test LOGIN;
\password crisol_test
CREATE DATABASE crisol_empresas_test OWNER crisol_test;
```

En la terminal donde ejecutará el backend, defina las variables (`.env.example` es referencia y no se carga automáticamente):

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/crisol_empresas'
$env:DB_USER = 'crisol_app'
$env:DB_PASSWORD = Read-Host 'Contraseña local de PostgreSQL'
```

Flyway aplica `V0_1` a `V5_1`: línea base técnica, acceso, catálogo, historial, solicitudes, cotizaciones, pedidos y ajuste del tipo de RUC. Las tablas/relaciones las definen las migraciones; Hibernate valida el mapeo. Los únicos datos semilla son los cuatro roles oficiales. No se crean empresas, productos, usuarios ni contraseñas por defecto.

### Administrador inicial

Para crear el primer administrador:

```powershell
$env:INITIAL_ADMIN_EMAIL = Read-Host 'Correo del administrador inicial'
$env:INITIAL_ADMIN_PASSWORD = Read-Host 'Contraseña segura (12 a 72 bytes UTF-8)'
```

El inicializador solo crea una cuenta si aún no existe ADMINISTRADOR. Normaliza correo, guarda contraseña con BCrypt y es idempotente. Las variables no actualizan una cuenta existente. El administrador registra empresas y cuentas desde CU02; las contraseñas temporales se muestran una vez al crear usuarios y se comunican manualmente.

## Ejecutar la aplicación

Desde la raíz, con `DB_*` configuradas:

```powershell
.\mvnw.cmd spring-boot:run
```

En otra terminal:

```powershell
cd frontend
npm.cmd ci
npm.cmd --script-shell=powershell.exe run dev
```

Frontend: `http://localhost:5173`; API: `http://localhost:8080/api/v1`. Vite reenvía `/api` al backend. Para cambiar el destino, defina `$env:VITE_API_TARGET` antes de iniciar Vite. En despliegue detrás de TLS, active el perfil `prod` para cookie de sesión `Secure`.

## Funcionalidades P1–P6

| Entrega | Casos de uso | Funcionalidad |
| --- | --- | --- |
| P1 | CU01–CU02 | Sesión y administración de empresas y usuarios: crear, editar y desactivar. |
| P2 | CU03 | Catálogo: lectura y mantenimiento por asesor. |
| P3 | CU04–CU06 | Cliente registra solicitudes y consulta seguimiento; asesor evalúa y agrega observaciones. |
| P4 | CU07–CU09 | Asesor crea/envía cotizaciones y versiones; cliente acepta, rechaza o pide cambios. |
| P5 | CU10–CU11 | Responsable genera pedidos sin duplicar la cotización aceptada y actualiza su estado. |
| P6 | CU05, CU12–CU13 | Seguimiento de solicitudes/cotizaciones/pedidos, historial cronológico e informes por periodo/estado. |

CU05 permite al cliente consultar solicitudes y su seguimiento; las vistas de cotización y pedido muestran recursos de su empresa. CU12 es una API transversal para historial de solicitudes, cotizaciones y pedidos. CU13 reporta solicitudes, cotizaciones y pedidos.

## Rutas y roles

| Rol | Rutas de la interfaz |
| --- | --- |
| `ADMINISTRADOR` | `/`, `/admin/clients` (CU02). |
| `ASESOR` | `/`, `/catalog` (CU03), `/requests` (CU06), `/quotes` (CU07/CU09), `/reports` (CU13). |
| `RESPONSABLE_PEDIDOS` | `/`, `/orders` (CU10/CU11), `/reports` (CU13). |
| `CLIENTE` | `/`, `/requests/new` (CU04), `/requests/mine` (CU05), `/quotes/mine` (CU08), `/orders/mine` (CU05). |
| Público | `/login`, `/health`. |

La API revalida todos los permisos. La identidad y empresa del cliente provienen de la sesión y el servidor comprueba pertenencia para solicitudes, cotizaciones, pedidos e historial. Rutas API desconocidas quedan denegadas.

## API REST

Prefijo `/api/v1`; las escrituras requieren CSRF y sesión autenticada.

| Método y ruta | Rol | Uso |
| --- | --- | --- |
| `GET /auth/csrf`, `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` | Público/sesión | CSRF, autenticación, cierre e identidad. |
| `GET /health` | Público | Estado de API y PostgreSQL. |
| `GET/POST /admin/clients`, `PUT /admin/clients/{id}`, `POST /admin/clients/{id}/deactivate` | ADMINISTRADOR | Empresas. |
| `GET/POST /admin/users`, `PUT /admin/users/{id}`, `POST /admin/users/{id}/deactivate` | ADMINISTRADOR | Usuarios. El PUT actualiza nombre, correo, rol y empresa aplicable, preservando la contraseña y el estado. |
| `GET/POST /catalog/products`, `PUT /catalog/products/{id}`, `PATCH /catalog/products/{id}/availability` | ASESOR (lectura también CLIENTE) | Catálogo. |
| `POST /requests`, `GET /requests/mine`, `GET /requests/mine/{id}`, `GET /requests/mine/{id}/tracking` | CLIENTE | Registro y seguimiento propio. |
| `GET /requests`, `GET /requests/{id}`, `POST /requests/{id}/start-evaluation`, `/evaluate`, `/observations` | ASESOR | Evaluación de solicitudes. |
| `GET/POST /quotes`, `GET /quotes/{id}`, `PUT /quotes/{id}`, `POST /quotes/{id}/send`, `/versions`, `/reject-changes` | ASESOR | Cotizaciones; también `GET /quotes/requests/evaluated` y `/quotes/change-requests`. |
| `GET /quotes/mine`, `GET /quotes/mine/{id}`, `POST /quotes/{id}/respond` | CLIENTE | Cotizaciones propias y respuesta. |
| `GET /orders/accepted-quotes`, `GET /orders/accepted-quotes/{id}`, `POST /orders/from-quote/{idQuote}`, `GET /orders`, `GET /orders/{id}`, `PATCH /orders/{id}/status` | RESPONSABLE_PEDIDOS | Pedidos. |
| `GET /orders/mine`, `GET /orders/mine/{id}` | CLIENTE | Pedidos propios. |
| `GET /history/{tipoEntidad}/{idEntidad}` | ASESOR, RESPONSABLE_PEDIDOS, CLIENTE | Historia de `SOLICITUD`, `COTIZACION` o `PEDIDO`; `desde`/`hasta` ISO date-time opcionales. El cliente solo accede a recursos de su empresa. |
| `GET /reports/requests`, `/reports/quotes`, `/reports/orders` | ASESOR, RESPONSABLE_PEDIDOS | Requieren `desde` y `hasta` ISO date; `estado` es opcional. |

## Seguridad y limitaciones

La autenticación usa sesión de servidor, cookie HttpOnly/SameSite=Lax, protección CSRF y rotación de sesión al autenticar. El backend refresca el rol y estado desde PostgreSQL en cada petición autenticada; una desactivación invalida la sesión en su siguiente petición. No se usa JWT, HTTP Basic ni almacenamiento persistente del token en navegador. En producción, cookie Secure requiere TLS. Las contraseñas usan BCrypt y no salen en respuestas de consulta/actualización.

Es una implementación académica: no integra sistemas corporativos reales de Crisol, no envía correos automáticamente y no procesa pagos ni ofrece una pasarela real. Los productos y operaciones deben cargarse por los usuarios autorizados; no hay datos ficticios sembrados.

## Pruebas y build

Backend unitarias/web:

```powershell
.\mvnw.cmd test
```

Frontend y build de producción, desde `frontend`:

```powershell
npm.cmd --script-shell=powershell.exe test
npm.cmd --script-shell=powershell.exe run build
```

Las pruebas de integración usan Failsafe y limpian tablas de negocio de la base de prueba. Configure en la terminal backend:

```powershell
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/crisol_empresas_test'
$env:TEST_DB_USER = 'crisol_test'
$env:TEST_DB_PASSWORD = Read-Host 'Contraseña de PostgreSQL de pruebas'
$env:ALLOW_DESTRUCTIVE_TEST_DB = 'true'
```

El perfil aborta antes de conectar si falta la habilitación explícita, si el host no es localhost/loopback, si la base no es exactamente `crisol_empresas_test`, si la URL incluye credenciales o si el rol no es el `crisol_test` dedicado. Use una instancia local aislada con datos descartables. Ejecute desde la raíz:

```powershell
.\mvnw.cmd -Ppostgres-integration verify
```

El perfil integra arranque real, Flyway, Hibernate, sesión/autorización y flujos de acceso, catálogo, solicitudes, cotizaciones y pedidos. Si faltan `TEST_DB_*` o `ALLOW_DESTRUCTIVE_TEST_DB=true`, falla intencionalmente. `mvn test` no valida PostgreSQL.

## Evidencias para presentación

Prepare capturas de acceso/cierre; administración de empresas y usuarios (incluida edición de rol); catálogo; solicitud y seguimiento; cotización/respuesta; pedido/cambio de estado; historial cronológico; e informes filtrados. Acompañe con resultados de pruebas frontend/backend y, si se ejecutó, el log del perfil PostgreSQL. Identifique claramente los datos de prueba y no los presente como operaciones reales.
