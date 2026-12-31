<div align="center">

# Movements API

**El backend de Movements: finanzas personales y compartidas, en tiempo real.**
Registrá movimientos, servicios, ingresos, presupuestos y metas de ahorro, solo o en un workspace con tu familia.

![Java](https://img.shields.io/badge/Java-25-ed8b00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6db33f?logo=springboot&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479a1?logo=mysql&logoColor=white)
![OpenID Connect](https://img.shields.io/badge/Auth-OpenID%20Connect-4d4d4d?logo=openid&logoColor=white)

<img src="docs/architecture.svg" alt="Arquitectura de api-movements: cliente, Spring Security, controllers, servicios, MySQL, Redis, RabbitMQ y WebSocket" width="900" />

</div>

---

## Qué hace

| Área | Para qué sirve |
| --- | --- |
| **Movimientos** | Débitos, créditos, ingresos y reintegros con categorías, cuotas, bancos y varias monedas. |
| **Servicios e ingresos** | Pagos recurrentes con seguimiento de pago e ingresos fijos que se cargan solos cada mes. |
| **Presupuestos** | Un monto por categoría y moneda (mensual, anual o único) con alertas al cruzar el umbral. |
| **Cierre de mes** | Resumen del mes anterior (gastado, ahorrado, categoría top, aporte de cada miembro), disponible en `/v1/users/me`. |
| **Metas, rachas e insights** | Metas de ahorro, insignias por cumplir presupuestos y proyecciones. |
| **Workspaces** | Compartí datos con otras personas con roles `OWNER`, `COLLABORATOR` y `READ_ONLY`. |
| **Tiempo real** | Todo cambio se publica por WebSocket (STOMP/SockJS) a los demás miembros del workspace. |

Usuarios, workspaces e invitaciones viven en [api-identity](https://github.com/matiasferrerovilas/api-identity); esta API solo guarda los datos financieros.

---

## Tutorial: levantarlo en tu máquina

### Requisitos

- **Java 25** (JDK) y Gradle (se usa el wrapper `./gradlew`).
- **Docker**, para MySQL, RabbitMQ y Redis (y para los tests de integración).
- [api-identity](https://github.com/matiasferrerovilas/api-identity) corriendo en `http://localhost:8082` (o definí `IDENTITY_API_URL`).
- Un proveedor OpenID Connect accesible (por ejemplo Keycloak), configurado en api-identity.

### Pasos

```bash
# 1. Clonar
git clone https://github.com/matiasferrerovilas/api-movements.git
cd api-movements

# 2. Levantar las dependencias (MySQL, RabbitMQ, Redis/Valkey)
docker compose -f docker-compose/docker-compose.yml up -d mysql rabbitmq redis

# 3. Correr la API con el perfil dev
./gradlew bootRun --args='--spring.profiles.active=dev'
```

Las credenciales de desarrollo están en `src/main/resources/application-dev.yaml` y coinciden con las del compose. La API queda en <http://localhost:8081> y Liquibase crea el schema solo.

### Probala con datos de ejemplo

El perfil `demo` carga unos meses de movimientos, presupuestos, una suscripción, ingresos y metas:

```bash
./gradlew bootRun --args='--spring.profiles.active=demo'
```

- Solo corre con el perfil `demo` y es idempotente: reiniciar no duplica datos.
- Asume que existe el workspace `1` (el perfil `demo` de api-identity lo crea).

### Documentación interactiva

Con la API corriendo (fuera de producción):

- Swagger UI: <http://localhost:8081/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8081/v3/api-docs>

### Autenticación

La configuración de OIDC se guarda en api-identity, no en variables de entorno de esta API.

1. Arrancá api-identity. Si todavía no está configurado, escribe en el log un `Setup token`.
2. Completá el setup desde su frontend, o con `POST /v1/setup`:

```bash
curl -X POST http://localhost:8082/v1/setup -H 'Content-Type: application/json' -d '{
  "token": "<setup token>",
  "settings": {
    "issuerUrl": "https://keycloak.example.com/realms/your-realm",
    "clients": { "movements": "fe-movements" }
  }
}'
```

Sirve cualquier proveedor OpenID Connect que firme con RS256. El token necesita el claim `email` y los roles `ROLE_ADMIN`, `ROLE_FAMILY` o `ROLE_GUEST` (por defecto en `realm_access.roles`). Movements vuelve a leer la configuración cada minuto.

Después pedile un token a tu proveedor y mandalo en cada request:

```
Authorization: Bearer <token>
```

---

## Tutorial: probar un endpoint

```bash
# Tu usuario y workspaces
curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/v1/users/me

# Movimientos del workspace (paginado, con filtros)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8081/v1/movement?type=DEBITO&size=20"

```

La lista completa de endpoints está en Swagger.

---

## Scripts útiles

| Comando | Qué hace |
| --- | --- |
| `./gradlew bootRun --args='--spring.profiles.active=dev'` | Levanta la API en desarrollo. |
| `./gradlew test` | Corre los tests (Spock + Testcontainers). |
| `./gradlew checkstyleMain checkstyleTest` | Corre checkstyle. |
| `./gradlew test checkstyleMain checkstyleTest` | Las dos cosas; es lo que se espera antes de dar un cambio por terminado. |
| `docker build -t movements-api .` | Construye la imagen nativa con GraalVM. |

---

## Cómo está armado

El diagrama de arriba resume el flujo: cada request pasa por Spring Security (JWT), los controllers y los servicios de dominio, que escriben en MySQL. Los eventos se publican por WebSocket **recién después del commit**, y las invitaciones llegan por RabbitMQ desde api-identity.

- **Stack:** Java 25 · Spring Boot 4.1 · Spring Data JPA · Liquibase · MapStruct · Spring AOP · Redis (caché y rate limit) · RabbitMQ · Micrometer/Prometheus · Spock + Testcontainers.
- **Servicios separados por responsabilidad:** `*AddService` escribe, `*QueryService` lee, `*Factory` construye entidades.
- **Membresía:** los métodos que modifican recursos de un workspace llevan `@RequiresMembership`.
- **Base de datos:** el schema lo maneja Liquibase (`ddl-auto: none`), con migraciones en `src/main/resources/db/changelog/`.
- **Tareas programadas:** ingresos recurrentes, cuotas de crédito, servicios vencidos e insignias de presupuesto.

```
src/main/java/api/movements/
├── api/             # Controllers REST bajo /v1/*
├── application/     # Casos de uso, uno por dominio
├── domain/          # Entidades y puertos (repositorios)
├── dto/             # Records de entrada y salida
├── event/           # Eventos de dominio
├── infrastructure/  # JPA, clientes HTTP, RabbitMQ, WebSocket
└── shared/          # Config, seguridad, membresía, rate limit, datos demo
```

## Despliegue

La CI construye una imagen nativa **arm64** y la publica en Docker Hub como `mferrerovilas/movements`; sirve la API y el frontend en el mismo puerto. Primero tiene que estar api-identity desplegado y con el setup hecho: sin eso nadie puede iniciar sesión.

| Variable | Para qué |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL. |
| `RABBIT_URL`, `RABBIT_USERNAME`, `RABBIT_PASSWORD` | RabbitMQ. |
| `REDIS_URL` | Redis (opcionales: `REDIS_PORT`, `REDIS_PASSWORD`, `REDIS_DATABASE`). |
| `IDENTITY_API_URL` | api-identity: usuarios, workspaces y configuración de OIDC. |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos. |
| `KEEP_API_URL`, `KEEP_KEY_SECRET` | Opcionales, para la integración con Keep. Sin `KEEP_KEY_SECRET` queda deshabilitada. |
| `PORT` | Puerto HTTP (por defecto `8081`). |

En producción Swagger queda deshabilitado. `/actuator/health` y `/actuator/info` no piden login; el resto de `/actuator`, incluido `/actuator/prometheus`, requiere `ROLE_ADMIN`.

El archivo `/app/web/config.js` de la imagen se puede reemplazar; un bloque de autenticación ahí pisa en el navegador lo que dice api-identity. La API manda una CSP que permite hablar con el origen del issuer; si el navegador usa otra URL para el proveedor, ponela en `WEB_AUTH_ORIGIN`.

## Contribuir

- Todo cambio de código lleva su test (Spock, sin `@SpringBootTest`) y pasa `checkstyle`.
- Commits con [Conventional Commits](https://www.conventionalcommits.org/es/v1.0.0/) (`feat:`, `fix:`, `docs:`...).
- Cada cambio se anota en el [CHANGELOG](CHANGELOG.md).
- Más detalle de convenciones en [CLAUDE.md](CLAUDE.md).

## Licencia

MIT — ver [LICENSE](LICENSE).
