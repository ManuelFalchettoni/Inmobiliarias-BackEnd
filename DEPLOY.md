# Deploy gratuito

Todo en planes gratis. El usuario entra siempre por el dominio de Vercel; Vercel le pasa a la API
lo que va a `/api` (proxy). Así el front y la API comparten dominio, la cookie del login es de
primera parte y anda también en Safari, iPhone e incógnito.

| Parte | Servicio | Plan gratis |
|---|---|---|
| Front (React) | Vercel | Hobby |
| API (este repo, con el `Dockerfile`) | Render | Free: 512 MB, se duerme a los 15 min sin tráfico |
| Base MySQL | TiDB Cloud Starter | 5 GiB, compatible con MySQL |
| Fotos | Cloudflare R2 (10 GB) o Supabase Storage (1 GB) | |
| Mail | Brevo, por API | 300 mails por día |

Por qué estos: Vercel no corre Java. El MySQL gratis de Aiven cierra el 21/12/2026. Render
gratis bloquea los puertos de SMTP, así que el mail sale por la API HTTP de Brevo
(`BREVO_API_KEY`).

Orden: base, fotos, mail, API, front. Cada paso deja datos que usa el siguiente.

## 1. Base: TiDB Cloud Starter

1. Crear la cuenta en tidbcloud.com y un cluster **Starter**.
2. En *Connect*: generar la contraseña y anotar host, puerto (4000) y usuario (tiene un prefijo,
   `xxxx.root`).
3. Crear la base desde el *SQL Editor*: `CREATE DATABASE zaguan_inmobiliarias;`

Variables: `DB_HOST`, `DB_PORT=4000`, `DB_NAME=zaguan_inmobiliarias`, `DB_USER`, `DB_PASSWORD`,
`DB_PARAMS=&sslMode=VERIFY_IDENTITY` (TiDB pide TLS).

Las tablas las crea Flyway en el primer arranque. TiDB es compatible con MySQL pero no es MySQL:
si una migración falla, el error queda en el log de Render.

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

1. Crear un proyecto en supabase.com. En *Storage*: crear el bucket `photos` y marcarlo **Public**.
2. *Storage > Settings > S3 Connection*: activarlo y crear una access key.

Variables: `MINIO_URL=https://<ref>.supabase.co/storage/v1/s3`, `MINIO_USER`, `MINIO_PASSWORD`,
`MINIO_BUCKET=photos`, `MINIO_REGION` (la región del proyecto, por ejemplo `sa-east-1`),
`MINIO_PHOTOS_URL=https://<ref>.supabase.co/storage/v1/object/public/photos`,
`MINIO_MANAGE_BUCKET=false`.

## 3. Mail: Brevo

1. Crear la cuenta en brevo.com.
2. *Senders*: agregar y verificar la dirección que manda los mails (alcanza con un Gmail).
3. *SMTP & API > API Keys*: crear una key.

Variables: `BREVO_API_KEY`, `MAIL_FROM=Zaguán <la-direccion-verificada@gmail.com>`.
Sin dominio propio, algunos mails pueden caer en spam.

## 4. API: Render

1. En render.com: *New > Blueprint* y elegir este repo. Lee `render.yaml` y crea el servicio
   `zaguan-api` (Docker, plan free, health check en `/actuator/health`).
2. Completar las variables que pide: las de los pasos 1 a 3, más:
   - `ADMIN_EMAIL` y `ADMIN_PASSWORD`: la cuenta ADMIN de Zaguan, que se crea en el primer arranque.
   - `CORS_ORIGINS`, `FRONTEND_URL` y `BACKEND_URL`: los tres con la dirección del front en Vercel
     (`https://<proyecto>.vercel.app`). `BACKEND_URL` también va con la de Vercel: los links de
     los mails pasan por el proxy.
   - `JWT_SECRET` lo genera Render solo.
3. Anotar la dirección que le da Render (`https://zaguan-api.onrender.com`, o con un sufijo si
   ese nombre está tomado) y probar `https://.../actuator/health`: tiene que dar `{"status":"UP"}`.
   El primer deploy tarda varios minutos (compila con Maven y arranca con 0.1 CPU).

## 5. Front: Vercel

1. En el repo del front, `vercel.json`: poner en `destination` la dirección real de Render si
   no es `https://zaguan-api.onrender.com`. Commitearlo.
2. En vercel.com: *Add New > Project*, importar el repo del front. Detecta Vite solo.
3. Variable de entorno `VITE_API_URL=https://<proyecto>.vercel.app`, la misma dirección del front:
   las llamadas van a `/api` del mismo dominio y Vercel las pasa a Render.
4. Deploy. Si la dirección final de Vercel no es la que se puso en Render (`CORS_ORIGINS`,
   `FRONTEND_URL` y `BACKEND_URL`), corregirlas allá. Render redeploya solo al cambiar variables.

## 6. Que no se duerma

Render gratis apaga la API a los 15 minutos sin tráfico, y despertarla tarda uno o dos minutos.
Mientras duerme tampoco salen los recordatorios del CRM. El front corta los pedidos a los 15
segundos, así que el primer pedido después de una siesta falla.

Solución gratis: un monitor en uptimerobot.com (o cron-job.org) que pida
`https://zaguan-api.onrender.com/actuator/health` cada 10 minutos. Las 750 horas gratis del mes
alcanzan para tenerla prendida todo el mes.

## Limitaciones conocidas

- **Límite de intentos por IP:** los pedidos llegan a la API desde los servidores de Vercel, así
  que el límite de intentos (login, registro, alta de inmobiliarias) cuenta por servidor de
  Vercel y no por usuario. Con poco tráfico no se nota. Si empieza a cortar a usuarios
  legítimos, se pueden subir los `RATE_LIMIT_*`. Con dominio propio se puede resolver bien.
- **Memoria:** 512 MB es justo para Spring Boot. `JAVA_OPTS` en `render.yaml` ya está ajustado.
  Si Render muestra reinicios por memoria (*Out of memory*), bajar `MaxRAMPercentage` a 50.
- **Cambiar de dominio después:** se cambian `CORS_ORIGINS`, `FRONTEND_URL`, `BACKEND_URL`,
  `VITE_API_URL` (con redeploy del front) y el DNS. Los usuarios tienen que volver a loguearse
  una vez.
