# api-movements

Backend de gestión de finanzas personales. Permite registrar movimientos, suscripciones, ingresos, presupuestos, metas y cuentas compartidas con actualizaciones en tiempo real vía WebSocket.

> **Producción:** `https://movement.eva-core.com`

---

## Tech Stack

| Área | Tecnología |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.2.0 / Gradle 9 |
| Database | MySQL 8 + Liquibase (`ddl-auto: none`) |
| ORM | Spring Data JPA / Hibernate |
| Auth | Keycloak — OAuth2 Resource Server, JWT RS256 |
| Messaging | WebSocket STOMP/SockJS + RabbitMQ/AMQP (`RabbitConfig`: consume eventos de `identity.topic` publicados por api-identity — invitación recibida/aceptada, miembro removido — y los reenvía por WebSocket; publica los cambios de movimientos en `movements.topic`) |
| Mapping | MapStruct 1.6.3 (`componentModel = "spring"`) |
| Boilerplate | Lombok (`@Data`, `@Builder`, `@RequiredArgsConstructor`) |
| Cache | Redis (`RedisCacheManager`): `currency` 5h, `identity` 5h, `workspace-role` 2m, `names` 10m. `EvictingCacheErrorHandler` descarta entradas ilegibles (p. ej. tras mover una clase de paquete) en vez de fallar |
| API docs | SpringDoc OpenAPI 3 (`/docs`) |
| Testing | Spock 2.4 + Testcontainers (MySQL) + Mockito |
| CI/CD | GitHub Actions → Docker Hub `mferrerovilas/api-movements` (ARM64) |

---

## Regla de Oro: Tests y Checkstyle Obligatorios

> **Todo cambio en el código de producción debe ir acompañado de la ejecución de tests y checkstyle antes de considerarse completo.**

```bash
# Ejecutar tests
./gradlew test

# Ejecutar checkstyle
./gradlew checkstyleMain checkstyleTest

# O ambos juntos
./gradlew test checkstyleMain checkstyleTest
```

- **No se acepta código nuevo sin cobertura** de los casos principales.
- **No se acepta código que rompa tests existentes** sin justificación explícita.
- **No se acepta código que viole el checkstyle.** Si la regla es incorrecta, se discute antes de saltearla.

---

## Package Structure

Raíz `api.movements`. **Layer-first**: la capa es la raíz y adentro van las features (`balance`, `banks`, `budgets`, `category`, `currencies`, `gamification`, `goals`, `identity`, `income`, `insights`, `movements`, `notifications`, `settings`, `subscriptions`).

```
api.movements
├── api/<feature>/             Controllers REST (sin lógica) — /v1/*
├── application/<feature>/     Services, mappers MapStruct, jobs, listeners
├── domain/<feature>/          Entidades JPA, enums, value objects y PUERTOS (interfaces XRepository)
├── dto/<feature>/             Records de entrada/salida (@Builder)
├── event/<feature>/           Eventos de aplicación (ApplicationEvent)
├── infrastructure/<feature>/  Adaptadores (JpaXRepository), publishers WebSocket, clientes HTTP
│   └── datasource/jpa/        Interfaces Spring Data (XJpaRepository)
└── shared/                    config, exception, membership (@RequiresMembership), ratelimit,
                               security, websocket, util, demo
```

Subpaquetes de feature se conservan: `application/category/rules`.

### Reglas de dependencia

Verificadas por `unit/architecture/PackageDependencyRulesTest`:

| Capa | No puede importar |
|---|---|
| `domain` | `dto`, `api`, `application`, `infrastructure` |
| `dto` | `api`, `application`, `infrastructure` |
| `application` | `api` |
| `infrastructure` | `api` |

Las entidades JPA son el dominio (no hay modelo paralelo). Los DTOs se arman dentro de la transacción en los query services.

### Persistencia: puerto + adaptador

```
domain/movements/MovementRepository                      ← puerto (interfaz, solo los métodos que usa main)
infrastructure/movements/JpaMovementRepository           ← adaptador @Repository, delega en el Spring Data
infrastructure/movements/datasource/jpa/MovementJpaRepository  ← Spring Data (@Query, derived queries)
```

- Los services inyectan **siempre el puerto** (`MovementRepository`), nunca `XJpaRepository`.
- El puerto expone únicamente los métodos que `main` usa; para agregar uno, se declara en el puerto, en el adaptador y (si es nuevo) en `XJpaRepository`.
- El puerto no puede devolver ni recibir tipos de `dto` o `infrastructure`: los criterios de búsqueda son objetos de dominio (`MovementSearchCriteria`, mapeado desde el DTO con `MovementSearchMapper`) y las proyecciones de lectura usadas por un puerto viven en `domain` (`ItemPriceRowProjection`).
- Tests unitarios: `Mock(XRepository)` sobre el puerto. Tests de integración que necesiten `saveAndFlush`, `findAll`, etc. inyectan `XJpaRepository`.
- Cuidado en Groovy: llamar a un método que no está en el puerto no falla al compilar (se resuelve dinámicamente); ante la duda usar `XJpaRepository` en el test.
- `MovementReportRepository` (balance, proyecciones/consultas nativas de reportes) todavía no tiene puerto; vive en `infrastructure/balance/datasource/jpa/`.

## Entidades y Relaciones Clave

`User` y `Workspace` ya **no** son entidades de este servicio: viven en `api-identity` y se acceden por `IdentityClient` (`infrastructure/identity`). Acá se guardan solo sus ids (`ownerId`, `userId`, `workspaceId`: `Long`).

| Entity | Campos relevantes | Relaciones / notas |
|---|---|---|
| `Movement` | `amount`, `date`, `type`, `description`, `cuotaActual/Total`, `creditCycle`, `cashDate` (columna generada) | `ownerId`, `workspaceId`, `categories` (`WorkspaceCategory`), `currency`, `bank` |
| `MovementItem` | desglose de un movimiento (descripción, cantidad, unidad, precio por línea) | `movementId` |
| `Income` | `amount` (ingreso recurrente fijo) | `userId`, `workspaceId`, `bank`, `currency` |
| `Subscription` | `description`, `amount`, `lastPayment`, `@Transient isPaid()` | `ownerId`, `workspaceId`, `currency` |
| `Budget` | `amount`, `month`, `year` (nulos = recurrente / anual) | `workspaceId`, `category`, `currency` |
| `Goal` | meta de ahorro con aportes | `workspaceId` |
| `Badge`, `UserStreak` | gamificación | `userId`, `workspaceId` |
| `Category`, `WorkspaceCategory` | catálogo global de nombres (inmutables) + categoría por workspace (activa, ícono, color) | `Movement`, `Budget` y `Badge` referencian `WorkspaceCategory`. Renombrar repunta `WorkspaceCategory.category`; borrar desactiva |
| `Currency`, `WorkspaceCurrency` | catálogo global + monedas habilitadas por workspace | |
| `Bank`, `UserBank` | catálogo + bancos del usuario | |
| `UserSetting` | `settingKey: UserSettingKey`, `settingValue: Long` | `userId` |
| `MonthlySummarySeen` | resumen mensual ya visto por el usuario | `userId`, `workspaceId` |

> **IMPORTANTE:** el `id` de usuario es un `Long` auto-incremental de `api-identity`. El Keycloak subject (`sub` del JWT) es un UUID `String` separado. **No son intercambiables.**

---

## Jerarquía de Excepciones

```
DomainException (sealed)
├── BusinessException       → HTTP 400 — Violación de regla de negocio o input inválido del usuario
├── EntityNotFoundException → HTTP 404 — Entidad no encontrada
├── PermissionDeniedException → HTTP 403 — Sin permisos o no autenticado
├── ExchangeRateNotFoundException → HTTP 503 — Tipo de cambio no disponible
└── ServiceException        → HTTP 500 — Error interno: misconfiguration o dependencia no registrada
```

**Regla:** Nunca lanzar `IllegalArgumentException`, `IllegalStateException` ni `RuntimeException` directamente desde código de negocio. Usar siempre una subclase de `DomainException`.

- `ServiceException` se usa para errores de programación (parser duplicado en startup, resolver no registrado).
- El handler de `IllegalArgumentException` en `ErrorHandler` se mantiene como red de seguridad para excepciones del framework.

---

## API Endpoints

### Usuarios y Onboarding
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/users/me` | Retorna `UserMeRecord`. Si es nuevo: `{ id: null, isFirstLogin: true }` |
| `POST` | `/v1/onboarding` | Crea usuario, cuentas e ingreso inicial |

### Movimientos
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/movement` | Movimientos paginados con filtros (`type`, `bank`, `categories`, `currency`, `description`, `dateFrom`/`dateTo`, `isLive`) |
| `POST` | `/v1/movement` | Crear movimiento |
| `POST` | `/v1/movement/batch` | Crear hasta 100 movimientos en una sola transacción (todo o nada, respeta `clientId`) |
| `PATCH` | `/v1/movement/{id}` | Actualización parcial (MapStruct `IGNORE` null) |
| `DELETE` | `/v1/movement/{id}` | Eliminar movimiento |
| `DELETE` | `/v1/movement/all` | Eliminar todos los movimientos del usuario que llama (no toca los de otros miembros) |
| `POST` | `/v1/movement/migrate-exchange-rate` | Solo `ADMIN` — recalcula `exchange_rate` en movimientos que lo tienen `null` |

### Balance
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/balance` | Balance total (INGRESO/GASTO) |
| `GET` | `/v1/balance/category` | Balance por categoría |
| `GET` | `/v1/balance/monthly-evolution` | Evolución mensual por moneda |
| `GET` | `/v1/balance/recovery-time` | Meses estimados para recuperar un gasto según el ahorro promedio |

### Workspaces
| Método | Endpoint | Descripción |
|---|---|---|
| `POST` | `/v1/workspace` | Crear workspace |
| `GET` | `/v1/workspace` | Workspaces del usuario autenticado |
| `DELETE` | `/v1/workspace/{workspaceId}` | Salir de un workspace |
| `POST` | `/v1/workspace/{id}/invitations` | Invitar usuarios por email |
| `GET` | `/v1/workspace/invitations` | Invitaciones pendientes del usuario |
| `PATCH` | `/v1/workspace/invitations/{invitationId}` | Aceptar/rechazar invitación |
| `GET` | `/v1/workspaces/{id}/summary/monthly?year=&month=` | Resumen mensual: total ingresado/gastado, diferencia, categoría de mayor gasto, comparación vs. mes anterior |

### Categorías
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/workspace/categories` | Categorías activas del workspace |
| `POST` | `/v1/workspace/categories` | Crear categoría (idempotente por nombre) |
| `PATCH` | `/v1/workspace/categories/{categoryId}` | Actualizar descripción/ícono/color |
| `DELETE` | `/v1/workspace/categories/{categoryId}` | Eliminar categoría |
| `PATCH` | `/v1/workspace/categories/migrate` | Solo `ADMIN` — reasigna movimientos de una categoría a otra |

### Monedas del workspace
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/workspace/currencies` | Monedas habilitadas en el workspace |
| `POST` | `/v1/workspace/currencies` | Habilitar una moneda |
| `DELETE` | `/v1/workspace/currencies/{currencyId}` | Deshabilitar una moneda |

### Cotizaciones
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/rates?base=&quotes=` | Proxy de tipo de cambio (Frankfurter) |

### Presupuestos
| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/v1/budgets?currency=&year=&month=` | Presupuestos con `spent`/`percentage` calculados |
| `POST` | `/v1/budgets` | Crear presupuesto (único, anual o recurrente según `year`/`month`) |
| `PATCH` | `/v1/budgets/{id}` | Actualizar solo el monto |
| `DELETE` | `/v1/budgets/{id}` | Eliminar presupuesto |

### Ingresos, Suscripciones, Settings y Bancos
| Método | Endpoint | Descripción |
|---|---|---|
| `GET/POST` | `/v1/income` | Listar / crear ingreso |
| `DELETE` | `/v1/income/{id}` | Eliminar ingreso |
| `POST` | `/v1/income/{id}/reload` | Recargar ingreso |
| `GET/POST` | `/v1/subscriptions` | Listar / crear suscripción |
| `PATCH` | `/v1/subscriptions/{id}/payment` | Registrar pago |
| `PATCH/DELETE` | `/v1/subscriptions/{id}` | Actualizar / eliminar suscripción |
| `GET` | `/v1/settings/defaults` | Configuración por defecto del usuario |
| `GET/PUT` | `/v1/settings/{key}` | Leer / actualizar setting específico |
| `GET` | `/v1/banks` | Bancos asociados al usuario |
| `POST` | `/v1/banks` | Agregar banco al usuario (idempotente) |
| `DELETE` | `/v1/banks/{id}` | Quitar banco de la lista del usuario |

### Metas, gamificación, insights y proyección
| Método | Endpoint | Descripción |
|---|---|---|
| `GET/POST` | `/v1/goals` | Listar / crear meta |
| `PATCH/DELETE` | `/v1/goals/{id}` | Actualizar / eliminar meta |
| `PATCH` | `/v1/goals/{id}/contribute` | Aportar a una meta |
| `GET` | `/v1/gamification/badges`, `/v1/gamification/streak` | Insignias y racha |
| `GET` | `/v1/insights` | Insights del workspace |
| `GET` | `/v1/projection` | Proyección de balance |
| `GET` | `/v1/movement/items/descriptions`, `/v1/movement/items/price-history` | Autocompletado (descripciones de movimientos e ítems) e historial de precios del desglose |
| `POST` | `/v1/admin/crons/{budget-badges,credit-installments,recurring-income,subscription-overdue}` | Solo `ADMIN` — dispara un job a mano |
| `POST` | `/v1/admin/movements/resync` | Solo `ADMIN` — publica todos los movimientos en `movements.topic` como `movement.updated` y devuelve la cantidad |

---

## WebSocket (STOMP)

**Endpoint SockJS:** `/ws`  
Todos los mensajes se envuelven en `EventWrapper<T> { eventType: EventType, message: T }`.

> **CRÍTICO — tipos de ID usados en los topics** (whitelist en `shared/websocket/WebSocketTopics`):
> - **Por workspace** (`movimientos`, `servicios`, `categories`, `notifications`, `workspace/.../members`): `workspaceId` (`Long`)
> - **Por email**: `invitations` y `membership` usan el **email** del usuario
> - **Default workspace:** usa el Keycloak `sub` UUID (`String`) — único caso que usa el subject

| Topic | EventType | Cuándo |
|---|---|---|
| `/topic/movimientos/{workspaceId}/new` | `MOVEMENT_ADDED` | Movimiento creado o importado |
| `/topic/movimientos/{workspaceId}/delete` | `MOVEMENT_DELETED` | Movimiento eliminado |
| `/topic/servicios/{workspaceId}/new` | `SERVICE_PAID` | Suscripción creada |
| `/topic/servicios/{workspaceId}/update` | `SERVICE_PAID` / `SERVICE_UPDATED` | Suscripción pagada o actualizada |
| `/topic/servicios/{workspaceId}/remove` | `SERVICE_DELETED` | Suscripción eliminada |
| `/topic/categories/{workspaceId}/update` | `CATEGORY_UPDATED` | Categoría modificada |
| `/topic/notifications/{workspaceId}/new` | `NOTIFICATION_NEW` | Notificación nueva |
| `/topic/invitations/{email}/new` | `INVITATION_ADDED` | Invitación recibida (vía RabbitMQ) |
| `/topic/membership/{email}/remove` | `WORKSPACE_LEFT` | Miembro removido (vía RabbitMQ) |
| `/topic/workspace/{workspaceId}/members/update` | `MEMBERSHIP_UPDATED` | Cambió la membresía |
| `/topic/workspace/default/{keycloakSubject}` | `MEMBERSHIP_UPDATED` | Workspace por defecto cambiado |

Todos los publishers de WS usan `@TransactionalEventListener(phase = AFTER_COMMIT)` — el push WS solo ocurre si el commit fue exitoso.

---

## Seguridad

- **Principal:** el claim `preferred_username` del JWT (email) se mapea a `Authentication.getName()`. El usuario se resuelve contra api-identity (`UserService.getMe()`, cacheado en Redis), no hay tabla de usuarios acá.
- **Keycloak subject:** disponible vía `userService.getCurrentKeycloakId()`. Se usa **solo** para el topic `/topic/workspace/default/{id}`.
- **Roles:** se leen de `realm_access.roles[]` del JWT. Requiere prefijo `ROLE_`.
- **CSRF:** deshabilitado — correcto para APIs stateless con JWT.

| Rutas | Acceso |
|---|---|
| `/swagger-ui/**`, `/v3/api-docs/**`, `/ws/**` | Públicas |
| `/actuator/health`, `/actuator/info` | Públicas |
| `/v1/onboarding/**` | Requiere rol `ADMIN`, `FAMILY` o `GUEST` |
| Resto | Cualquier JWT válido |

**CORS permitido:** `https://movement.eva-core.com`, `http://localhost:5173`, `http://localhost:8081`

> **Nota:** Los origins de CORS y WebSocket están hardcodeados en `SecurityConfiguration.java` y `WebSocketConfig.java`. Pendiente externalizarlos a `application.yaml`.

---

## Patrones de Diseño

### Service Splitting
Cada dominio tiene servicios separados por responsabilidad:
- `*AddService` — escritura / mutaciones
- `*GetService` / `*QueryService` — lectura
- `*Factory` — construcción de entidades complejas

No existe ningún servicio monolítico tipo `MovementService`.

### Guardar movimientos (`MovementAddService`)
Un único servicio y un único camino interno (`persist`: guardar → reemplazar ítems → armar el record → publicar el evento). Lo único que cambia entre variantes es el contexto con que se arma el `MovementRecord`:

| Método | Quién lo usa | Contexto |
|---|---|---|
| `saveMovement(dto)` | controller (`POST /v1/movement`), ingresos manuales | workspace activo + identity; idempotente por `clientId` |
| `saveMovements(list)` | `POST /v1/movement/batch` | igual que el anterior, una sola transacción |
| `saveMovement(dto, workspaceId, ownerId)` | listeners dentro de un request (suscripciones) | identity (nombres de owner y workspace) |
| `saveSystemMovement(dto, workspaceId, ownerId)` | jobs sin usuario logueado | **sin** llamadas a identity (`contextWithoutIdentity`) |

Las cuotas de crédito del job viven aparte, en `CreditInstallmentService`, y guardan con `saveSystemMovement`.

### Factory vs Assembler (movimientos)
`MovementFactory` va **DTO de entrada → entidad** (resuelve categorías, moneda, banco, tipo de cambio, ciclo de crédito). `MovementRecordAssembler` va **entidad → `MovementRecord` de respuesta** (agrega nombres de owner/workspace, íconos por workspace, ítems y cierre del resumen); su `Context` se arma una vez por página para no repetir consultas a identity.

### Factory + Resolver
`MovementFactory` construye la entidad `Movement` resolviendo todas las FKs (category, currency, bank, user, workspace) a través de `CategoryResolver` y `CurrencyAddService.findBySymbol` (cacheado en Redis, 5h TTL). La resolución de moneda es un único camino compartido — `CurrencyAddService.findBySymbol` normaliza el símbolo (trim + uppercase) y cachea — usado también por Income y Subscription.

### Event-Driven (ApplicationEvents)
Los servicios de escritura publican Spring `ApplicationEvent`s para coordinar efectos secundarios dentro de la misma transacción. Los listeners usan `@EventListener` + `@Transactional`.

Los publishers de WebSocket usan `@TransactionalEventListener(phase = AFTER_COMMIT)` — el push WS solo ocurre si el commit fue exitoso.

**Eventos de dominio existentes:**
| Evento | Publicado por | Escuchado por |
|---|---|---|
| `MovementRecord` | `MovementAddService` | `MovementPublishServiceWebSocket` (WS, AFTER_COMMIT), `BudgetThresholdEventHandler`, `InsightThresholdEventHandler`, `StreakEventHandler` |
| `MovementDeletedEvent` | `MovementDeleteService` | `MovementPublishServiceWebSocket` |
| `MovementChangedEvent` (`CREATED`/`UPDATED`/`DELETED` + `MovementRecord` completo) | `MovementAddService`, `MovementChangePublisher` (desde `MovementUpdateService` y `MovementDeleteService`) | `MovementAmqpPublisher` (AFTER_COMMIT → exchange `movements.topic`, routing key `movement.created/updated/deleted`; cada consumidor declara su propia cola) |
| `CategoryUpdatedEvent` | `WorkspaceCategoryService` | `CategoryPublishServiceWebSocket` |
| `ServiceAddedEvent` / `ServicePaidEvent` / `ServiceUpdatedEvent` / `ServiceDeletedEvent` | `SubscriptionAddService` | `ServicePublishServiceWebSocket` |
| `SubscriptionPaidEvent` | `SubscriptionAddService` | `SubscriptionMovementHandler` → crea movimiento DEBITO |
| `SubscriptionMovementSyncEvent` | `SubscriptionAddService` | `SubscriptionMovementHandler` → delega a `SyncMovementsService` |
| `NotificationEvent` | `NotificationService` | `NotificationPublishServiceWebSocket` |

### AOP — Membership Guard (`@RequiresMembership`)
Todo método de mutación sobre un recurso de workspace compartido **debe** anotarse con `@RequiresMembership`. El aspecto `MembershipCheckAspect` verifica membresía antes de ejecutar.

```java
// El id está en el índice 0 por defecto
@RequiresMembership(domain = MembershipDomain.INCOME)
public void deleteIncome(Long id) { ... }

// Cuando el id NO está en el primer parámetro, indicar el índice
@RequiresMembership(domain = MembershipDomain.MOVEMENT, idParamIndex = 1)
public void updateMovement(@Valid ExpenseToUpdate dto, Long id) { ... }
```

**Dominios disponibles:** `MOVEMENT`, `INCOME`, `SUBSCRIPTION`, `BUDGET`.  
Para agregar un nuevo dominio: extender `MembershipDomain` y crear un bean que implemente `WorkspaceIdResolver`.

---

## Jobs Programados (Cron)

| Job | Cron | Descripción |
|-----|------|-------------|
| `SubscriptionOverdueJob` | `0 0 9 * * *` (todos los días, 09:00) | Notifica suscripciones vencidas y no pagadas |
| `RecurringIncomeJob` | `0 0 6 1 * *` (día 1, 06:00) | Genera movimientos de ingreso para usuarios con `AUTO_INCOME_ENABLED` |
| `CreditInstallmentJob` | `0 30 6 1 * *` (día 1, 06:30) | Genera las cuotas pendientes de movimientos de crédito |
| `BudgetBadgeJob` | `0 0 23 L * *` (último día del mes, 23:00) | Otorga insignias según el cumplimiento de presupuestos |

Todos se pueden disparar a mano (rol `ADMIN`) con `POST /v1/admin/crons/...`.

### UserSettingKey para Jobs

| Setting | Valor | Efecto |
|---------|-------|--------|
| `AUTO_INCOME_ENABLED` | `1` | Los `Income` del usuario generan movimientos automáticamente el día 1 |

### Flujo de RecurringIncomeJob

1. Obtiene usuarios con `AUTO_INCOME_ENABLED = 1`
2. Para cada usuario, obtiene todos sus `Income` configurados
3. Por cada `Income`, genera un `Movement` de tipo `INGRESO` con:
   - Monto del `Income`
   - Fecha actual (UTC)
   - Descripción: "Ingreso recurrente"
   - Categoría: HOGAR
   - Workspace del `Income`

> **IMPORTANTE:** `Income` representa ingresos **recurrentes fijos** (salario, pensión). Los ingresos variables/puntuales deben cargarse directamente como `Movement` de tipo `INGRESO`.

---

## Convenciones del Proyecto

| Convención | Detalle |
|---|---|
| **DTOs como Java records** | Nunca clases para request/response. Viven en `dto/<feature>/`. |
| **Dominio en español** | Enums, campos y comentarios en español: `INGRESO`, `GASTO`, `HOGAR`, etc. |
| **Liquibase es dueño del schema** | `ddl-auto: none`. Nunca modificar el schema sin un changeset nuevo. |
| **Sin prefix global en controllers** | Cada controller declara su propio `/v1/*` en `@RequestMapping`. |
| **Audit fields vía Hibernate** | `@CreationTimestamp` / `@UpdateTimestamp`, no Spring Data `@CreatedDate`. |
| **Métodos privados con `this.`** | Distingue llamadas propias de llamadas a dependencias inyectadas. |
| **`@EqualsAndHashCode` + `@ToString`** | Obligatorio en entidades bidireccionales para evitar recursión infinita. |
| **Sin `IllegalArgumentException` ni `IllegalStateException`** | Usar siempre subclases de `DomainException`. Ver sección de Excepciones. |
| **Event listeners con `@Transactional`** | Los `@EventListener` sincrónicos deben anotarse con `@Transactional` para garantizar propagación. |

---

## MapStruct

- Todos los mappers usan `componentModel = "spring"`.
- Se componen entre sí (ej: `MovementMapper` usa `CategoryMapper`, `CurrencyMapper`, `UserMapper`).
- Actualizaciones parciales: `@BeanMapping(nullValuePropertyMappingStrategy = IGNORE)` en métodos `update*()`.

### Mappers en tests — nunca mockear

```groovy
// Mapper sin dependencias
BankMapper bankMapper = Mappers.getMapper(BankMapper)

// Mapper con dependencias (MapStruct genera field injection, no constructor)
MovementMapper movementMapper

def setup() {
    movementMapper = new MovementMapperImpl()
    ReflectionTestUtils.setField(movementMapper, "categoryMapper", Mappers.getMapper(CategoryMapper))
    ReflectionTestUtils.setField(movementMapper, "currencyMapper", Mappers.getMapper(CurrencyMapper))
    ReflectionTestUtils.setField(movementMapper, "userMapper", Mappers.getMapper(UserMapper))
}
```

---

## Testing

### Reglas generales

- **TDD obligatorio** — todo componente nuevo (service, resolver, factory, helper) debe tener su test escrito junto con el código.
- **Sin `@SpringBootTest`** — tests unitarios puramente en memoria, sin contexto Spring.
- **Instanciación manual** — el servicio bajo test se crea vía constructor en `setup()`.
- **Estructura `given/when/then`** — obligatoria en todos los tests.
- **Nombres en inglés** — formato: `"metodo - should comportamiento"`.

### `Mock()` vs `Stub()`

| | `Mock()` | `Stub()` |
|---|---|---|
| Cuándo usar | Verificar que una interacción ocurrió (`1 * service.method(...)`) | Solo se necesita un valor de retorno |

### Wildcards tipados

Al usar `_` como matcher, siempre especificar el tipo. Nunca dejar `_` sin tipo cuando este es conocido.

```groovy
// ❌ MAL
1 * service.save(_)

// ✅ BIEN
1 * service.save(_ as MovementToAdd)
```

### Testing de ApplicationEventPublisher

Cuando el servicio bajo test publica eventos con `ApplicationEventPublisher`, mockear el publisher y verificar el evento:

```groovy
ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)

// En then:
1 * eventPublisher.publishEvent(_ as SubscriptionPaidEvent) >> { List args ->
    def event = args[0] as SubscriptionPaidEvent
    assert event.amount() == new BigDecimal("10.00")
}
```

### Ubicación y naming

| Tipo | Ubicación |
|---|---|
| Servicios | `src/test/groovy/api/movements/unit/services/` |
| Resolvers / Handlers / utilitarios | `src/test/groovy/api/movements/unit/` (subcarpeta apropiada) |
| Nombre | `{NombreClase}Test.groovy` |

### Ejemplo canónico

```groovy
class EvictingCacheErrorHandlerTest extends Specification {

    EvictingCacheErrorHandler handler = new EvictingCacheErrorHandler()
    Cache cache = Mock(Cache)

    def "handleCacheGetError - should evict the unreadable entry instead of failing"() {
        given:
        cache.getName() >> "identity"

        when:
        handler.handleCacheGetError(new RuntimeException("Cannot locate class"), cache, "user@mail.com")

        then:
        1 * cache.evict("user@mail.com")
        noExceptionThrown()
    }
}
```

---

## Entorno de Desarrollo

- **IDE:** IntelliJ IDEA con Gradle como build tool.
- **MapStruct + Lombok:** el procesamiento de anotaciones lo maneja Gradle. No hace falta crear ni configurar `.factorypath` manualmente — IntelliJ lo resuelve al sincronizar con Gradle.
- **Archivos de IDE:** nunca crear ni modificar `.project`, `.classpath`, `.settings/`, `.idea/`, `*.iml`, etc. Son gestionados por el IDE.
