# Deploy gratuito

Todo en planes gratis. El usuario entra siempre por el dominio de Vercel; Vercel le pasa a la API
lo que va a `/api` (proxy). Así el front y la API comparten dominio, la cookie del login es de
primera parte y anda también en Safari, iPhone e incógnito.

| Parte | Servicio | Plan gratis |
|---|---|---|
| Front (React) | Vercel | Hobby |
| API (este repo, con el `Dockerfile`) | Railway | Free: US$5 de uso por mes, 0,5 GB de RAM por servicio |
| Base MySQL | TiDB Cloud Starter | 5 GiB, compatible con MySQL |
| Fotos | Cloudflare R2 (10 GB) o Supabase Storage (1 GB) | |
| Mail | Brevo, por API | 300 mails por día |

Por qué estos: Vercel no corre Java. El MySQL gratis de Aiven cierra el 21/12/2026. Railway
bloquea los puertos de SMTP en los planes Free y Hobby, así que el mail sale por la API HTTP de
Brevo (`BREVO_API_KEY`).

Orden: base, fotos, mail, API, front. Cada paso deja datos que usa el siguiente.

## 1. Base: TiDB Cloud Starter

1. Crear la cuenta en tidbcloud.com y un cluster **Starter**.
2. En *Connect*: generar la contraseña y anotar host, puerto (4000) y usuario (tiene un prefijo,
   `xxxx.root`).
3. Crear la base desde el *SQL Editor*: `CREATE DATABASE zaguan_inmobiliarias;`

Variables: `DB_HOST`, `DB_PORT=4000`, `DB_NAME=zaguan_inmobiliarias`, `DB_USER`, `DB_PASSWORD`,
`DB_PARAMS=&sslMode=VERIFY_IDENTITY` (TiDB pide TLS).

Las tablas las crea Flyway en el primer arranque. TiDB es compatible con MySQL pero no es MySQL:
si una migración falla, el error queda en los logs del deploy en Railway.

- Las migraciones nuevas van con un cambio por `ALTER TABLE`: TiDB rechaza modificar una
  columna y agregarle un índice en el mismo (`Unsupported operate same column`).
- Si una migración falla, la base queda a medio migrar y Flyway no arranca más
  (`Detected failed migration`). Con la base vacía, lo más simple es correr
  `DROP DATABASE zaguan_inmobiliarias; CREATE DATABASE zaguan_inmobiliarias;` y reiniciar el
  deploy, pero solo después de que el deploy con el arreglo sea el único activo: un reintento del
  deploy viejo la vuelve a romper.

## 2. Fotos

### Opción A: Cloudflare R2

1. En el panel de Cloudflare, R2: crear el bucket (por ejemplo `zaguan-photos`). Cloudflare
   puede pedir una tarjeta para activar R2, aunque no cobra dentro del plan gratis.
2. En el bucket, *Settings > Public Development URL*: activarla. Esa dirección
   (`https://pub-xxxx.r2.dev`) es `MINIO_PHOTOS_URL`.
3. *Manage API tokens*: crear un token con *Object Read & Write* para ese bucket. Da un
   Access Key ID y un Secret Access Key.

Variables: `MINIO_URL=https://<account-id>.r2.cloudflarestorage.com`, `MINIO_USER` (Access Key ID),
`MINIO_PASSWORD` (Secret), `MINIO_BUCKET=zaguan-photos`, `MINIO_REGION=auto`,
`MINIO_PHOTOS_URL=https://pub-xxxx.r2.dev`, `MINIO_MANAGE_BUCKET=false`.

### Opción B: Supabase Storage (sin tarjeta)

1. Crear un proyecto en supabase.com, en la región más cerca de los usuarios (São Paulo,
   `sa-east-1`): las fotos las baja el navegador directo de Supabase.
2. En *Storage*: crear el bucket `photos` y marcarlo **Public**.
3. *Project Settings > API Keys*: copiar una **Secret key** (`sb_secret_...`). Sube y borra
   saltándose los permisos de Supabase, así que va solo en Railway.

Variables: `PHOTO_STORAGE=supabase`, `SUPABASE_URL=https://<ref>.supabase.co`,
`SUPABASE_SECRET_KEY`, `SUPABASE_BUCKET=photos`. Las `MINIO_*` no hacen falta.

La app va por la API HTTP de Supabase y no por su S3: el cliente de MinIO no acepta una
dirección con ruta, y la del S3 de Supabase la lleva (`/storage/v1/s3`). Las access keys de
*Storage > S3* no se usan.

## 3. Mail: Brevo

1. Crear la cuenta en brevo.com.
2. *Senders*: agregar y verificar la dirección que manda los mails (alcanza con un Gmail).
3. *SMTP & API > API Keys*: crear una key.

Variables: `BREVO_API_KEY`, `MAIL_FROM=Zaguán <la-direccion-verificada@gmail.com>`.
Sin dominio propio, algunos mails pueden caer en spam.

## 4. API: Railway

1. En railway.com, entrar con GitHub (el plan Free no pide tarjeta). *New Project > Deploy from
   GitHub repo* y elegir este repo. Railway lee `railway.json`: construye con el `Dockerfile` y
   da el deploy por bueno cuando `/actuator/health` responde.
2. En el servicio, *Variables > Raw Editor*, pegar esto completando los valores (los de los
   pasos 1 a 3 y los de abajo) y guardar:

   ```
   PORT=8080
   JAVA_OPTS=-XX:MaxRAMPercentage=55 -XX:+UseSerialGC -Xss512k -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=192m
   DB_POOL_SIZE=5
   SERVER_TOMCAT_THREADS_MAX=40

   DB_HOST=
   DB_PORT=4000
   DB_NAME=zaguan_inmobiliarias
   DB_USER=
   DB_PASSWORD=
   DB_PARAMS=&sslMode=VERIFY_IDENTITY

   # Fotos con Supabase (opción B). Con R2, en vez de estas cuatro van las MINIO_* de la opción A
   PHOTO_STORAGE=supabase
   SUPABASE_URL=
   SUPABASE_SECRET_KEY=
   SUPABASE_BUCKET=photos

   BREVO_API_KEY=
   MAIL_FROM=

   CORS_ORIGINS=https://<proyecto>.vercel.app
   FRONTEND_URL=https://<proyecto>.vercel.app
   BACKEND_URL=https://<proyecto>.vercel.app

   JWT_SECRET=
   ADMIN_EMAIL=
   ADMIN_PASSWORD=
   ```

   - `JAVA_OPTS`: 0,5 GB en total, así que heap chico, GC serial (usa menos memoria que G1) y
     stacks de thread más chicos.
   - `CORS_ORIGINS`, `FRONTEND_URL` y `BACKEND_URL`: los tres con la dirección del front en
     Vercel. `BACKEND_URL` también, porque los links de los mails pasan por el proxy.
   - `JWT_SECRET`: mínimo 32 caracteres, por ejemplo `openssl rand -base64 48`.
   - `ADMIN_EMAIL` y `ADMIN_PASSWORD`: la cuenta ADMIN de Zaguan, que se crea en el primer arranque.
3. *Settings > Networking > Generate Domain*, con el puerto 8080. Railway da una dirección
   `https://<algo>.up.railway.app`. Probar `https://<algo>.up.railway.app/actuator/health`: tiene
   que dar `{"status":"UP"}`. El primer deploy tarda varios minutos (compila con Maven).
4. *Settings > Deploy*: dejar **Serverless** apagado, si no la API se duerme sin tráfico y el
   primer pedido tarda lo que tarda Spring en arrancar.

Cada push a `main` redeploya solo. Cambiar variables también dispara un redeploy.

## 5. Front: Vercel

1. En el repo del front, `vercel.json`: poner en `destination` la dirección de Railway
   (`https://<algo>.up.railway.app`). Commitearlo.
2. En vercel.com: *Add New > Project*, importar el repo del front. Detecta Vite solo.
3. Variable de entorno `VITE_API_URL=https://<proyecto>.vercel.app`, la misma dirección del front:
   las llamadas van a `/api` del mismo dominio y Vercel las pasa a Railway.
4. Deploy. Si la dirección final de Vercel no es la que se puso en Railway (`CORS_ORIGINS`,
   `FRONTEND_URL` y `BACKEND_URL`), corregirlas allá.

## 6. Crédito del plan Free

Railway cobra por uso (RAM, CPU y tráfico) y el plan Free da US$5 por mes. Prendida todo el mes,
la API con 0,5 GB anda cerca de ese número. Si se termina el crédito, Railway la frena hasta el
mes siguiente o hasta pasar a Hobby (US$5 por mes, con US$5 de uso incluidos).

- El consumo se ve en *Workspace > Usage*. Conviene mirarlo los primeros días para ver a qué
  ritmo va.
- Si se acerca al límite: bajar `MaxRAMPercentage` a 50 o pasar a Hobby.
- Si Railway igual la duerme sin tráfico, un monitor en uptimerobot.com (o cron-job.org) que
  pida `/actuator/health` cada 10 minutos la mantiene despierta. Mientras duerme tampoco salen
  los recordatorios del CRM.

## Limitaciones conocidas

- **Límite de intentos por IP:** los pedidos llegan a la API desde los servidores de Vercel, así
  que el límite de intentos (login, registro, alta de inmobiliarias) cuenta por servidor de
  Vercel y no por usuario. Con poco tráfico no se nota. Si empieza a cortar a usuarios
  legítimos, se pueden subir los `RATE_LIMIT_*`. Con dominio propio se puede resolver bien.
- **Memoria:** 0,5 GB es justo para Spring Boot. `JAVA_OPTS` del paso 4 ya está ajustado. Si
  Railway muestra reinicios por memoria (*Out of memory*), bajar `MaxRAMPercentage` a 50.
- **Cambiar de dominio después:** se cambian `CORS_ORIGINS`, `FRONTEND_URL`, `BACKEND_URL`,
  `VITE_API_URL` (con redeploy del front) y el DNS. Los usuarios tienen que volver a loguearse
  una vez.
