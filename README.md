# Java Spring Boot Backend Demo

A small, **stateless**, production-ready REST API built with **Java 21, Spring Boot 4 and Maven**. It provides GET and POST endpoints, health checks, request validation and consistent JSON error responses ([RFC 9457 Problem Details](https://www.rfc-editor.org/rfc/rfc9457)).

It ships as a single executable JAR and a small Docker image, so it runs on any container platform or on a plain VM with Java 21.

- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [API](#api)
- [Local setup](#local-setup)
- [Environment variables](#environment-variables)
- [Build and test](#build-and-test)
- [Docker](#docker)
- [Deployment](#deployment)
- [Platform support and limitations](#platform-support-and-limitations)
- [Production notes](#production-notes)

## Tech stack

| | |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1 (Spring MVC, Bean Validation, Actuator) |
| Build | Maven (via the included Maven Wrapper, `./mvnw`) |
| Tests | JUnit 5 + MockMvc |
| Container | Multi-stage Docker: Maven/JDK 21 (build) → Temurin JRE 21 Alpine (run, non-root) |

There is no database and no Lombok. The only runtime starters are `webmvc`, `validation` and `actuator`.

## Project structure

```
java-springboot-backend-demo/
├── .github/workflows/ci.yml          # Build + tests + Docker smoke test on GitHub Actions
├── .mvn/wrapper/                     # Maven Wrapper config
├── src/main/java/com/example/demo/
│   ├── DemoApplication.java
│   ├── config/CorsConfig.java        # CORS origins from env
│   ├── controller/
│   │   ├── ItemController.java       # GET /api/items, GET /api/items/{id}, POST /api/items
│   │   └── InfoController.java       # GET / and GET /api/info
│   ├── dto/                          # ItemRequest (validated), ItemResponse
│   ├── exception/                    # ResourceNotFoundException, GlobalExceptionHandler
│   ├── model/Item.java
│   └── service/ItemService.java      # Thread-safe in-memory store (demo)
├── src/main/resources/
│   ├── application.yml               # All settings, overridable by env vars
│   └── application-prod.yml          # JSON logs for production
├── src/test/java/.../ApiIntegrationTest.java
├── .dockerignore
├── .env.example
├── Dockerfile
├── fly.toml                          # Fly.io
├── render.yaml                       # Optional Render Blueprint
├── mvnw / mvnw.cmd
└── pom.xml
```

## API

Base URL locally: `http://localhost:8080`

| Method | Path | Description | Success |
|---|---|---|---|
| GET | `/` or `/api/info` | Service name, version, active profiles | 200 |
| GET | `/api/items` | List all items | 200 |
| GET | `/api/items/{id}` | Get one item | 200 |
| POST | `/api/items` | Create an item | 201 + `Location` header |
| GET | `/actuator/health` | Overall health | 200 `{"status":"UP"}` |
| GET | `/actuator/health/liveness` | Liveness probe | 200 |
| GET | `/actuator/health/readiness` | Readiness probe | 200 |

### Examples

```bash
curl http://localhost:8080/api/items

curl http://localhost:8080/api/items/1

curl -i -X POST http://localhost:8080/api/items \
  -H "Content-Type: application/json" \
  -d '{"name":"Coffee Mug","description":"350 ml","price":12.99,"quantity":40}'
```

`POST /api/items` body:

| Field | Type | Rules |
|---|---|---|
| `name` | string | required, not blank, max 100 chars |
| `description` | string | optional, max 500 chars |
| `price` | number | required, ≥ 0, max 2 decimals |
| `quantity` | integer | required, 0 – 1,000,000 |

### Error format

Every error uses `Content-Type: application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Invalid request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/items",
  "errors": {
    "name": "name is required",
    "price": "price must be zero or greater"
  }
}
```

| Situation | Status |
|---|---|
| Validation failed (body or path) | 400 (with `errors` map) |
| Malformed JSON / wrong parameter type | 400 |
| Item or route not found | 404 |
| Wrong HTTP method | 405 |
| Wrong `Content-Type` | 415 |
| Unexpected server error | 500 (no stack trace; details are logged) |

> **About storage:** items are kept **in memory** to keep the demo dependency-free. They reset when the app restarts and are **not shared between instances**. The app itself is stateless: no HTTP sessions and no local files. For real use, replace `ItemService` with a database-backed repository, for example Spring Data JPA with PostgreSQL.

## Local setup

Requirements: **Java 21** (e.g. [Eclipse Temurin](https://adoptium.net/)). Maven is optional because the wrapper downloads it.

```bash
git clone https://github.com/<your-user>/java-springboot-backend-demo.git
cd java-springboot-backend-demo
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
# → http://localhost:8080/api/items
```

With environment variables from a `.env` file (macOS/Linux):

```bash
cp .env.example .env
set -a; source .env; set +a
./mvnw spring-boot:run
```

## Environment variables

Spring Boot doesn't read `.env` files on its own. Set variables in your shell, with `docker run --env-file .env`, or in your platform's dashboard.

| Variable | Default | Description |
|---|---|---|
| `PORT` | `8080` | HTTP port. Render, Railway, Fly.io, Heroku and Cloud Run set this automatically. |
| `SPRING_PROFILES_ACTIVE` | *(none)*; `prod` in Docker | `prod` turns on JSON (ECS) logs and turns off the banner |
| `APP_NAME` | `java-springboot-backend-demo` | Name returned by `/api/info` |
| `APP_CORS_ALLOWED_ORIGINS` | `*` | Comma-separated browser origins allowed to call `/api/**`. Wildcard patterns such as `https://*.netlify.app` are allowed. |
| `LOG_LEVEL` | `INFO` | Root log level |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError` | JVM flags (Docker image only) |

Any other Spring property can also be set through an environment variable. For example, `SERVER_SHUTDOWN=immediate` sets `server.shutdown`.

## Build and test

```bash
./mvnw verify                 # compile + run tests + package
java -jar target/app.jar      # run the packaged app
```

The build produces `target/app.jar`, a self-contained executable JAR.

## Docker

```bash
docker build -t java-springboot-backend-demo .

docker run --rm -p 8080:8080 java-springboot-backend-demo
# with your settings:
docker run --rm -p 8080:8080 --env-file .env java-springboot-backend-demo
```

What the image does:

- Two stages, so the runtime image contains only the JRE and the JAR, not Maven or the JDK.
- Runs as a **non-root** user.
- Sizes the JVM heap from the container memory limit (`MaxRAMPercentage=75`).
- Has a Docker `HEALTHCHECK` on `/actuator/health/liveness`.
- Shuts down gracefully on `SIGTERM`: in-flight requests get up to 20 s to finish.

## Deployment

### Render (Docker)
Render has **no native Java runtime**, so it uses the Dockerfile.

- **Option A, dashboard:** *New → Web Service* → connect the repo → **Language: Docker**. Set the health check path to `/actuator/health/readiness` and add env variables.
- **Option B, Blueprint:** *New → Blueprint* → choose the repo. Render reads `render.yaml`.

Render injects `PORT`, and the app listens on it automatically.
*Limitation:* free instances spin down after a period of inactivity, so the first request after idle takes a while (JVM start-up).

### Railway
1. *New Project → Deploy from GitHub repo*.
2. Railway detects the `Dockerfile` and builds it. It sets `PORT`.
3. *Settings → Networking → Generate Domain*. Add variables under *Variables*.

### Fly.io
```bash
fly launch --no-deploy     # detects fly.toml/Dockerfile; choose a unique app name
fly deploy
fly secrets set APP_CORS_ALLOWED_ORIGINS=https://your-frontend.example.com   # optional
```
`fly.toml` sets the internal port (8080), HTTPS, a readiness health check, 512 MB RAM and auto-stop/auto-start for idle machines. Change `primary_region` to the region nearest your users.

### VPS (Ubuntu, Debian, etc.)
**Option A: Docker**
```bash
docker build -t java-springboot-backend-demo .
docker run -d --name api --restart unless-stopped \
  --env-file .env -p 127.0.0.1:8080:8080 java-springboot-backend-demo
```

**Option B: plain Java + systemd**
```bash
sudo apt install openjdk-21-jre-headless
./mvnw -B package -DskipTests
sudo mkdir -p /opt/api && sudo cp target/app.jar /opt/api/
```
`/etc/systemd/system/api.service`:
```ini
[Unit]
Description=Spring Boot demo API
After=network.target

[Service]
User=www-data
WorkingDirectory=/opt/api
Environment=SPRING_PROFILES_ACTIVE=prod
Environment=PORT=8080
ExecStart=/usr/bin/java -XX:MaxRAMPercentage=75 -jar /opt/api/app.jar
SuccessExitStatus=143
Restart=on-failure

[Install]
WantedBy=multi-user.target
```
```bash
sudo systemctl daemon-reload && sudo systemctl enable --now api
```

Either way, put a reverse proxy with TLS in front. For example, Caddy (`your-domain.com { reverse_proxy 127.0.0.1:8080 }`) or nginx with Let's Encrypt. The app already honours `X-Forwarded-*` headers.

### Other Docker hosts
The same image works on **Google Cloud Run** (`gcloud run deploy --source . --port 8080`), **AWS App Runner / ECS**, **Azure Container Apps**, **DigitalOcean App Platform**, **Koyeb**, **Kubernetes** and others. Point the platform's health check at `/actuator/health/readiness`, and the liveness probe at `/actuator/health/liveness`.

### Heroku (without Docker)
Heroku's Java buildpack can build the Maven project directly. Add a `system.properties` file with `java.runtime.version=21`. Heroku sets `PORT`, which the app already uses. Heroku has no free tier.

## Platform support and limitations

| Platform | Supported | Method | Config in repo | Notes |
|---|---|---|---|---|
| Render | ✅ | Docker | `render.yaml` (optional) | No native Java runtime; free tier sleeps when idle |
| Railway | ✅ | Dockerfile | none | Usage-based pricing |
| Fly.io | ✅ | Dockerfile + `flyctl` | `fly.toml` | App name must be globally unique |
| VPS | ✅ | Docker or `java -jar` + systemd | samples above | You manage TLS, updates and monitoring |
| Cloud Run / App Runner / Azure Container Apps / Kubernetes | ✅ | Container image | none | Expect cold starts when scaled to zero |
| Heroku | ✅ | Java buildpack | add `system.properties` | Paid plans only |
| **Vercel** | ❌ | — | — | No Java runtime; serverless functions can't host a long-running JVM server |
| **Netlify** | ❌ | — | — | Static sites and JS/Go functions only |
| **Cloudflare Pages / Workers** | ❌ | — | — | No JVM. Cloudflare's container product can run Docker images, but it is a separate, paid offering not covered here. |
| GitHub Pages | ❌ | — | — | Static files only |

General notes:

- **Memory:** a Spring Boot JVM needs roughly **256–512 MB**. Very small free instances may be too tight. Use at least 512 MB where you can.
- **Cold starts:** platforms that scale to zero (Render free, Fly auto-stop, Cloud Run) restart the JVM on the first request after idle. That takes several seconds.
- **Scaling out:** with more than one instance, each one has its own in-memory items. Use a database before scaling horizontally.
- Free tiers and pricing change often. Check each provider's current pricing page.

## Production notes

- Stateless: no sessions or local files, so you can run any number of instances behind a load balancer (once storage is external).
- Only the `health` and `info` actuator endpoints are exposed, and health details are hidden.
- Stack traces and exception messages are never returned to clients.
- Restrict `APP_CORS_ALLOWED_ORIGINS` to your frontend's domain(s) in production.
- Graceful shutdown is enabled (`server.shutdown=graceful`, 20 s timeout).

## License

MIT. Use it freely as a starting point.
