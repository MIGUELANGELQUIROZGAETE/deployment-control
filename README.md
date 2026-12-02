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
├── config/        # SecurityConfig, JwtConfig, OtelEnvironmentPostProcessor
├── controller/    # AuthController, ProductController
├── dto/           # request/ y response/ DTOs
├── entity/        # User, Product
├── exception/     # GlobalExceptionHandler, ResourceNotFoundException
├── mapper/        # UserMapper, ProductMapper
├── repository/    # UserRepository, ProductRepository
├── security/      # JwtTokenProvider, JwtAuthenticationFilter, UserDetailsServiceImpl
└── service/       # AuthService/Impl, ProductService/Impl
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
| GET | /actuator/health/liveness, /actuator/health/readiness | No | Sondas de salud |
| GET | /actuator/prometheus | No | Métricas Prometheus |

Una escritura sin JWT válido recibe 403 (comportamiento de Spring Security sin punto de entrada configurado).

### Configuración (variables de entorno)
Todas tienen un valor por defecto que sirve para correr en local. Nunca hay secretos reales en el repo.

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/deploymentcontroldb` | Base de datos |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Credenciales de la base |
| `JWT_SECRET` | valor de desarrollo | Clave de firma del JWT. En entornos reales debe venir de un secreto |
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
- Unitarios de `ProductServiceImpl` (Mockito) y de `OtelEnvironmentPostProcessor`.
- Slice `@WebMvcTest` de `ProductController`: la lectura es pública y las escrituras sin token se rechazan.
- Una integración `@SpringBootTest` con Testcontainers 2 (`postgres:17-alpine`, `@ServiceConnection`): Flyway
  crea el esquema, Hibernate lo valida y se recorre el CRUD con JWT. **Requiere Docker.**
- JaCoCo genera el reporte XML en `backend/target/site/jacoco/jacoco.xml`.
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
- **Sin cache AOT**: se probó `-XX:AOTCacheOutput` con `-Dspring.context.exit=onRefresh` y el entrenamiento falla
  sin base de datos. En Spring Boot 4 Tomcat arranca durante el refresh del contexto e instancia el filtro JWT, que
  depende de JPA y Flyway, así que necesita conexión a PostgreSQL. Según la convención, se omite.
- **Frontend**: multi-stage `node:24-alpine` → `nginxinc/nginx-unprivileged:alpine`, puerto 8080.
