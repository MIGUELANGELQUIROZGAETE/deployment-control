# deployment-control

Catálogo de productos con login JWT: backend en Spring Boot (Java) y frontend en Angular.
En el laboratorio de CI/CD cumple el rol de sistema sano `deployment-control`. Sus componentes están declarados en
[`catalog-info.yaml`](catalog-info.yaml):

| Componente | Tipo | Ruta | Puerto | Descripción |
|---|---|---|---|---|
| `catalog-api` | springboot | `backend/` | 8080 | API del catálogo. La consumen `order-api` y `report-service` |
| `deployment-control-ui` | angular | `frontend/` | 8080 | Interfaz web (nginx sin privilegios) |

## Estructura

```
.
├── backend/              # Spring Boot API (Java 25, Maven), con su Dockerfile y sus tests
├── frontend/             # Angular 22, con su Dockerfile y sus tests (Vitest)
├── contracts/openapi.yaml  # Contrato OpenAPI 3.1 de catalog-api
├── k6/smoke.js           # Smoke test contra BASE_URL
├── catalog-info.yaml     # Metadatos del sistema para la plataforma
└── Jenkinsfile           # Pipeline estándar de la plataforma (@Library('platform@v1'))
```

El despliegue ya no vive en este repo: se eliminó la carpeta `k8s/` y los manifiestos están ahora en el repo `gitops`
(chart común de la plataforma).

## Backend (catalog-api)

### Tecnologías
- Java 25, Spring Boot 4.1.2
- Spring Security + JWT (jjwt 0.13.0)
- Spring Data JPA + PostgreSQL, esquema versionado con Flyway
- Actuator + Micrometer (Prometheus) + OpenTelemetry, logs JSON en formato ECS
- Lombok, Bean Validation

### Estructura
```
backend/src/main/java/com/deploymentcontrol/
├── config/        # SecurityConfig, JwtConfig, AdminBootstrap, OtelEnvironmentPostProcessor
├── controller/    # AuthController, ProductController, AdminController
├── dto/           # request/ y response/ DTOs
├── entity/        # User, Product
├── exception/     # GlobalExceptionHandler, ResourceNotFoundException
├── mapper/        # UserMapper, ProductMapper
├── repository/    # UserRepository, ProductRepository
├── security/      # JwtTokenProvider, JwtAuthenticationFilter, UserDetailsServiceImpl
└── service/       # AuthService/Impl, ProductService/Impl, AdminService/Impl
backend/src/main/resources/db/migration/   # Migraciones Flyway (V1__init.sql)
```

### Endpoints
Todas las respuestas usan el envoltorio `{"success": bool, "message": "...", "data": ...}`.
Si algo no existe, la respuesta es 404 con `{"success": false, "message": "...", "data": null}`.

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| POST | /api/auth/register | No | Registrar usuario |
| POST | /api/auth/login | No | Iniciar sesión (retorna JWT) |
| GET | /api/products/ | **No (público)** | Listar productos |
| GET | /api/products/{id} | **No (público)** | Obtener producto |
| POST | /api/products/ | JWT | Crear producto |
| PUT | /api/products/{id} | JWT | Actualizar producto |
| DELETE | /api/products/{id} | JWT | Eliminar producto |
| GET | /api/admin/users | JWT con rol `ADMIN` | Listar usuarios (id, username, rol) |
| POST | /api/admin/users/{id}/promote | JWT con rol `ADMIN` | Subir un usuario al rol `ADMIN` |
| GET | /actuator/health/liveness, /actuator/health/readiness | No | Sondas de salud |
| GET | /actuator/prometheus | No | Métricas Prometheus |

Una petición sin JWT válido recibe 401. Un usuario autenticado sin el rol necesario en `/api/admin/**` recibe 403.
Ambas respuestas llevan el envoltorio de error (`success: false`, un `message` claro y `data: null`).

### Roles y administración
- Cada usuario tiene un rol persistido (`users.role`): `ROLE_USER` al registrarse (el registro público nunca crea
  admins) o `ROLE_ADMIN`. El rol se lee de la base en cada petición, así que un `promote` surte efecto con el mismo JWT.
- `/api/admin/**` exige `hasRole('ADMIN')` en `SecurityConfig`.
- El primer admin sale de `APP_BOOTSTRAP_ADMIN_PASSWORD`: si está definida, al arrancar se crea (o se corrige) el
  usuario `admin` con esa contraseña. Si no está definida, no existe ningún admin; el código no trae credenciales por
  defecto. La contraseña debe venir de un secreto del entorno.

```bash
APP_BOOTSTRAP_ADMIN_PASSWORD='<contraseña-del-admin>' mvn spring-boot:run   # en backend/
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"<contraseña-del-admin>"}' | jq -r .data.token)
curl -s localhost:8080/api/admin/users -H "Authorization: Bearer $TOKEN"
curl -s -X POST localhost:8080/api/admin/users/2/promote -H "Authorization: Bearer $TOKEN"
```

### Configuración (variables de entorno)
Todas tienen un valor por defecto que sirve para correr en local. Nunca hay secretos reales en el repo.

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/deploymentcontroldb` | Base de datos |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Credenciales de la base |
| `JWT_SECRET` | valor de desarrollo | Clave de firma del JWT. En entornos reales debe venir de un secreto |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | (vacío) | Contraseña del usuario `admin` inicial. Sin ella no se crea ningún admin |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` | Orígenes CORS, separados por coma |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | (vacío) | Las trazas solo se exportan por OTLP si está definida |
| `OTEL_SERVICE_NAME` | `catalog-api` | Nombre del servicio en trazas y logs |

El esquema lo crea Flyway (`ddl-auto=validate`). Si se apunta a una base que ya tenía las tablas (creadas antes con
`ddl-auto=update`), hay que arrancar con `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` y `SPRING_FLYWAY_BASELINE_VERSION=1`.

### Ejecutar localmente
```bash
# PostgreSQL local
docker run -d --name catalog-pg -e POSTGRES_DB=deploymentcontroldb -e POSTGRES_PASSWORD=postgres \
  -p 5432:5432 postgres:17-alpine

cd backend
mvn spring-boot:run
```

### Tests
```bash
cd backend
mvn -B verify
```
- Unitarios (Mockito) de los servicios, del proveedor y el filtro JWT, de `AdminBootstrap` y de `OtelEnvironmentPostProcessor`.
- Slices `@WebMvcTest` de `ProductController`, `AuthController` y `AdminController`: la lectura de productos es pública,
  las escrituras sin token se rechazan y el área admin responde 401 sin token, 403 con rol `USER` y 200 con rol `ADMIN`.
- Una integración `@SpringBootTest` con Testcontainers 2 (`postgres:17-alpine`, `@ServiceConnection`): Flyway
  crea el esquema, Hibernate lo valida, se recorre el CRUD con JWT y se comprueba el área admin de punta a punta.
  **Requiere Docker.**
- JaCoCo genera el reporte XML en `backend/target/site/jacoco/jacoco.xml`. El pipeline excluye `*IntegrationTest` y
  `*IT` (el pod no tiene Docker): la cobertura de líneas con solo los demás tests es de ~91 %.
- Maven Enforcer exige Java 25 o superior y bloquea `log4j-core` menor a 2.17.1.

## Frontend (deployment-control-ui)

### Tecnologías
- Angular 22 (standalone, signals, Signal Forms), Angular Router, HttpClient, Vitest

### Páginas
- `/login` - Inicio de sesión
- `/register` - Registro de usuario
- `/products` - CRUD de productos (protegida en la interfaz; la lectura de la API es pública)

### Ejecutar localmente
```bash
cd frontend
npm ci
npm start
# Disponible en http://localhost:4200 (proxy.conf.json envía /api a http://localhost:8080)
```

### Tests
```bash
cd frontend
npx ng test --watch=false
```

La interfaz llama a la API con rutas relativas (`/api/...`). nginx **no** hace proxy: en la plataforma enruta el
gateway APISIX.

## Contrato

[`contracts/openapi.yaml`](contracts/openapi.yaml) (OpenAPI 3.1) describe los endpoints de autenticación y de productos
tal como están implementados. El CI lo compara con `oasdiff breaking` para detectar cambios incompatibles.

```bash
oasdiff breaking contracts/openapi.yaml <otro-openapi.yaml>
```

## Smoke test (k6)
```bash
k6 run -e BASE_URL=http://localhost:8080 k6/smoke.js
```
Hace `GET /api/products/` y exige p95 menor a 500 ms y menos de 1 % de errores.

## Docker

```bash
# Backend (catalog-api): no requiere compilar antes, el Dockerfile construye con Maven
docker build -t deployment-control/catalog-api:dev backend

# Frontend (nginx sin privilegios, puerto 8080, /healthz, log de acceso en JSON)
docker build -t deployment-control/ui:dev frontend
```

- **Backend**: multi-stage `maven:3.9-eclipse-temurin-25` → `eclipse-temurin:25-jre-alpine`, jar extraído con
  `-Djarmode=tools extract`, usuario no-root (uid 10001) y `-XX:MaxRAMPercentage=70`.
- **Parches de alpine**: las dos imágenes ejecutan `apk upgrade --no-cache` en la etapa final, antes de bajar a un
  usuario sin privilegios, para que `trivy image` (HIGH/CRITICAL con parche) no marque CVE ya corregidos en la base.
- **Sin cache AOT**: se probó `-XX:AOTCacheOutput` con `-Dspring.context.exit=onRefresh` y el entrenamiento falla
  sin base de datos. En Spring Boot 4 Tomcat arranca durante el refresh del contexto e instancia el filtro JWT, que
  depende de JPA y Flyway, así que necesita conexión a PostgreSQL. Según la convención, se omite.
- **Frontend**: multi-stage `node:24-alpine` → `nginxinc/nginx-unprivileged:alpine`, puerto 8080 y `USER 101`
  (nginx sin privilegios, uid numérico para que Kubernetes pueda verificar `runAsNonRoot`).

## Barrera local de secretos (gitleaks)

El repo trae un hook `pre-commit` que ejecuta `gitleaks git --pre-commit --staged --redact` sobre lo que se va a
commitear. Actívalo una vez por clon:

```bash
git config core.hooksPath .githooks
```

Requiere [gitleaks](https://github.com/gitleaks/gitleaks) instalado; si no está, el hook avisa y cancela el commit.
`.gitattributes` fuerza saltos de línea LF para que el hook (un script `sh`) funcione igual en Windows.

## Análisis estático en GitHub (CodeQL)

[`.github/workflows/codeql.yml`](.github/workflows/codeql.yml) analiza Java y JavaScript/TypeScript en cada push a
`main` y `dev`, en los pull requests hacia `main` y una vez por semana. Las acciones están fijadas por SHA de commit.
