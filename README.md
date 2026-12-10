# zaguan-inmobiliarias

Backend de la app de inmobiliarias. Java 21, Spring Boot 4, MySQL, MinIO.

MySQL, MinIO y Mailpit los levanta la app sola al arrancar (`spring-boot-docker-compose`): solo
hace falta tener Docker Desktop abierto. Mailpit atrapa los mails de desarrollo y los muestra en
`http://localhost:8025`. Si MySQL y MinIO ya estaban corriendo de antes, Spring no levanta
servicios nuevos: Mailpit se arranca una vez con `docker compose up -d mailpit`.

```
./mvnw spring-boot:run
```

Queda en `http://localhost:8080`.

Variables de entorno, todas con default para local: `DB_HOST`, `DB_PORT`, `DB_NAME`,
`DB_USER`, `DB_PASSWORD`, `MINIO_URL`, `MINIO_USER`, `MINIO_PASSWORD`, `MINIO_BUCKET`,
`CORS_ORIGINS`, `JWT_SECRET`, `JWT_EXPIRATION`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`,
`MAIL_PASSWORD`, `MAIL_FROM`, `CRM_ALERT_REMINDER_HOURS`, `CRM_ALERT_CHECK_INTERVAL_MS`,
`FRONTEND_URL`, `PASSWORD_RESET_EXPIRATION_MINUTES`, `SEED_ENABLED`, `SEED_PROPERTIES`,
`SEED_PEOPLE`, `SEED_PHOTOS_PER_PROPERTY`, `COOKIE_SECURE`, `COOKIE_SAME_SITE`,
`MINIO_PUBLIC_URL`, `RATE_LIMIT_LOGIN`, `RATE_LIMIT_PASSWORD_FORGOT`, `RATE_LIMIT_REGISTER`,
`RATE_LIMIT_AGENCY_SIGNUP`, `AGENCY_SIGNUP_NOTIFY_TO`, `BACKEND_URL`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME`,
`ADMIN_PHONE`.

- `JWT_SECRET`: mínimo 32 caracteres (256 bits); con menos, la app no arranca.
- `SEED_ENABLED`: carga datos de prueba al arrancar (`config/DataSeeder`), solo con la base vacía.
- `COOKIE_SECURE` / `COOKIE_SAME_SITE`: atributos de la cookie del login. En local `false` / `Lax`.
- `MINIO_PUBLIC_URL`: con qué dirección se arman las URLs de las fotos que ve el navegador. Por
  defecto, la misma que `MINIO_URL`. Hace falta cuando la app le habla a MinIO por una dirección
  interna (`http://minio:9000`) y el navegador por otra (`https://fotos.x.com`).
- `RATE_LIMIT_*`: intentos por IP en el login (10 cada 5 min), "olvidé mi contraseña" (5 cada
  15 min), el registro (10 por hora) y las solicitudes de cuenta (3 por hora, cuentan solo las
  que mandaron el mail). Pasado el límite, 429 con `Retry-After`.
- `AGENCY_SIGNUP_NOTIFY_TO`: a dónde llega el mail para verificar cada inmobiliaria que se da de
  alta sola (ver [Alta de inmobiliarias desde la web](#alta-de-inmobiliarias-desde-la-web)). Por
  defecto `zaguaninmobiliarias@gmail.com`.
- `BACKEND_URL`: la dirección pública de esta API. El link de ese mail apunta a
  `{BACKEND_URL}/api/agency-signup-requests/review`. En local, `http://localhost:8080`.

## Producción

Se arranca con `SPRING_PROFILES_ACTIVE=prod` (`application-prod.properties`). Ahí no hay
defaults para secretos ni direcciones: si falta una variable, la app no levanta. Hacen falta
`DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `MINIO_URL`, `MINIO_USER`, `MINIO_PASSWORD`,
`CORS_ORIGINS`, `JWT_SECRET`, `MAIL_FROM`, `FRONTEND_URL` y `BACKEND_URL` (`DB_PORT` y
`MAIL_PORT` tienen default: 3306 y 587). Para el mail, SMTP (`MAIL_HOST`, `MAIL_USER`,
`MAIL_PASSWORD`) o la API de Brevo (`BREVO_API_KEY`); sin ninguno no arranca. Para las fotos,
MinIO o un S3 sin ruta en la dirección, como R2 (`MINIO_*`), o Supabase Storage por su API
(`PHOTO_STORAGE=supabase`, `SUPABASE_URL` y `SUPABASE_SECRET_KEY`, sin las `MINIO_*`).

El deploy gratuito (Vercel + Railway + TiDB + R2 + Brevo) está paso a paso en [DEPLOY.md](DEPLOY.md).

- La cookie del login va siempre con `Secure`, así que la API tiene que estar detrás de https.
- Front y API en el mismo dominio (`app.x.com` y `api.x.com`): alcanza con el default,
  `COOKIE_SAME_SITE=Lax`. En dominios distintos: `COOKIE_SAME_SITE=None`, si no el navegador no
  manda la cookie y todo da 401.
- El seed está apagado y no se puede prender por variable.
- La cuenta ADMIN de Zaguan se crea al arrancar con `ADMIN_EMAIL` y `ADMIN_PASSWORD` (y
  opcionales `ADMIN_NAME` y `ADMIN_PHONE`, por defecto `0000000000`), solo si ese email no existe.
  Después no se toca: la contraseña que se cambie desde la app no vuelve a la de la variable. La
  contraseña va solo en la variable, nunca en un archivo del repo.
- No imprime el SQL en el log.
- Toma la IP del cliente y el https de los headers `X-Forwarded-*` del proxy, si el proxy está en
  una IP privada. Si no, el límite de intentos ve a todos con la IP del proxy.
- `GET /actuator/health` responde `{"status":"UP"}` sin login, para el health check de la
  plataforma. Mira la base, no el SMTP.

Con Docker (el `Dockerfile` ya arranca con el perfil `prod`):

```
docker build -t zaguan-api .
docker run -p 8080:8080 --env-file .env zaguan-api
```

El `.env` tiene las variables de arriba, una por línea (`DB_HOST=...`), y está en el `.gitignore`.
Se arma copiando `.env.example`, que tiene todas las variables y los defaults de las opcionales.

## Esquema de la base (Flyway)

El esquema lo arma Flyway con los scripts de `src/main/resources/db/migration`; Hibernate solo
valida al arrancar (`ddl-auto=validate`) que las entidades coincidan con las tablas.

- Un cambio en una entidad (campo nuevo, tabla nueva, largo distinto) va acompañado de un
  script nuevo: `V2__descripcion.sql`, `V3__...`. Sin el script la app no arranca.
- Los scripts que ya corrieron no se editan: Flyway guarda su checksum y si cambia no arranca.
- Una base que ya tenía las tablas de cuando las creaba Hibernate se marca como V1 sola
  (`baseline-on-migrate`), sin correr el script.

## Tests

```
./mvnw test
```

Necesitan MySQL y MinIO levantados (los del `docker-compose.yml`). El de integración
(`CasosDePruebaIntegrationTest`) usa su propia base, `zaguan_test`: la vacía y la arma con las
migraciones en cada corrida, así que también falla si una entidad cambió sin su script de Flyway.
En GitHub corren solos en cada push y pull request (`.github/workflows/tests.yml`).

## Datos de prueba

`DataSeeder` carga dos cosas: los datos fijos (usuarios para el login, todos con
`Password123`, y casos puntuales del CRM) y un lote generado de propiedades, personas,
dueños, contratos y leads (`SEED_PROPERTIES`, por defecto 150, y `SEED_PEOPLE`, por defecto 200).
Lo generado usa una semilla fija: en todas las compus salen los mismos datos.

Las fotos salen de `src/main/resources/seed-photos/<categoria>/` (`exterior`, `interior`,
`office`) y se suben a MinIO; cada propiedad recibe su propia copia. Para sumar fotos alcanza
con agregarlas a esas carpetas (jpg de ~1000 px de ancho, comprimidas). Son CC0, de StockSnap
vía Openverse.

Para volver a cargar todo desde cero (borra la base y las fotos de MinIO):

```
docker compose down -v
```

y después arrancar la app de nuevo.

- MySQL: contenedor en el 3307 (no 3306, para no chocar con un MySQL instalado), con `root` /
  `root`. Con Docker, la app se conecta al contenedor e ignora las `DB_*`; sin Docker usa las
  `DB_*`. El esquema lo crea Flyway (ver más arriba).
- MinIO: API en el puerto 9000, consola en `http://localhost:9001` (`admin` / `admin12345`).
- MinIO no hace falta para arrancar: el bucket se prepara en la primera subida. Sin MinIO
  fallan solo el `POST` y el `DELETE` de fotos, con 500; los `GET` andan igual, porque la URL
  se arma con `minio.url` sin consultar nada.
- Mailpit: SMTP en el puerto 1025, bandeja en `http://localhost:8025`. Para mandar mails de
  verdad se apuntan las `MAIL_*` a otro SMTP.

## Estructura

Un paquete por capa (`controller`, `service`, `mapper`, `repository`, `dto`, `entity`) y
adentro uno por entidad: `controller/agency`, `service/agency`, `dto/request/agency`. Un
controller y un service por operación.

Las entidades no entran ni salen por la API: entra un `XRequest`, sale un `XResponse`, traduce
el mapper. Los errores los unifica `GlobalExceptionHandler` con `@RestControllerAdvice`.
`SecurityConfig` pide login en toda la API salvo `/api/auth/**`, sin sesión, y define el
`PasswordEncoder` (BCrypt). `JwtFilter` lee la cookie del login y carga el usuario de cada
request; `AgencyScopeService` decide qué ve de cada inmobiliaria.
Las excepciones siguen el mismo corte por entidad; la única compartida por dos entidades,
`InvalidCurrentPasswordException`, vive en la raíz de `exception`.

### Consultas: `@Query` o `Specification`

Por defecto las búsquedas son un `@Query` en JPQL con filtros opcionales
(`:x IS NULL OR campo = :x`): una sola consulta fija, fácil de leer junto al repositorio. Así
están personas y contratos.

La búsqueda de propiedades usa una `Specification` (Criteria API), armada en
`repository/property/PropertySpecifications` y ejecutada con `JpaSpecificationExecutor`.
Pasó a eso por dos cosas que una consulta fija no resuelve:

- **Filtros con varios valores** (`type=HOUSE,PH`): en Hibernate, `:lista IS NULL` falla cuando
  la lista trae más de un valor. Con Criteria, un filtro vacío directamente no se agrega.
- **Orden por precio**: el precio vive en otra tabla, así que hay que sumar un join y el orden
  solo cuando lo piden, y dejarlo afuera del `count` de la paginación.

Regla: `@Query` mientras los filtros sean valores sueltos; `Specification` cuando la consulta
cambia de forma según lo que llega (listas, joins u orden condicionales). Con muchos filtros,
los parámetros van en un objeto (`PropertySearchFilter`) en vez de un `@RequestParam` por filtro.

## Modelo de datos

| Dominio | Entidad | Qué guarda |
|---|---|---|
| Core | `Agency` | la inmobiliaria |
| Core | `User` | usuarios y agentes de una inmobiliaria |
| Core | `PasswordResetToken` | pedidos de recuperación de contraseña: hash del token, vencimiento y uso |
| Core | `EmailTemplate` | asunto y cuerpo de cada mail, por clave (`EmailTemplateKeysEnum`) |
| Propiedades | `Property` | el inmueble |
| Propiedades | `PropertyPhoto` | fotos, con su `position` |
| Propiedades | `PropertyPrice` | precio por operación (`SALE`, `RENT`) y moneda |
| Personas y contratos | `People` | clientes y propietarios de la inmobiliaria |
| Personas y contratos | `PropertyOwner` | qué personas son dueñas de qué propiedad |
| Personas y contratos | `PropertyContract` | contrato de venta o alquiler: monto, fechas, estado, documento |
| Personas y contratos | `ContractParty` | quién participa del contrato y con qué `ContractRole` |
| CRM | `CrmProperty` | un cliente interesado en una propiedad, con el agente y la etapa (`CrmStage`) |
| CRM | `CrmHistory` | eventos del lead: nota, llamada, visita, oferta, cambio de etapa |
| CRM | `Offer` | ofertas del lead, con monto, moneda y estado |
| CRM | `CrmAlert` | recordatorios para un agente sobre un lead, con `notifiedAt` cuando salió su mail |

Enums:

- `Currency`: `ARS`, `USD`
- `OperationType` / `ContractType`: `SALE`, `RENT`
- `ContractStatus`: `ACTIVE`, `FINISHED`, `CANCELLED`
- `ContractRole`: `OWNER`, `TENANT`, `BUYER`, `GUARANTOR`
- `CrmStage`: `NEW`, `CONTACTED`, `VISIT_SCHEDULED`, `VISITED`, `NEGOTIATING`, `CLOSED`, `DISCARDED`
- `CrmAlertStatus`: `PENDING`, `DONE`
- `CrmEventType`: `NOTE`, `CALL`, `VISIT`, `OFFER`, `STAGE_CHANGE`
- `OfferStatus`: `PENDING`, `ACCEPTED`, `REJECTED`

## Casos de uso

### 1. Alta de una inmobiliaria y sus agentes

La inmobiliaria se da de alta sola (pasos 1 y 2); el 3 y el 4 los hace su usuario.

1. `POST /api/agency-signup-requests` desde el formulario de la web: crea la inmobiliaria
   (`PENDING`) y su usuario `AGENCY`.
2. A Zaguan le llega un mail con un link; desde ahí la aprueba (`VERIFY`, ya puede entrar) o la
   rechaza. O, sin pasar por la web, un admin la crea con `POST /api/agencies` y el usuario con
   `POST /api/users` (`rol: "AGENCY"`).
3. La inmobiliaria le pasa a cada agente su código de registro (`registrationCode`, sale en
   `GET /api/agencies/{id}`) y el agente se registra solo con `POST /api/auth/register`. O lo
   crea directo con `POST /api/users` y `rol: "AGENT"`.
4. `GET /api/users` para ver el equipo: sale solo el de su inmobiliaria.

### 2. Publicar una propiedad

1. `POST /api/properties`.
2. `POST /api/properties/{id}/photos` con las fotos, de a seis por request.
3. `POST /api/properties/{id}/prices` por cada operación: `SALE`, `RENT` o las dos.
4. `POST /api/people` con el dueño, si no está cargado, y `POST /api/property_owners` para
   vincularlo.
5. `GET /api/properties/{id}`: trae fotos y precios embebidos.

Para sacarla del mercado, `PATCH /api/properties/{id}/archive`; vuelve con `PATCH /{id}/restore`.
Antes hay que terminar sus contratos vigentes y cerrar o descartar sus leads.

### 3. Seguimiento de un interesado

1. `POST /api/people` con nombre, teléfono y email.
2. `POST /api/crm_properties` con la propiedad, la persona, el agente y `stage: "NEW"`.
3. Después de cada contacto, `POST .../history` con el evento (`CALL`, `VISIT`, `NOTE`) y
   `PUT /api/crm_properties/{id}` con la etapa nueva, más su evento `STAGE_CHANGE`.
4. `POST .../alerts` para agendar la visita; `PATCH .../alerts/{id}/complete` al cumplirla.
5. `GET .../history` para ver la línea de tiempo del lead.

### 4. Negociación y cierre con contrato

1. `POST .../offers` con `status: "PENDING"`, su evento `OFFER` en el historial y el lead en
   `NEGOTIATING`.
2. Ante una contraoferta, `PUT .../offers/{id}` con `REJECTED` y un `POST .../offers` nuevo.
3. Al aceptar, la oferta pasa a `ACCEPTED` y el lead a `CLOSED`.
4. `POST /api/property_contracts` con tipo, monto, moneda, fechas y documento. La propiedad
   tiene que estar activa y sin otro contrato `ACTIVE` del mismo tipo en esas fechas.
5. `POST /api/contract_parties` por cada persona: `OWNER`, `TENANT` o `BUYER`, y `GUARANTOR` si
   es alquiler. Como `OWNER` solo entra un dueño de la propiedad (`/api/property_owners`).

Si el contrato se cae, `DELETE /api/property_contracts/{id}` lo pasa a `CANCELLED`.

### 5. Agenda diaria del agente

1. `GET /api/crm_alerts/agenda/summary?userId={id}`: cuántos leads tiene en cada tramo.
2. `GET /api/crm_alerts/agenda?userId={id}`: sus leads con el aviso que toca, vencidos primero.
3. Por cada alerta: `PATCH .../complete` al cumplirla, `PUT` con otro `userId` para pasarla, o
   `DELETE`.
4. `GET .../offers` de cada lead para repasar las pendientes.

---

# Reglas de toda la API

## Login y permisos

Todo pide login salvo lo de `/api/auth` (login, registro, logout y recuperar la contraseña).
El login deja el
token en la cookie `token`; el front la manda sola en cada request si llama con
`credentials: "include"`. Sin cookie o con un token inválido, 401.

| Rol | Qué ve |
|---|---|
| `ADMIN` | todo, de todas las inmobiliarias |
| `AGENCY`, `AGENT` | solo lo de su inmobiliaria |

No hay usuarios sin inmobiliaria: todos menos `ADMIN` tienen `agencyId`, y la base rechaza
guardar uno que no lo tenga.

La inmobiliaria sale del usuario logueado, no del request:

- **Listados y búsquedas.** El `agencyId` lo respeta solo el admin; sin `agencyId`, el admin ve
  todas. Para `AGENCY` y `AGENT` se ignora: ven siempre lo suyo.
- **Altas.** En lo que lleva `agencyId` (propiedades, usuarios, personas) se carga siempre en la
  inmobiliaria del usuario, mande el valor que mande. El campo sigue siendo obligatorio por
  validación.
- **Detalle, edición y baja.** Algo de otra inmobiliaria responde 404, igual que algo que no
  existe. Vale también para lo que cuelga de otra cosa: fotos y precios de una propiedad, un
  contrato o un lead de una propiedad ajena, o un vínculo con una persona de otra inmobiliaria.
- **Inmobiliarias.** Darlas de alta, de baja, restaurarlas y listarlas es solo del admin (403 para
  el resto). Una inmobiliaria puede ver la suya; editarla o cambiarle el logo es de `ADMIN` y
  `AGENCY` (un `AGENT` recibe 403).
- **Manejar usuarios.** Crear, editar, cambiar la contraseña, dar de baja y restaurar
  (`/api/users` y `/api/users/{id}/...`) es de `ADMIN` y `AGENCY`. Un `AGENT` solo puede
  listarlos y verlos; el resto le da 403. Su propia cuenta la maneja por `/api/users/me`.
  Nadie se da de baja a sí mismo: 403.
- **Usuarios `ADMIN`.** Solo los crea otro admin; si lo intenta otro rol, 403.
- **Código de registro.** Lo ven todos los usuarios de la inmobiliaria; cambiarlo
  (`PATCH /api/agencies/{id}/registration-code`) es de `ADMIN` y `AGENCY`, un `AGENT` recibe 403.

Contratos, dueños, partes de contratos y leads no tienen `agencyId` propio: toman el de su
propiedad.

**Sesiones.** Un token deja de servir antes de vencer si el usuario se da de baja o si cambia
la contraseña (desde la cuenta, por un admin o con "olvidé mi contraseña"): se cortan todas las
sesiones abiertas. Al que la cambia desde `PATCH /api/users/me/password` le llega una cookie
nueva en esa misma respuesta, así no tiene que volver a loguearse.

## CORS

Configurado en `SecurityConfig`, aplica a `/api/**`.

| | |
|---|---|
| Orígenes | `http://localhost:5173`, `http://localhost:5174` y `http://localhost:3000`; se cambian con `CORS_ORIGINS`, separados por coma |
| Métodos | `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS` |
| Headers | todos |
| `allowCredentials` | true: el login manda el token en una cookie, así que el front llama con `credentials: "include"` (fetch) o `withCredentials: true` (axios) |

Las fotos salen de MinIO, no del backend. Con el `src` de un `<img>` no pasan por CORS; con
`fetch` hay que configurar CORS en MinIO.

## Errores

Los errores que pasan por `GlobalExceptionHandler` tienen todos el mismo formato:

```json
{
  "timestamp": "2025-09-15T18:22:41.1234",
  "status": 404,
  "error": "Not Found",
  "message": "Property not found with id: 7",
  "path": "/api/properties/7"
}
```

| Caso | Status | `message` |
|---|---|---|
| Validación de `@Valid` | 400 | los campos que fallaron, separados por coma: `"address: must not be blank, size: must be greater than 0"` |
| JSON roto, enum inexistente o campo desconocido | 400 | `"Malformed or invalid request body"` |
| Path variable o query param del tipo equivocado | 400 | `"Invalid value for id"`, `"Invalid value for type"` |
| `sort` por un campo que no existe | 400 | `"Invalid sort property: foo"` |
| Filtro de búsqueda inválido (rango invertido, precio sin moneda) | 400 | `"minFloor cannot be greater than maxFloor"` |
| `page` negativo o `size` menor a 1 | 400 | `"page cannot be negative"`, `"size must be at least 1"` |
| Único repetido que no se controla antes | 409 | `"Some of the values are already registered"` |
| Un rol que no es admin crea un usuario `ADMIN` | 403 | `"Only an admin can create admin users"` |

Lo que no llega al handler sale con el formato default de Spring: el mismo JSON pero **sin
`message`**. Son tres casos: una ruta que no existe, un `multipart` con el nombre de parte
equivocado y cualquier excepción no prevista. El 401 sin login y el 403 por rol tampoco pasan
por el handler: los corta `SecurityConfig` antes de llegar al controller.

## Listados

Devuelven un `Page` de Spring, no un array:

```json
{
  "content": [ { "id": 1 } ],
  "pageable": { "pageNumber": 0, "pageSize": 20, "offset": 0, "paged": true, "unpaged": false },
  "totalElements": 1,
  "totalPages": 1,
  "size": 20,
  "number": 0,
  "numberOfElements": 1,
  "first": true,
  "last": true,
  "empty": false
}
```

Aceptan `page`, `size` y `sort`, con tope de 100 por página; un `sort` por un campo que no
existe da 400. Los que tienen baja lógica aceptan
además `active` para elegir entre lo vigente y lo dado de baja (true por defecto).

| Recurso | `size` default | Orden default | Filtros extra |
|---|---|---|---|
| `/api/properties` | 20 | `createdAt` desc | `active`, `agencyId` (solo admin) |
| `/api/agencies` | 20 | `createdAt` desc | `active`; el listado es solo del admin |
| `/api/users` | 20 | `createdAt` desc | `active`, `agencyId` (solo admin) |
| `/api/crm_properties` | 20 | `createdAt` desc | `userId`, un agente de la misma inmobiliaria |

`/api/people`, `/api/property_owners`, `/api/property_contracts` y `/api/contract_parties`
aceptan solo `page` y `size`, con 5 por defecto, sin `sort` ni tope. En estos y en la agenda del
CRM, un `page` negativo o un `size` menor a 1 da 400; en los demás, Spring los corrige solo.

Propiedades, personas y contratos tienen además un `GET /search` con filtros combinables,
paginado igual que su listado. Los filtros que no se mandan no filtran; los de texto son
parciales y no distinguen mayúsculas ni acentos (`city=cordoba` encuentra "Córdoba"). Un enum
va con el nombre exacto de la constante (`type=HOUSE`) y una fecha como `yyyy-MM-dd`; otro valor
da 400.

Lo que cuelga de otro recurso (fotos, precios, ofertas, historial y alertas) sale en un array
común, sin paginar.

## Serialización

- **Los campos en `null` no se serializan.** Si una propiedad no tiene `year`, la clave `year`
  no viene en el JSON.
- **Un campo de más es un 400.** Los `XResponse` traen campos que los `XRequest` no tienen
  (`id`, `createdAt`, `updatedAt`, `active`, `photos`), así que un response no se puede
  reenviar tal cual como request.

---

## Propiedades

`/api/properties`

| | |
|---|---|
| `POST /api/properties` | crear |
| `GET /api/properties` | listar, paginado |
| `GET /api/properties/search` | buscar con filtros, paginado |
| `GET /api/properties/{id}` | traer una |
| `PUT /api/properties/{id}` | editar |
| `PATCH /api/properties/{id}/archive` | archivar |
| `DELETE /api/properties/{id}` | archivar, sin body en la respuesta |
| `PATCH /api/properties/{id}/restore` | restaurar |

Baja lógica: `archive` y `DELETE` ponen `active` en false, la fila queda. `GET /{id}`, `PUT` y
`DELETE` solo ven activas; `archive` y `restore` buscan sin ese filtro, así que repetirlos da 200.
Las archivadas se listan con `GET /api/properties?active=false`.

No se archiva una propiedad con contratos `ACTIVE` ni con leads que no estén `CLOSED` o
`DISCARDED`: `archive` y `DELETE` responden 409. Si ya estaba archivada no se controla.

Al crear, la inmobiliaria tiene que existir y estar activa. Para `AGENCY` y `AGENT` es siempre
la suya, mande el `agencyId` que mande.

### Búsqueda

`GET /api/properties/search?city=cordoba&type=HOUSE,PH&minRooms=3&minSize=80`

`GET /api/properties/search?operationType=SALE&currency=USD&maxPrice=100000&sort=price,asc`

Solo trae activas. Todos los filtros son opcionales.

| Filtro | Cómo filtra |
|---|---|
| `agencyId` | exacto; solo lo usa el admin |
| `address`, `province`, `county`, `city` | texto parcial |
| `type`, `condition`, `occupancy` | enum exacto, acepta varios: `type=HOUSE,PH` o `type=HOUSE&type=PH` |
| `minRooms`, `maxRooms` | rango de `rooms`; `minRooms=3` es "3 o más" |
| `minSize`, `maxSize` | rango de `size` |
| `minYear`, `maxYear` | rango de `year` |
| `minFloor`, `maxFloor` | rango de `floorNumber`; deja afuera las que no tienen piso |
| `minLat`, `maxLat`, `minLng`, `maxLng` | recuadro del mapa; deja afuera las que no tienen coordenadas |
| `operationType` | enum exacto (`SALE`, `RENT`) |
| `currency` | enum exacto (`ARS`, `USD`) |
| `minPrice`, `maxPrice` | rango de `amount`; exige `currency` |

Los rangos incluyen los extremos. Los filtros de precio aplican todos sobre el mismo precio:
`operationType=SALE&currency=USD&maxPrice=100000` es "en venta, en dólares, hasta 100000", y
no matchea una propiedad cuyo alquiler cumpla el rango.

Además de los campos de la propiedad, `sort` acepta `price` (`sort=price,asc`): ordena por el
precio de la `operationType` y `currency` del filtro, así que exige las dos. Se combina con
otros: `sort=price,asc&sort=createdAt,desc`.

Da 400 un mínimo mayor al máximo, `minPrice`/`maxPrice` sin `currency` y `sort=price` sin
`operationType` y `currency`.

### Request

Mismo body para `POST` y `PUT`. `DELETE`, `PATCH /archive` y `PATCH /restore` no llevan body.

```json
{
  "address": "Av. Siempre Viva 742",
  "type": "HOUSE",
  "province": "Santa Fe",
  "county": "Rosario",
  "city": "Rosario",
  "latitude": -32.9468,
  "longitude": -60.6393,
  "agencyId": 1,
  "year": 1998,
  "rooms": 4,
  "size": 120,
  "condition": "GOOD",
  "occupancy": "VACANT",
  "floorNumber": 0
}
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `address` | string | sí | no vacío, máx 150 |
| `type` | enum `PropertyType` | sí | |
| `province` | string | sí | no vacío, máx 50 |
| `county` | string | no | máx 100 (partido o departamento) |
| `city` | string | sí | no vacío, máx 100 |
| `latitude` | number | no | entre -90 y 90 |
| `longitude` | number | no | entre -180 y 180 |
| `agencyId` | number | sí | existente y activa; en el alta solo lo usa el admin; en el `PUT`, el mismo que ya tiene |
| `year` | number | no | entre 1800 y 2100 |
| `rooms` | number | sí | entero >= 0 |
| `size` | number | sí | entero > 0 |
| `condition` | enum `PropertyCondition` | sí | |
| `occupancy` | enum `PropertyOccupancy` | sí | |
| `floorNumber` | number | no | entero >= 0; 0 es planta baja |

Una propiedad no cambia de inmobiliaria desde el `PUT`: si `agencyId` viene distinto, 400.

Enums:

- `PropertyType`: `HOUSE`, `APARTMENT`, `PH`, `LAND`, `OFFICE`, `COMMERCIAL_SPACE`, `WAREHOUSE`, `GARAGE`, `FARM`
- `PropertyCondition`: `BRAND_NEW`, `GOOD`, `NEEDS_REPAIR`, `UNDER_CONSTRUCTION`
- `PropertyOccupancy`: `VACANT`, `OWNER_OCCUPIED`, `TENANT_OCCUPIED`

### Response

```json
{
  "id": 7,
  "address": "Av. Siempre Viva 742",
  "active": true,
  "type": "HOUSE",
  "province": "Santa Fe",
  "county": "Rosario",
  "city": "Rosario",
  "latitude": -32.9468,
  "longitude": -60.6393,
  "agencyId": 1,
  "year": 1998,
  "createdAt": "2025-09-15T18:22:41.1234",
  "updatedAt": "2025-09-15T18:22:41.1234",
  "rooms": 4,
  "size": 120,
  "condition": "GOOD",
  "occupancy": "VACANT",
  "floorNumber": 0,
  "photos": [
    {
      "id": 3,
      "url": "http://localhost:9000/photos/2f1c8e0a-....jpg",
      "photoName": "frente.jpg",
      "position": 0
    }
  ],
  "prices": [
    { "id": 5, "operationType": "SALE", "currency": "USD", "amount": 95000.00 }
  ]
}
```

Las fotos vienen embebidas sin orden garantizado; para tenerlas por `position` está el
endpoint de fotos. Los precios vienen igual, en `prices`. Sin fotos o sin precios, la lista viene `[]`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 inmobiliaria inexistente o dada de baja |
| `GET` listado | 200 | 400 `sort` inválido |
| `GET /search` | 200 | 400 filtro o `sort` inválido |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 400 `agencyId` distinto al actual · 404 |
| `PATCH /{id}/archive` | 200 | 404 · 409 contratos vigentes o leads abiertos |
| `DELETE /{id}` | 204 sin body | 404 · 409 contratos vigentes o leads abiertos |
| `PATCH /{id}/restore` | 200 | 404 |

## Fotos de propiedades

`/api/properties/{propertyId}/photos`

| | |
|---|---|
| `POST` | subir una o varias |
| `GET` | listar las de una propiedad |
| `GET /{photoId}` | traer una |
| `DELETE /{photoId}` | borrar |

Los archivos van al bucket `photos` de MinIO, con lectura pública. En la base se guarda el
`objectKey` (`<uuid>.jpg`), no la URL: la URL se arma al responder con `minio.url`. El nombre
original se guarda aparte, cortado en 255 caracteres.

Cada foto tiene una `position`. La próxima sale de la más alta que ya existe, así un borrado
no libera una posición que después se repita.

Una foto solo se puede ver o borrar desde la URL de su propia propiedad.

### Request

`multipart/form-data`, no JSON. El campo se llama **`files`** y admite varios archivos:

```js
const form = new FormData();
form.append("files", file1);
form.append("files", file2);
await fetch(`/api/properties/${propertyId}/photos`, { method: "POST", body: form });
```

No hay que setear `Content-Type` a mano.

| | |
|---|---|
| Formatos | `jpg`, `jpeg`, `png`, `webp`: tienen que coincidir la extensión del nombre y el `Content-Type` de la parte, que debe empezar con `image/` |
| Tamaño | máx 5MB por archivo, 30MB por request |
| Cantidad | máx 20 por propiedad, contando las que ya están |

Los dos límites de tamaño se combinan: las 20 fotos no entran en un request de 30MB. Siete
archivos de 5MB dan 413 aunque ninguno pase el máximo por archivo, así que conviene subir de
a tandas de seis.

`GET` y `DELETE` no llevan body.

### Response

`POST` devuelve un array con las fotos creadas, en el orden en que se mandaron. `GET` devuelve
un array ordenado por `position` ascendente. Ninguno viene paginado.

```json
[
  {
    "id": 3,
    "url": "http://localhost:9000/photos/2f1c8e0a-....jpg",
    "photoName": "frente.jpg",
    "position": 0
  }
]
```

`url` va directo al `src` de un `<img>`, sin token ni headers. `photoName` es el nombre
original, solo para mostrar.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 sin archivos, archivo vacío, extensión no permitida o `Content-Type` que no empieza con `image/` · 404 propiedad inexistente o dada de baja · 409 se pasa de 20 · 413 archivo > 5MB o request > 30MB · 500 MinIO caído |
| `GET` listado | 200 | 404 propiedad inexistente o dada de baja |
| `GET /{photoId}` | 200 | 404 propiedad o foto inexistente · 404 la foto es de otra propiedad |
| `DELETE /{photoId}` | 204 sin body | 404 igual que arriba · 500 MinIO caído |

El 413 lo tira el servidor antes del controller: en una subida de varios no dice cuál se pasó.

## Precios de propiedades

`/api/properties/{propertyId}/prices`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar los de una propiedad |
| `GET /{priceId}` | traer uno |
| `PUT /{priceId}` | editar |
| `DELETE /{priceId}` | borrar |

Un precio por operación: una propiedad puede estar en venta y en alquiler, pero no tener dos
precios de venta. El borrado es físico. Como las fotos, un precio solo se ve o se toca desde la
URL de su propia propiedad, y la propiedad tiene que estar activa.

### Request

Mismo body para `POST` y `PUT`.

```json
{ "operationType": "SALE", "currency": "USD", "amount": 95000.00 }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `operationType` | enum `OperationType` | sí | `SALE`, `RENT`; uno por propiedad |
| `currency` | enum `Currency` | sí | `ARS`, `USD` |
| `amount` | number | sí | > 0, hasta 13 enteros y 2 decimales |

### Response

El mismo objeto con su `id`. `GET` devuelve un array ordenado por `operationType`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 propiedad inexistente o dada de baja · 409 ya hay precio para esa operación |
| `GET` listado | 200 | 404 propiedad inexistente o dada de baja |
| `GET /{priceId}` | 200 | 404 propiedad o precio inexistente · 404 el precio es de otra propiedad |
| `PUT /{priceId}` | 200 | 400 validación · 404 igual que arriba · 409 otro precio ya usa esa operación |
| `DELETE /{priceId}` | 204 sin body | 404 igual que arriba |

## Inmobiliarias

`/api/agencies`

| | |
|---|---|
| `POST /api/agencies` | crear |
| `GET /api/agencies` | listar, paginado |
| `GET /api/agencies/{id}` | traer una |
| `PUT /api/agencies/{id}` | editar |
| `DELETE /api/agencies/{id}` | dar de baja |
| `PATCH /api/agencies/{id}/restore` | restaurar |

Baja lógica, como propiedades. `GET /{id}`, `PUT` y `DELETE` solo ven activas; `restore`
busca sin ese filtro.

La inmobiliaria no tiene contraseña: se entra con un usuario de rol `AGENCY` vinculado por
`agencyId` (`POST /api/users`).

`POST`, `GET` listado, `DELETE` y `PATCH /restore` son solo del admin. `GET /{id}` y `PUT` los
puede usar también la inmobiliaria, pero solo sobre la suya.

`active` y `status` son cosas distintas: `status` es el circuito de verificación y no se toca
al dar de baja.

Dar de baja una inmobiliaria no da de baja sus propiedades, pero no se le pueden cargar nuevas.

Los únicos siguen ocupados por las dadas de baja: no se puede crear otra con el mismo CUIT,
hay que restaurar la que está.

### Request

`POST` y `PUT` llevan el mismo body; el `PUT` pisa todos los campos. `DELETE` y `PATCH /restore` no llevan body.

```json
{
  "cuit": "30712345678",
  "companyName": "Inmobiliaria Zaguán SRL",
  "publicName": "Zaguán",
  "email": "contacto@zaguan.com",
  "phoneNumber": "3415551234",
  "address": "Córdoba 1234",
  "webURL": "https://zaguan.com",
  "socials": "@zaguan",
  "status": "PENDING"
}
```

| Campo | Tipo | Obligatorio | En el `PUT` | Reglas |
|---|---|---|---|---|
| `cuit` | string | sí | sí | 11 a 13, único |
| `companyName` | string | sí | sí | 3 a 30, único |
| `publicName` | string | sí | sí | 3 a 30 |
| `email` | string | sí | sí | formato email, 3 a 100, único |
| `phoneNumber` | string | sí | sí | 8 a 15, único |
| `address` | string | sí | sí | 6 a 40, único |
| `webURL` | string | no | sí | máx 255 |
| `socials` | string | no | sí | máx 255 |
| `status` | enum `AgencyStatus` | sí | sí | `PENDING`, `VERIFY`, `DENIED`, `DELETED` |

### Response

```json
{
  "id": 1,
  "cuit": "30712345678",
  "companyName": "Inmobiliaria Zaguán SRL",
  "publicName": "Zaguán",
  "email": "contacto@zaguan.com",
  "phoneNumber": "3415551234",
  "address": "Córdoba 1234",
  "webURL": "https://zaguan.com",
  "socials": "@zaguan",
  "registrationCode": "K7QM4XPA",
  "active": true,
  "status": "PENDING",
  "iconUrl": "http://localhost:9000/photos/3f2a9c1e-7b4d-4e8a-9f61-2c5d8b0a1e47.png",
  "createdAt": "2025-09-15T18:22:41.1234",
  "updatedAt": "2025-09-15T18:22:41.1234"
}
```

`iconUrl` viene `null` si no tiene logo.

`registrationCode` es el código que pide `POST /api/auth/register`. Se genera solo al crear la
inmobiliaria (8 caracteres) y no se manda en el `POST` ni en el `PUT`.

### Código de registro

`PATCH /api/agencies/{id}/registration-code`, sin body, genera uno nuevo por si se filtró: el
anterior deja de servir y las cuentas ya creadas no se tocan. Responde la inmobiliaria con el
código nuevo. Lo puede cambiar el admin o la inmobiliaria, solo el suyo (403 un `AGENT`, 404 otra
inmobiliaria).

### Logo

| | |
|---|---|
| `PUT /api/agencies/{id}/icon` | subir o reemplazar |
| `DELETE /api/agencies/{id}/icon` | quitar |

`PUT` va como `multipart/form-data` con un solo archivo en el campo **`file`**. Mismas reglas
que las fotos de propiedades: `jpg`, `jpeg`, `png` o `webp`, máx 5MB, `Content-Type` de imagen.
Responde la inmobiliaria con el `iconUrl` nuevo; el logo anterior se borra de MinIO.

Lo puede cambiar el admin o la inmobiliaria, solo el suyo. Los usuarios de la inmobiliaria lo
reciben en `agencyIconUrl`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 403 no es admin · 409 CUIT, razón social, email o teléfono repetidos · 409 dirección repetida |
| `GET` listado | 200 | 403 no es admin |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 403 un `AGENT` · 404 · 409 igual que el `POST` |
| `DELETE /{id}` | 204 sin body | 403 no es admin · 404 |
| `PATCH /{id}/restore` | 200 | 403 no es admin · 404 |
| `PUT /{id}/icon` | 200 | 400 sin archivo, archivo vacío, extensión no permitida o no es imagen · 403 un `AGENT` · 404 inexistente, dada de baja o ajena · 413 archivo > 5MB |
| `DELETE /{id}/icon` | 204 sin body, también si no tenía logo | 403 un `AGENT` · 404 inexistente, dada de baja o ajena |

El 409 dice cuál es el campo repetido, dirección incluida
(`"Email already registered: contacto@zaguan.com"`).

## Usuarios

`/api/users`

| | |
|---|---|
| `POST /api/users` | crear |
| `GET /api/users` | listar, paginado |
| `GET /api/users/{id}` | traer uno |
| `PUT /api/users/{id}` | editar |
| `PATCH /api/users/{id}/password` | cambiar la contraseña |
| `DELETE /api/users/{id}` | dar de baja |
| `PATCH /api/users/{id}/restore` | restaurar |
| `GET /api/users/me` | la cuenta propia |
| `PUT /api/users/me` | editar la cuenta propia |
| `PATCH /api/users/me/password` | cambiar la contraseña propia |

Baja lógica, como propiedades e inmobiliarias. `GET /{id}`, `PUT`, `PATCH /password` y
`DELETE` solo ven activos; `restore` busca sin ese filtro.

El email y el teléfono siguen ocupados por los dados de baja: no se puede crear otro usuario
con el mismo email, hay que restaurar el que está.

Al crear, la inmobiliaria tiene que existir y estar activa. Para `AGENCY` y `AGENT` es siempre
la suya, mande el `agencyId` que mande. Un usuario `ADMIN` solo lo puede crear otro admin.

Crear, editar, cambiar la contraseña, dar de baja y restaurar usuarios es de `ADMIN` y
`AGENCY`. Un `AGENT` solo lista y ve (`GET`); para su propia cuenta usa `/api/users/me`.
Nadie se puede dar de baja a sí mismo: el `DELETE` sobre el propio id da 403.

### Request

`POST` y `PUT` no llevan el mismo body: el `PUT` solo pisa nombre, email, teléfono, CUIT y
matrícula, y mandar `password`, `rol` o `agencyId` da 400. El rol y la inmobiliaria no
cambian. `DELETE` y `PATCH /restore` no llevan body.

```json
{
  "name": "Manuel",
  "email": "manuel@mail.com",
  "password": "unaClave123",
  "phoneNumber": "3415551234",
  "rol": "AGENT",
  "agencyId": 1,
  "cuit": "20301234567",
  "license": "CMCPSI 1234"
}
```

| Campo | Tipo | Obligatorio | En el `PUT` | Reglas |
|---|---|---|---|---|
| `name` | string | sí | sí | 3 a 100 |
| `email` | string | sí | sí | formato email, máx 100, único |
| `password` | string | sí | **no** | 8 a 20 |
| `phoneNumber` | string | sí | sí | 8 a 15, único |
| `rol` | enum `UserRol` | sí | **no** | `AGENT`, `AGENCY`, `ADMIN` |
| `agencyId` | number | sí | **no** | existente y activa |
| `cuit` | string | no | sí | 11 a 13 |
| `license` | string | no | sí | matrícula, máx 20 |

El campo es `rol`, no `role`.

`PATCH /{id}/password` lleva la contraseña actual y la nueva. Las dos son obligatorias: sin
la actual no se cambia nada.

```json
{ "currentPassword": "unaClave123", "password": "otraClave123" }
```

Si `currentPassword` no coincide con la guardada, da 400 con
`"Current password does not match"`.

### Response

```json
{
  "id": 1,
  "name": "Manuel",
  "email": "manuel@mail.com",
  "active": true,
  "phoneNumber": "3415551234",
  "rol": "AGENT",
  "agencyId": 1,
  "cuit": "20301234567",
  "license": "CMCPSI 1234",
  "createdAt": "2025-09-15T18:22:41.1234",
  "updatedAt": "2025-09-15T18:22:41.1234"
}
```

La contraseña nunca sale. `PATCH /password` no devuelve body.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 403 un `AGENT` · 403 crear un `ADMIN` sin ser admin · 404 inmobiliaria inexistente o dada de baja · 409 email o teléfono repetidos |
| `GET` listado | 200 | — |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 400 si mandás `password`, `rol` o `agencyId` · 403 un `AGENT` · 404 · 409 email o teléfono de otro usuario |
| `PATCH /{id}/password` | 204 sin body | 400 validación · 400 `currentPassword` incorrecta · 403 un `AGENT` · 404 |
| `DELETE /{id}` | 204 sin body | 403 un `AGENT` · 403 es el propio usuario · 404 |
| `PATCH /{id}/restore` | 200 | 403 un `AGENT` · 404 |

El 409 dice cuál es el campo repetido (`"Phone number already registered: 3415551234"`).

### Cuenta propia

`/api/users/me` es la cuenta del usuario logueado: sale del token, no de la URL. La puede usar
cualquier rol, `ADMIN` incluido. `GET`, `PUT` y `PATCH /password` llevan el mismo body y dan los
mismos códigos que sus versiones con `/{id}`, sin el 404 por inmobiliaria.

## Registro

`POST /api/auth/register`

Alta pública de un agente, aparte de `POST /api/users`. Pide el código de registro de la
inmobiliaria (`agencyCode`), que solo tiene la gente de la inmobiliaria: la cuenta entra como
`AGENT` de esa inmobiliaria. Sin un código válido no se crea nada. No se distinguen mayúsculas y
se ignoran los espacios de los costados. El código de una inmobiliaria dada de baja no sirve.

```json
{ "name": "Manuel", "email": "manuel@mail.com", "password": "unaClave123", "phoneNumber": "3415551234", "agencyCode": "K7QM4XPA" }
```

Las reglas de los demás campos son las mismas que en `POST /api/users`. Devuelve el usuario como
`GET /api/users/{id}`.

| OK | Errores |
|---|---|
| 201 | 400 validación · 400 `"Invalid agency code"` · 409 email o teléfono repetidos |

## Alta de inmobiliarias desde la web

`POST /api/agency-signup-requests`, sin login. Crea la inmobiliaria con `status: "PENDING"` y su
usuario `AGENCY` (nombre `contactName`, y el `email`, `phoneNumber` y `password` del body). Ese
usuario no puede entrar hasta que Zaguan la apruebe: el login le responde 403.

```json
{ "contactName": "Ana Pérez", "companyName": "Casa Sur SRL", "publicName": "Casa Sur",
  "cuit": "30-71234567-8", "email": "hola@casasur.com", "password": "unaClave123",
  "phoneNumber": "3415551234", "address": "San Martín 123, Rosario",
  "webURL": "https://casasur.com", "message": "Somos 4 agentes" }
```

Mismas reglas que `POST /api/agencies` y `POST /api/auth/register`; `webURL` y `message` son
opcionales. El email se guarda en minúsculas.

A `AGENCY_SIGNUP_NOTIFY_TO` le llega un mail (plantilla `AGENCY_SIGNUP_REVIEW`) con los datos,
`Reply-To` de la inmobiliaria y un link a `{BACKEND_URL}/api/agency-signup-requests/review?token=...`.
Esa página (HTML, sin login: el token es la credencial) muestra los datos y dos botones:

- **Aprobar** (`POST /approve`): pasa a `VERIFY` y ya puede entrar.
- **Rechazar** (`POST /deny`): borra la inmobiliaria y su usuario, así el CUIT y los demás datos
  quedan libres.

En los dos casos le llega un mail a la inmobiliaria (`AGENCY_SIGNUP_APPROVED` / `_DENIED`). El
link sirve una sola vez; después la página dice que es inválido (404). Abrir el link no decide
nada: un antivirus que siga los links del mail no la aprueba.

El mail a Zaguan sale en el mismo request: si no sale, no se guarda nada y responde 503.

| OK | Errores |
|---|---|
| 204 | 400 validación · 409 dato único repetido (de otra inmobiliaria o usuario) · 429 más de 3 altas por hora desde la misma IP · 503 no salió el mail |

## Login

`POST /api/auth/login`

```json
{ "email": "manuel@mail.com", "password": "unaClave123", "remember": true }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `email` | string | sí | formato email |
| `password` | string | sí | 8 a 20 |
| `remember` | boolean | no | `true` hace que la cookie dure 24 horas; sin él, dura lo que la sesión del navegador |

El token JWT no viaja en el body: va en la cookie `token`, `HttpOnly` y con path `/`. El body
trae el usuario con `id`, `name`, `email` y `rol`. Con esa cookie el backend sabe en cada
request quién es el usuario y de qué inmobiliaria; un usuario dado de baja deja de entrar
aunque su token siga vigente.

Email inexistente, usuario dado de baja y contraseña incorrecta dan el mismo 401, para no
revelar qué emails están registrados.

| OK | Errores |
|---|---|
| 200 | 400 validación · 401 `"Invalid email or password"` · 403 `"Your agency is pending verification"` (contraseña correcta, pero Zaguan todavía no aprobó su alta) |

## Logout

`POST /api/auth/logout`, sin body. Borra la cookie `token`: como es `HttpOnly`, el front no la
puede borrar y la tiene que pisar el backend. Responde 204 aunque no haya sesión.

## Recuperar la contraseña

Dos pasos, sin sesión:

1. `POST /api/auth/password/forgot` con `{ "email": "ana@mail.com" }`. Responde 204 siempre,
   exista la cuenta o no. Si el email es de un usuario activo, le manda un mail (plantilla
   `PASSWORD_RESET`) con un link a `{FRONTEND_URL}/restablecer-contrasena?token=...`. Otro pedido
   dentro del mismo minuto no manda otro mail.
2. `POST /api/auth/password/reset` con `{ "token": "...", "password": "nueva1234" }` (8 a 20
   caracteres). Responde 204.

El link vence a los 60 minutos (`PASSWORD_RESET_EXPIRATION_MINUTES`) y sirve una sola vez; pedir
otro invalida el anterior. En la base (`password_reset_tokens`) se guarda solo el hash SHA-256 del
token.

| Endpoint | OK | Errores |
|---|---|---|
| `POST /forgot` | 204 | 400 validación |
| `POST /reset` | 204 | 400 validación · 400 `"The password reset link is invalid or has expired"` |

## Personas

`/api/people`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar, paginado |
| `GET /search` | buscar en la cartera de una inmobiliaria, paginado |
| `GET /{id}` | traer una |
| `PUT /{id}` | editar |

Clientes, interesados y propietarios de cada inmobiliaria. La misma persona puede estar en dos
inmobiliarias, pero no dos veces en la misma: el DNI y el CUIT son únicos por inmobiliaria.

### Búsqueda

`GET /api/people/search?name=garcia`

Cada inmobiliaria busca solo en su cartera; `agencyId` lo usa solo el admin. Los demás filtros
son opcionales y todos de texto parcial: `name`, `email`, `phone`, `address`, `dni`, `cuit`.
Ordena por nombre.

### Request

Mismo body para `POST` y `PUT`. En el `PUT` el `agencyId` se ignora: una persona no cambia de
inmobiliaria.

```json
{
  "agencyId": 1,
  "name": "Juan Pérez",
  "email": "juan@mail.com",
  "phone": "3415559876",
  "address": "Mitre 456",
  "dni": "30123456",
  "cuit": "20301234567"
}
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `agencyId` | number | sí | en el alta solo lo usa el admin |
| `name` | string | sí | 3 a 100 |
| `email` | string | sí | formato email, máx 100 |
| `phone` | string | sí | 8 a 15 |
| `address` | string | no | 5 a 150 |
| `dni` | string | no | 6 a 10, único por inmobiliaria |
| `cuit` | string | no | 11 a 13, único por inmobiliaria |

### Response

Los mismos campos con `id`, `createdAt` y `updatedAt`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 409 DNI o CUIT repetidos en la inmobiliaria |
| `GET` listado | 200 | — |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 404 · 409 igual que el `POST` |

## Dueños de propiedades

`/api/property_owners`

| | |
|---|---|
| `POST` | vincular una persona como dueña de una propiedad |
| `GET` | listar, paginado |
| `GET /{id}` | traer uno |
| `PUT /{id}` | editar |
| `DELETE /{id}` | desvincular |

Una propiedad puede tener varios dueños, pero la misma persona no se vincula dos veces a la
misma propiedad. El borrado es físico.

### Request

Mismo body para `POST` y `PUT`.

```json
{ "propertyId": 7, "peopleId": 3, "comments": "50% de la propiedad" }
```

Los tres campos son obligatorios. `propertyId` y `peopleId` tienen que existir y ser de la
inmobiliaria del usuario.

### Response

Los mismos campos con su `id`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 propiedad o persona inexistente · 409 la persona ya es dueña |
| `GET` listado | 200 | — |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 404 vínculo, propiedad o persona inexistente |
| `DELETE /{id}` | 204 sin body | 404 |

## Contratos

`/api/property_contracts`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar, paginado |
| `GET /search` | buscar en los contratos de una inmobiliaria, paginado |
| `GET /{id}` | traer uno |
| `PUT /{id}` | editar |
| `DELETE /{id}` | cancelar |

El `DELETE` no borra la fila: pasa el contrato a `CANCELLED`. Sigue saliendo en el listado y en
el `GET /{id}`.

Una propiedad no puede tener dos contratos `ACTIVE` del mismo tipo con fechas que se pisen: el
`POST` y el `PUT` responden 409. Sin `endDate` (una venta) cuenta como sin fin. Los `FINISHED` y
`CANCELLED` no se controlan.

### Búsqueda

`GET /api/property_contracts/search?endFrom=2026-01-01&endTo=2026-12-31`

Cada inmobiliaria busca solo en sus contratos: los de sus propiedades. Todos los filtros son
opcionales.

`orden` elige el orden, de una lista cerrada. Otro valor responde 400.

| `orden` | Ordena por |
|---|---|
| `inicio` (default) | `startDate`, el más nuevo primero |
| `vencimiento` | `endDate`, el que vence antes primero; los que no tienen (ventas) al final |

| Filtro | Cómo filtra |
|---|---|
| `agencyId` | exacto; solo lo usa el admin |
| `propertyId` | exacto |
| `type`, `status`, `currency` | enum exacto |
| `minAmount`, `maxAmount` | rango de `amount` |
| `startFrom`, `startTo` | rango de `startDate` |
| `endFrom`, `endTo` | rango de `endDate`: los que vencen en un período |

### Request

Mismo body para `POST` y `PUT`. En el `PUT` el `propertyId` se ignora: un contrato no cambia de
propiedad.

```json
{
  "propertyId": 7,
  "type": "RENT",
  "status": "ACTIVE",
  "amount": 450000.00,
  "currency": "ARS",
  "startDate": "2026-10-01",
  "endDate": "2028-09-30",
  "documentURL": "https://..."
}
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `propertyId` | number | sí | propiedad existente y activa, de la inmobiliaria del usuario |
| `type` | enum `ContractType` | sí | `SALE`, `RENT` |
| `status` | enum `ContractStatus` | sí | `ACTIVE`, `FINISHED`, `CANCELLED` |
| `amount` | number | sí | > 0, hasta 15 enteros y 2 decimales |
| `currency` | enum `Currency` | sí | `ARS`, `USD` |
| `startDate` | fecha | sí | `yyyy-MM-dd` |
| `endDate` | fecha | no | `yyyy-MM-dd`; una venta no tiene fecha de fin |
| `documentURL` | string | sí | |

### Response

Los mismos campos con `id`, `createdAt` y `updatedAt`, más la propiedad y las partes embebidas:

```json
{
  "id": 4,
  "propertyId": 7,
  "property": { "id": 7, "address": "Av. Siempre Viva 742", "city": "Rosario", "county": "Rosario",
                "province": "Santa Fe", "active": true },
  "parties": [
    { "id": 9, "contractId": 4, "peopleId": 3, "role": "TENANT", "comments": "Titular",
      "person": { "id": 3, "name": "Juan Pérez", "phone": "3415559876", "email": "juan@mail.com",
                  "dni": "30123456" } }
  ],
  "type": "RENT",
  "status": "ACTIVE"
}
```

`property` viene aunque la propiedad esté archivada (`active: false`): `GET /api/properties/{id}`
daría 404. Sin partes, `parties` viene `[]`.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 propiedad inexistente, archivada o de otra inmobiliaria · 409 se pisa con otro contrato `ACTIVE` del mismo tipo |
| `GET` listado | 200 | — |
| `GET /search` | 200 | 400 `orden` inválido |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 404 · 409 igual que el `POST` |
| `DELETE /{id}` | 204 sin body | 404 |

## Partes de contratos

`/api/contract_parties`

| | |
|---|---|
| `POST` | agregar una persona a un contrato |
| `GET` | listar, paginado |
| `GET /{id}` | traer una |
| `PUT /{id}` | editar |
| `DELETE /{id}` | sacar del contrato |

El borrado es físico. Con `role: "OWNER"`, la persona tiene que ser dueña de la propiedad del
contrato (`/api/property_owners`); si no, 400.

### Request

Mismo body para `POST` y `PUT`.

```json
{ "contractId": 4, "peopleId": 3, "role": "TENANT", "comments": "Titular" }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `contractId` | number | sí | contrato existente, de la inmobiliaria del usuario |
| `peopleId` | number | sí | persona existente, de la inmobiliaria del usuario |
| `role` | enum `ContractRole` | sí | `OWNER`, `TENANT`, `BUYER`, `GUARANTOR` |
| `comments` | string | no | |

### Response

Los mismos campos con su `id`, más la persona embebida en `person` (`id`, `name`, `phone`,
`email`, `dni`). Es el mismo objeto que sale en `parties` dentro del contrato.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 400 `OWNER` que no es dueño · 404 contrato o persona inexistente |
| `GET` listado | 200 | — |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 400 `OWNER` que no es dueño · 404 |
| `DELETE /{id}` | 204 sin body | 404 |

---

# CRM

Todo el CRM gira alrededor del lead (`CrmProperty`): una persona interesada en una propiedad,
con un agente asignado. Ofertas, historial y alertas cuelgan del lead en la URL, como las fotos
y los precios cuelgan de la propiedad: solo se ven o se tocan desde la URL de su propio lead.

## Leads

`/api/crm_properties`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar, paginado |
| `GET /{id}` | traer uno |
| `PUT /{id}` | editar: cambiar la etapa o reasignar el agente |

No hay `DELETE`: un lead que no avanza pasa a `DISCARDED`.

### Request

Mismo body para `POST` y `PUT`.

```json
{ "propertyId": 7, "peopleId": 3, "userId": 1, "stage": "NEW" }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `propertyId` | number | sí | propiedad existente y activa, de la inmobiliaria del usuario |
| `peopleId` | number | sí | persona existente, de la inmobiliaria del usuario |
| `userId` | number | sí | agente existente y activo, de la misma inmobiliaria |
| `stage` | enum `CrmStage` | sí | `NEW`, `CONTACTED`, `VISIT_SCHEDULED`, `VISITED`, `NEGOTIATING`, `CLOSED`, `DISCARDED` |

### Response

Los mismos campos con `id`, `createdAt` y `updatedAt`, más la propiedad, la persona y el agente
embebidos:

```json
{
  "id": 12,
  "propertyId": 7,
  "property": { "id": 7, "address": "Av. Siempre Viva 742", "city": "Rosario", "county": "Rosario",
                "province": "Santa Fe", "active": true },
  "peopleId": 3,
  "person": { "id": 3, "name": "Juan Pérez", "phone": "3415559876", "email": "juan@mail.com",
              "dni": "30123456" },
  "userId": 1,
  "agent": { "id": 1, "name": "Manuel" },
  "stage": "NEW"
}
```

Como en los contratos, `property` viene aunque la propiedad esté archivada.

### Códigos

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 propiedad, persona o agente inexistente o dado de baja |
| `GET` listado | 200 | — |
| `GET /{id}` | 200 | 404 |
| `PUT /{id}` | 200 | 400 validación · 404 lead · 404 igual que el `POST` |

## Ofertas

`/api/crm_properties/{crmPropertyId}/offers`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar las del lead, las más nuevas primero |
| `GET /{offerId}` | traer una |
| `PUT /{offerId}` | editar: aceptar o rechazar con `status` |
| `DELETE /{offerId}` | borrar |

Una oferta rechazada no se borra, pasa a `REJECTED`. El `DELETE` es físico, para una cargada
por error.

```json
{ "amount": 90000.00, "currency": "USD", "status": "PENDING" }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `amount` | number | sí | > 0, hasta 13 enteros y 2 decimales |
| `currency` | enum `Currency` | sí | `ARS`, `USD` |
| `status` | enum `OfferStatus` | sí | `PENDING`, `ACCEPTED`, `REJECTED` |

El response trae además `id`, `crmPropertyId`, `createdAt` y `updatedAt`.

## Historial

`/api/crm_properties/{crmPropertyId}/history`

| | |
|---|---|
| `POST` | registrar un evento |
| `GET` | la línea de tiempo del lead, lo más nuevo primero |
| `GET /{historyId}` | traer un evento |

Un evento no se edita ni se borra.

```json
{ "userId": 1, "type": "CALL", "comments": "Quiere visitar el sábado" }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `userId` | number | sí | el agente que registra el evento, existente y activo |
| `type` | enum `CrmEventType` | sí | `NOTE`, `CALL`, `VISIT`, `OFFER`, `STAGE_CHANGE` |
| `comments` | string | no | |

El response trae además `id`, `crmPropertyId` y `createdAt`.

## Alertas

`/api/crm_properties/{crmPropertyId}/alerts`

| | |
|---|---|
| `POST` | crear |
| `GET` | listar las del lead, la fecha más próxima primero |
| `GET /{alertId}` | traer una |
| `PUT /{alertId}` | editar el mensaje, la fecha o pasarla a otro agente |
| `PATCH /{alertId}/complete` | darla por terminada: pasa a `DONE` |
| `DELETE /{alertId}` | borrar |

El borrado es físico.

```json
{ "userId": 1, "message": "Llamar para confirmar la visita", "alertDate": "2026-10-10T10:00:00" }
```

| Campo | Tipo | Obligatorio | Reglas |
|---|---|---|---|
| `userId` | number | sí | el agente al que le llega, existente y activo |
| `message` | string | sí | no vacío |
| `alertDate` | fecha y hora | sí | `yyyy-MM-ddTHH:mm:ss` |

Se crea en `PENDING`. El response trae además `id`, `crmPropertyId`, `status`, `expired`,
`createdAt` y `notifiedAt`. `expired` es `true` si está `PENDING` y su fecha ya pasó;
`notifiedAt` es cuándo salió su mail de recordatorio.

### Alertas próximas

`GET /api/crm_alerts/upcoming?days=7&userId=1`

Las alertas `PENDING` de todos los leads de la inmobiliaria, la más próxima primero, vencidas
incluidas. Un array sin paginar, con el mismo formato que el listado de alertas.

| Filtro | Cómo filtra |
|---|---|
| `days` | solo las que vencen dentro de esos días; sin `days`, todas |
| `userId` | las de un agente; tiene que ser de la misma inmobiliaria, si no, 404 |

### Agenda

`GET /api/crm_alerts/agenda?bucket=day&page=0&size=20`

Una fila por lead de la inmobiliaria, paginada, con el aviso que toca mostrar: el vencido más
atrasado o, si no tiene, el próximo pendiente. Solo cuentan los `PENDING`. Todos los parámetros
son opcionales.

| Parámetro | Default | Qué hace |
|---|---|---|
| `userId` | | los leads de un agente; tiene que ser de la misma inmobiliaria, si no, 404 |
| `includeOverdue` | `true` | con `false` se ignoran los vencidos; un lead con solo vencidos no sale |
| `includeWithoutAlerts` | `false` | suma al final los leads sin avisos pendientes |
| `bucket` | | `overdue`, `hour` (menos de 1 h), `day` (1 a 24 h), `week` (24 h a 7 días), `later` (más de 7 días) |
| `sort` | `proximo` | `proximo` o `lejano`; solo reordena los no vencidos |
| `page`, `size` | `0`, `20` | |

Orden: vencidos primero, el más atrasado arriba; después el resto según `sort`; al final los sin
aviso. Con `bucket` no salen los sin aviso. Un `bucket` o `sort` desconocido responde 400, igual
que un `page` negativo o un `size` menor a 1.

```json
{
  "id": 12, "peopleId": 4, "propertyId": 7, "userId": 3, "stage": "VISIT_SCHEDULED",
  "personName": "Ana García", "personPhone": "1155550000", "propertyAddress": "Av. Siempreviva 742",
  "nextAlert": { "id": 30, "crmPropertyId": 12, "userId": 3, "message": "Llamar",
                 "alertDate": "2026-11-04T10:00:00", "status": "PENDING", "expired": true,
                 "createdAt": "2026-11-01T09:00:00" },
  "pendingCount": 2,
  "overdue": true,
  "bucket": "overdue"
}
```

`id` es el del lead. Sin avisos, `nextAlert` y `bucket` vienen en `null`.

`GET /api/crm_alerts/agenda/summary?userId=1&includeOverdue=true` devuelve cuántos leads hay en
cada tramo:

```json
{ "overdue": 2, "hour": 1, "day": 3, "week": 5, "later": 4, "withoutAlerts": 6 }
```

### Recordatorios por email

Cada 5 minutos (`CRM_ALERT_CHECK_INTERVAL_MS`) se le manda un email al agente de cada alerta
`PENDING` que vence dentro de las próximas 24 horas (`CRM_ALERT_REMINDER_HOURS`).

- Se avisa una sola vez por alerta. Si un `PUT` le cambia la fecha o el agente, se vuelve a avisar.
- Si el envío falla, se reintenta en la próxima corrida mientras no haya vencido.
- Las alertas ya vencidas y las de agentes dados de baja no se avisan.
- Cada alerta trae `notifiedAt`: cuándo salió su mail. Si todavía no salió, no viene.
- El texto sale de la plantilla `CRM_ALERT_REMINDER` de la tabla `email_templates`. Se crea sola
  al arrancar si no existe, y después se puede editar en la base.

### Códigos de ofertas, historial y alertas

| Endpoint | OK | Errores |
|---|---|---|
| `POST` | 201 | 400 validación · 404 lead inexistente · 404 agente inexistente o dado de baja (historial y alertas) |
| `GET` listado | 200 | 404 lead inexistente |
| `GET /{id}` | 200 | 404 lead o registro inexistente · 404 el registro es de otro lead |
| `PUT /{id}` | 200 | 400 validación · 404 igual que arriba |
| `PATCH /{id}/complete` (alertas) | 200 | 404 igual que arriba |
| `DELETE /{id}` | 204 sin body | 404 igual que arriba |

# Analítica

`GET /api/analytics/summary?agencyId=2`

Los números de la pantalla de Analítica, ya contados, en un solo response. Cada uno ve los de
su inmobiliaria; el admin ve todas o filtra con `agencyId`, que para el resto se ignora.

```json
{
  "properties": {
    "active": 5, "inactive": 1,
    "byType": { "HOUSE": 1, "APARTMENT": 2, "PH": 1, "LAND": 1, "OFFICE": 0, ... },
    "byOperation": { "SALE": 4, "RENT": 2 }
  },
  "crm": {
    "totalLeads": 5,
    "leadsByStage": { "NEW": 1, "CONTACTED": 1, "VISIT_SCHEDULED": 0, "VISITED": 0, "NEGOTIATING": 1, "CLOSED": 1, "DISCARDED": 1 },
    "closeRate": 50.0,
    "offersByStatus": { "PENDING": 1, "ACCEPTED": 1, "REJECTED": 1 },
    "pendingAlerts": 3, "expiredAlerts": 1
  },
  "contracts": {
    "total": 2,
    "byStatus": { "ACTIVE": 1, "FINISHED": 1, "CANCELLED": 0 },
    "byType": { "SALE": 0, "RENT": 2 },
    "activeAmountByCurrency": { "ARS": 600000.00, "USD": 0 }
  },
  "agents": [
    { "userId": 3, "name": "Martin", "leads": 2, "closedLeads": 0, "expiredAlerts": 1 }
  ]
}
```

| Campo | Qué cuenta |
|---|---|
| `properties.byType`, `byOperation` | solo las activas; una con precio de venta y de alquiler cuenta en las dos |
| `crm.closeRate` | porcentaje de `CLOSED` sobre `CLOSED` + `DISCARDED`, con un decimal; 0 si no hay |
| `crm.pendingAlerts`, `expiredAlerts` | alertas `PENDING`; las vencidas son las que ya pasaron su fecha |
| `contracts.activeAmountByCurrency` | suma de los montos de los contratos `ACTIVE`, por moneda |
| `agents` | un renglón por agente con leads o alertas pendientes |

Los mapas traen siempre todas las constantes del enum, en 0 las que no tienen nada.

| OK | Errores |
|---|---|
| 200 | 403 usuario sin inmobiliaria |
