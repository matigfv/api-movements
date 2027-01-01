# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Cada alta, edición y borrado de un movimiento se publica en el exchange `movements.topic` de RabbitMQ
  (routing keys `movement.created`, `movement.updated`, `movement.deleted`) con el movimiento completo
  (`MovementRecord`) y `updatedAt`, después del commit. Si el broker no responde, se registra un aviso y la
  operación no falla.
- `POST /v1/admin/movements/resync` (ROLE_ADMIN) reenvía todos los movimientos existentes como
  `movement.updated`, para que los consumidores reconstruyan su copia. Devuelve la cantidad reenviada.

### Removed
- Motor de autocategorización por comercio (`CategoryRuleService`, `MerchantKeyNormalizer`, `CategoryMatcher`,
  `CategoryRuleLearningHandler` y `CategoryCorrectedEvent`): ninguna consulta lo usaba y aprendía solo al editar.
  La migración 069 elimina la tabla `category_rule`.

### Added
- `GET /v1/movement?currentStatement=true` devuelve solo los movimientos de crédito del resumen todavía
  abierto (según el ciclo de cada movimiento). Versión 2.18.0.

### Fixed
- Renombrar una categoría ya no la cambia para otros workspaces. Movimientos, presupuestos, reglas e
  insignias referencian la categoría del workspace (`workspace_categories`); la migración 067 reasigna
  los datos existentes y crea como inactivas las filas que falten.
- Migrar categorías (`PATCH /v1/workspace/categories/migrate`) interpreta los ids como categorías del
  workspace, que es lo que envía la web, y rechaza las de otro workspace.

### Changed
- Borrar una categoría la desactiva; los movimientos la conservan con su nombre, ícono y color.
- Renombrar a un nombre activo en el workspace devuelve 400; a uno borrado, fusiona su historial (si hay
  presupuesto en la misma moneda en ambas, queda el de la categoría renombrada).
- `SIN CATEGORIA`, `SERVICIOS` y `HOGAR` no se pueden renombrar.
- El `id` de las categorías dentro de movimientos y presupuestos es ahora el de la categoría del workspace.

### Added
- `GET /v1/movement/items/descriptions` devuelve, además de los ítems de desglose, las descripciones
  de los movimientos del workspace (sin repetidos, la más reciente primero).
- `POST /v1/movement/batch`: crea hasta 100 movimientos en una sola transacción (si uno falla no se
  guarda ninguno). Respeta `clientId` e ítems, y devuelve un registro por cada movimiento, en orden.

### Removed
- **Breaking:** se elimina la importación de extractos PDF (`POST /v1/movement/import-file`) con todo lo que
  existía solo para ella: parsers de Santander, `ParserRegistry`, la dependencia PDFBox, el filtro de
  duplicados por contenido y el guardado masivo `saveExpenseAll`. Para cargar varios movimientos usar
  `POST /v1/movement/batch`.

### Changed
- **Breaking:** la API de movimientos pasa de `/v1/expenses` a `/v1/movement` (incluye
  `/all`, `/migrate-exchange-rate` y `/items/*`). No hay alias del path viejo: backend y clientes
  (fe-movements, movements-mobile, mcp-eva) tienen que desplegarse juntos.

## [2.17.0] - 2026-11-29

### Changed
- El workspace por defecto (`DEFAULT_WORKSPACE`) pasa a ser propiedad de api-identity (por usuario y
  app que llama). `WorkspaceContextService.getActiveWorkspaceId()` (el único punto de entrada de los
  ~26 call sites) y `GET /v1/users/me` lo leen de `UserMe.metadata.defaultWorkspaceId` del `me`
  cacheado; `GET /v1/settings/defaults/DEFAULT_WORKSPACE` hace lo mismo.
- `PUT /v1/settings/defaults/DEFAULT_WORKSPACE` llama primero a `PUT /v1/workspaces/default` de
  identity (que valida la membresía: si lo rechaza, el error se propaga y no se guarda nada local) y
  después desaloja el `me:` cacheado, para que el nuevo default no quede viejo hasta 5hs. La fila
  local de `user_settings` se sigue actualizando (se elimina en una fase posterior, cuando los
  frontends ya no dependan de ella).
- `leaveWorkspace` / `removeMember` ya invalidaban `IDENTITY_CACHE` completo, así que el default
  que identity limpia al salir o sacar a un miembro no queda viejo.

### Added
- Migración lazy: si identity no tiene default pero existe una fila local en `user_settings`, la
  primera lectura la envía a identity (best-effort: si el PUT falla se loguea y se devuelve igual el
  valor local, sin romper el request; se reintenta en la próxima lectura). El onboarding también
  envía el default que crea.
- `IdentityGateway.setDefaultWorkspace`, `SetDefaultWorkspaceRequest` (registrado con
  `@RegisterReflectionForBinding` para el native image), `UserMe.Metadata.defaultWorkspaceId` y
  `UserService.evictMe()`.

## [2.15.0] - 2026-11-01

### Changed
- El gasto con tarjeta (`CREDITO`) cuenta en el mes en que se **paga** el resumen (el mes siguiente a
  su fecha), no en el de la compra. Nueva columna generada `movements.cash_date` (changeset 065,
  indexada con `workspace_id`): `date + 1 mes` para `CREDITO`, `date` para el resto. Pasan a
  agruparse por `cash_date` el resumen mensual (totales por moneda y en USD, comparación con el mes
  anterior, desglose y top por categoría, "Por usuario"), el balance por rango y por categoría y
  año, la evolución mensual (ahora query nativa) y las proyecciones. Los presupuestos **no**
  cambian: siguen por fecha de compra, porque topean el gasto al comprar.
- Proyecciones: el balance actual solo suma lo que ya salió de la cuenta (`cash_date <= hoy`), así
  que el crédito todavía no pagado no se descuenta hasta su mes de pago. Coincide con el promedio
  mensual, que ya iba por fecha de pago.

## [2.14.1] - 2026-10-16

### Fixed
- Alta de movimientos idempotente: `POST /v1/expenses` acepta un `clientId` opcional (UUID generado
  por el cliente, changeset 064, único por workspace). Si llega repetido devuelve el movimiento ya
  creado sin publicar evento ni guardar otro. Evita los duplicados cuando la app móvil reenvía su
  cola offline después de que la respuesta original se perdió por un timeout.

## [2.14.0] - 2026-10-11

### Added
- Import de extractos de **Santander España** (EUR) vía `POST /v1/expenses/import-file` con
  `bank=SANTANDER`. `SantanderPdfExtractorHelper` detecta el documento por el encabezado: el export
  "Últimos movimientos de cuenta" (importe negativo → DEBITO, positivo → INGRESO) y el extracto de
  la tarjeta "CREDITO SANTANDER" (solo sección B; importe negativo → REINTEGRO). Las cuotas de
  compras fraccionadas entran como CREDITO sin cuotaActual/cuotasTotales para que
  `CreditInstallmentJob` no genere la siguiente cuota que el próximo extracto ya trae.
- Banco `SANTANDER` (changeset 062), distinto de `SANTANDER RIO`.

- El import de PDF no duplica movimientos: antes de guardar saltea los que ya existen en el
  workspace con la misma fecha, importe, tipo, banco y moneda (sin mirar la descripción, así
  cuenta también los editados o cargados a mano). `POST /v1/expenses/import-file` ahora devuelve
  `{ imported, duplicated }`.

- Categorías que aprenden: al cambiar la categoría de un movimiento se guarda una regla
  "comercio → categoría" por workspace (tabla `category_rule`, changeset 063) y los demás
  movimientos de ese comercio que seguían en "Sin categoría" se recategorizan. El import de PDF usa
  esas reglas antes del default fijo. La primera vez que se importa en un workspace sin reglas, se
  arman desde los movimientos que ya tienen categoría. `MerchantKeyNormalizer` reduce la
  descripción a una clave estable (ej. "Mercadona Valencia 1234" → `MERCADONA VALENCIA`).

- Timeouts explícitos en los clientes HTTP hacia api-identity (`identity.connect-timeout` 2 s,
  `identity.read-timeout` 5 s) y hacia Frankfurter (`frankfurter.connect-timeout` 3 s,
  `frankfurter.read-timeout` 10 s). Antes un servicio colgado dejaba el request esperando
  indefinidamente. El cliente usa HTTP/1.1 (`HttpTimeouts`).
- Cache `names` (10 min) para los nombres de workspace y de usuario que vienen de api-identity.
  `WorkspaceQueryService.findWorkspaceNameById` y `UserService.getUserNamesByIds` son best-effort:
  si api-identity no responde devuelven `null`/vacío con un warning en vez de hacer fallar (y
  revertir) la operación que los pidió. La autorización (`getMe`, membresía y rol) sigue siendo
  estricta.
- `WorkspaceContextService.getActiveWritableWorkspaceId()`: workspace activo validando rol de
  escritura. Reemplaza el par `getActiveWorkspaceId()` + `verifyCanWrite()` repetido en 9 lugares.
- El log de "Conexión WebSocket rechazada: token inválido" ahora incluye el motivo (token vencido,
  firma, issuer).

### Fixed
- El import de PDF recorta la descripción a 60 caracteres (largo de `movements.description`):
  conceptos largos de transferencias o recibos hacían fallar todo el import con "Data too long".
- El movimiento recién creado llegaba por WebSocket con las categorías sin `iconName`/`iconColor`
  (el icono recién aparecía al refrescar). Ahora el evento se arma con los iconos del workspace.
- `RecurringIncomeJob` y `CreditInstallmentJob` duplicaban movimientos si se ejecutaban dos veces
  (por ejemplo desde `/v1/admin/crons/*`). Ahora descuentan lo ya generado en el período
  (`GeneratedLedger`, contando ocurrencias para no perder ingresos o compras idénticas) y
  `SingleExecution` evita dos corridas simultáneas. Devuelven cuántos generaron de verdad.
- Si api-identity fallaba al resolver nombres de workspace o de usuario, se revertía el alta del
  movimiento aunque esos datos solo sirvan para mostrar.
- Un usuario expulsado de un workspace (o que lo dejaba) seguía pasando por la membership
  cacheada hasta 5 horas: no había ninguna invalidación de cache. Ahora `IdentityCacheInvalidator`
  vacía las cachés de autorización al expulsar o dejar un workspace desde `WorkspaceAddService` y al
  recibir el evento `member-removed` de api-identity (remociones hechas directo ahí). El rol en el
  workspace pasa a su propia caché de 2 minutos (`workspace-role`), porque api-identity no publica
  evento al cambiar un rol o transferir el ownership.
- El cache de Redis podía no ver un valor recién guardado: en Spring Data Redis 4.x el `put` es
  asíncrono por defecto con Lettuce, así que una lectura inmediata repetía la consulta a
  api-identity (y hacía intermitente `IdentityCacheIntegrationTest`). Ahora usa `immediateWrites()`.

### Removed
- Parsers e import de BBVA y Galicia (`BBVAPdfExtractorHelper`, `GaliciaPdfExtractorHelper`,
  `BBVACreditImportService`, `GaliciaCreditImportService`, `AmountInfo`): sus formatos de
  resumen ya no coincidían y no se usaban. `import-file` con esos bancos ahora responde
  "Invalid bank method".
- Código sin uso: bean `PasswordEncoder` (BCrypt), dependencia `commons-text`, `CurrencyEnum`,
  `WorkspaceContextService.getActiveWorkspace()` y los restos de Yahoo Finance
  (`YAHOO_PRICE_CACHE`, `yahoo-finance.base-url`) de la feature de inversiones ya eliminada.

### Changed
- `ParsedExpense` queda en `(date, reference, currency, amount, type)`: el parser resuelve el tipo
  por línea y el monto siempre es positivo. `ExpenseFileStrategy` ya no tiene
  `getBankMethod()`/`resolveAmount()` ni parsea cuotas.
- Alta de movimientos reorganizada detrás de `MovementSaver`: `MovementAddService` (request
  autenticado), `SystemMovementAddService` (jobs sin JWT; antes `saveSystemMovement`, y se lleva
  `generateNextCreditInstallments`), `MovementUpdateService` y `MovementDeleteService`. El flujo
  común vive en `MovementPersister` y el armado del record en `MovementRecordAssembler`, que
  resuelve workspace, owners e iconos una sola vez (lo usan también el listado y el import en lote).
- `IncomeAddService` se divide en `IncomeAddService` (plantilla de ingreso) e
  `IncomeMovementService` (movimientos generados a partir de ella); `WorkspaceCategoryService` en
  `WorkspaceCategoryService` y `WorkspaceCategoryAssociationService` (workspace dado por parámetro).
- `SubscriptionMapper.toRecord(...)` arma el `SubscriptionRecord` completo. `MovementType` expone
  `INGRESO_TYPES`/`GASTO_TYPES`/`REINTEGRO_TYPES` e `isMoneyIn()`, y `NetSavings` unifica el
  promedio mensual de ahorro de `calculateRecoveryTime` y `ProjectionService`.
- Native image: `@RegisterReflectionForBinding` en cada record + `@ReflectiveScan` reemplazan a
  `WebBindingRuntimeHints`; un record nuevo publicado por WebSocket/RabbitMQ ya no hay que
  registrarlo a mano.
- `Budget`, `Goal`, `WorkspaceCategory` y `WorkspaceCurrency` dejan de usar `@Data`: su
  `equals`/`hashCode`/`toString` incluían la relación `LAZY`, así que loguear una entidad podía
  disparar una consulta o un `LazyInitializationException`. Ahora igualan por `id` y excluyen la
  relación del `toString`, igual que `Movement` y `Category`.
- `ParsedExpense` lleva el símbolo de la moneda (`currencySymbol`) en vez de la entidad `Currency`, así
  que `SantanderPdfExtractorHelper` ya no depende de `CurrencyRepository` (la moneda la resuelve
  `MovementFactory`). `BankResolutionResult`, retorno interno de `BankAddService`, pasa de `records/banks`
  a `services/banks` (de paquete).
- Los eventos internos de Spring (`CategoryCorrectedEvent`, `CategoryUpdatedEvent`,
  `MovementDeletedEvent`, `NotificationEvent`, `Service{Added,Updated,Deleted,Paid}Event`,
  `SubscriptionMovementSyncEvent`, `SubscriptionPaidEvent`) se mueven de `records/` al paquete
  `events/`, donde ya vivían los eventos de RabbitMQ.

## [2.13.1] - 2026-09-17

### Fixed
- Editing a movement's **type** (e.g. INGRESO → DEBITO) via `PATCH /v1/movements/{id}` silently did
  nothing: `MovementToUpdate` had no `type` field, so Spring's default lenient Jackson config (extra
  request fields are dropped, not rejected) let the request "succeed" with a 204 while leaving the
  movement untouched. Added `type` to `MovementToUpdate`. `MovementMapper.updateMovement` now maps
  `type` directly (implicit String→Enum). Unlike the rest of the PATCH's fields, `cuotaActual`/
  `cuotasTotales` are always painted from the request as-is (null included) instead of being
  ignored when absent, since the frontend always submits the full form — so leaving CREDITO
  naturally sends them as null and clears them. `lastCreditPayment` isn't part of the DTO, so a
  small `@AfterMapping` hook clears it whenever the type changes away from CREDITO; it's left
  untouched otherwise (including when moving into CREDITO — the caller is expected to know it).

## [2.13.0] - 2026-09-15

### Added
- New movement type **`REINTEGRO`** (refund/cashback — money that comes back). Nets against
  **gasto**, not against ingreso: a $100 DEBITO expense with a $60 REINTEGRO in the same category
  and currency shows as $40 spent, not $100 spent + $60 separate income. `GASTO_TYPES` (the
  `[DEBITO, CREDITO]` constant) stays untouched everywhere — the netting is applied as a
  subtraction on top of it, not by adding REINTEGRO into the gasto type-list itself:
  - `CalculateBalanceService`/`ProjectionService`: gasto = `GASTO_TYPES` sum − `REINTEGRO` sum
    (computed in Java, two repo calls subtracted).
  - `MonthlySummaryService`: same, plus `totalSpentDebit`/`totalSpentCredit` stay as gross
    (pre-refund) figures — only `totalSpent`/`net` are netted.
  - Per-category and per-user breakdowns net REINTEGRO at the SQL level (`MovementRepository`:
    `getTopCategoryByMonth`, `getCategoryTotalsByMonth`, `getBalanceWithCategoryByYear`,
    `findMonthlyEvolution`, `getUserTotalsByMonth`; `BudgetRepository`:
    `sumSpentByCategoryAndPeriod`/`AndYear`) — `SUM(CASE WHEN type = 'REINTEGRO' THEN -amount
    ELSE amount END)`, so a reintegro only offsets spend in the same category/currency/period,
    not spend anywhere else.
  - `BudgetThresholdEventHandler`/`InsightThresholdEventHandler` still skip REINTEGRO movements
    entirely: a reintegro only ever *decreases* spend, so it can't trigger a new
    threshold-crossing notification, and their before/after math (`spentBefore = spentAfter -
    record.amount()`) would be wrong for a movement whose contribution to `spentAfter` was
    negative.

## [2.12.0] - 2026-09-10

### Added
- Backend para el "cierre de mes" que fe-movements muestra como una compuerta a pantalla completa
  la primera vez que abrís la app en un mes nuevo:
  - `GET /v1/users/me` ahora devuelve `metadata.pendingMonthlySummary` (`{year, month}` del mes
    recién cerrado que el usuario todavía no descartó en su workspace por defecto, o `null`). Se
    computa en cada request en `UserController` (no en `UserService.getMe`, que está cacheado 5hs)
    contra la nueva tabla `monthly_summary_seen` — sin un booleano que haya que resetear con un
    cron cada mes. Se omite si el workspace todavía no tiene ningún movimiento.
  - `POST /v1/workspaces/{id}/summary/monthly/{year}/{month}/seen` marca ese mes como visto para
    el usuario autenticado (idempotente); a partir de ahí `/me` deja de devolverlo.
  - `GET /v1/subscriptions/unpaid?year=&month=` lista los servicios del workspace activo que
    quedaron sin pagar en ese mes — el paso de conciliación los muestra antes de los números.
  - `GET /v1/workspaces/{id}/summary/monthly/by-user?year=&month=` — por cada miembro con al menos
    un movimiento ese mes: cuántos cargó y cuánto de gasto suman, por moneda. Los miembros sin
    movimientos no aparecen. Endpoint aparte de `/summary/monthly` para no meter la llamada a
    api-identity (resolución de nombres) en el camino de `getSummary`, que también usa
    `InsightService`.
- Nueva tabla `monthly_summary_seen` (`workspace_id`, `user_id`, `year`, `month`, único por los
  cuatro) + entidad, repositorio y `MonthCloseService`.

### Changed
- **`GET /v1/workspaces/{id}/summary/monthly`: campos del JSON renombrados a inglés** (contrato
  breaking) y sumado el desglose débito/crédito. `totalUnificadoUSD`→`totalUsd`,
  `porMoneda`→`perCurrency`, `totalIngresado`→`totalIncome`, `totalGastado`→`totalSpent`
  (+`totalSpentDebit`/`totalSpentCredit` nuevos, `totalSpent` = suma de los dos, +`movementCount`
  por moneda), `diferencia`→`net`, `categoriaConMayorGasto`→`topSpendingCategory`,
  `comparacionVsMesAnterior`→`vsPreviousMonth` (`previousMonthIncome`, `previousMonthSpent`,
  `spentDelta`, `incomeDelta`), `gastosPorCategoria`→`spendingByCategory`.

### Removed
- **Todo el subsistema de snapshot del resumen mensual.** `MonthlySummaryService.getSummary`
  ahora siempre calcula con SUM contra `movements` en el momento de la consulta — el snapshot
  quedaba desactualizado apenas se cargaba un movimiento después de generarlo, y el volumen es
  chico. Eliminados `MonthlySummaryJob`, `MonthlySummarySnapshotService`, la entidad
  `MonthlySummarySnapshot` + su repositorio, el endpoint `POST /v1/admin/crons/monthly-summary`,
  y la tabla `monthly_summary_snapshot` (changeset `060`, `DROP TABLE`).

## [2.11.0] - 2026-09-01

### Added
- New `AdminController` (`/v1/admin`) exposing one `POST` endpoint per scheduled job
  (`/crons/recurring-income`, `/crons/credit-installments`, `/crons/subscription-overdue`,
  `/crons/monthly-summary`, `/crons/budget-badges`) so an admin can trigger any cron manually
  instead of waiting for its schedule — calls the exact same `@Scheduled` entry-point method the
  cron itself invokes, no separate code path. Secured with `.requestMatchers("/v1/admin/**")
  .hasRole("ADMIN")` in `SecurityConfiguration`, same pattern already used for `/actuator/**`.

## [2.10.0] - 2026-09-01

### Added
- Credit-card installment purchases (`CREDITO`) now auto-generate their remaining cuotas month by
  month instead of only ever showing up as a gasto in the month they were charged. New
  `CreditInstallmentJob` (`@Scheduled`, same 1st-of-month pattern as `RecurringIncomeJob`) queries
  the previous month's `CREDITO` movements still short of `cuotasTotales` and clones each one with
  `cuotaActual + 1` and this month's date — no purchase-grouping id needed, since each row already
  carries its own state and the previous-month window is what makes the next cuota unambiguous.
  Reuses `MovementAddService.saveSystemMovement` (same internal path `IncomeAddService` already
  uses for recurring income), so the generated cuota gets the same enrichment/event-publishing/
  WebSocket push as a normal one.
- `Movement` gained `lastCreditPayment` — the date of a `CREDITO` purchase's final cuota, computed
  once (`date + (cuotasTotales - cuotaActual)` months) the first time a cuota of that purchase is
  entered, and copied verbatim (never recalculated) by `CreditInstallmentJob` on every subsequent
  cuota it generates — recalculating per-clone from that clone's own date would still land on the
  correct value in practice (the math is invariant month-to-month), but copying is more robust
  against a manually-edited date ever throwing it off. Backfilled for all pre-existing `CREDITO`
  rows in the same migration, using each row's own `cuotaActual` rather than assuming 1.

### Fixed
- `CalculateBalanceService.getBalance()` (the home page's ingreso/gasto cards) only counted
  `DEBITO` as gasto — `getMonthlyEvolution`, `calculateRecoveryTime`, the category breakdown, and
  `MonthlySummaryService` all already included `CREDITO`, so the same period showed a different
  total gasto depending on which screen you looked at. Now uses the same `GASTO_TYPES` as the rest
  of this class.

## [2.9.1] - 2026-09-01

### Fixed
- `UserService.getMe()`/`getMe(Long)`'s `@Cacheable` key used
  `T(org.springframework.security.core.context.SecurityContextHolder)...` — a SpEL type
  reference, resolved via `Class.forName` at runtime. This app runs as a GraalVM native image, and
  a type not explicitly registered in the native-image reflection config throws
  `SpelEvaluationException: EL1005E: Type cannot be found` when looked up this way — even one
  actively used elsewhere in the app (Spring Security's own filter chain, in this case), 500ing
  endpoints as unrelated as `GET /v1/banks`. Never reproduced under tests, which run on a normal
  JVM with no such closed-world reflection restriction. Replaced with a
  `@userService.getAuthenticatedEmail()` bean-reference expression, which resolves through the
  `BeanFactoryResolver` instead of `Class.forName` and needs no reflection registration at all.
- Same native-image reflection gap, different mechanism: several record/event types are only ever
  serialized via `SimpMessagingTemplate.convertAndSend(topic, Object)` (WebSocket) or deserialized
  via `@RabbitListener` — neither path is visible to Spring's AOT MVC-controller scanning, so
  `NotificationRecord`, `MemberRemovedReceivedEvent`, `InvitationReceivedEvent`,
  `InvitationAcceptedReceivedEvent` and `WorkspaceInvitationDTO` were never registered for
  reflection either — confirmed live: `NotificationRecord` threw
  `UnsupportedFeatureError: Record components not available` the first time a subscription
  payment triggered a notification push. Added to the existing `WebBindingRuntimeHints`
  registrar (already covered `MovementRecord`/`SubscriptionRecord`/etc. for exactly this reason;
  these five were the gap).

## [2.9.0] - 2026-08-31

### Added
- `sendInvitation` now requires a `role` (`COLLABORATOR`/`READ_ONLY`) alongside the email list —
  passed straight through to api-identity, which applies it to the membership when the invitee
  accepts. `WorkspaceInvitationDTO`/`WorkspaceSentInvitationDTO` (REST responses) and the
  WebSocket-pushed invitation payload now carry it too.

## [2.8.0] - 2026-08-31

### Security
- `READ_ONLY` was enforced only in the fe-movements UI (hiding "crear movimiento"/"crear
  servicio") — no backend endpoint validated the caller's role, only membership. Added
  `WorkspaceQueryService.verifyCanWrite(workspaceId)`, which resolves the caller's role via the
  already-cached `UserService.getMe(workspaceId)` and rejects with 403 when it's `READ_ONLY` (or
  the caller isn't a member at all). Wired into every create/update/delete path across movements,
  budgets, goals, subscriptions, income, categories and currencies — `MembershipCheckAspect`
  (backing `@RequiresMembership`, used only by mutating methods) now calls it instead of the
  plain membership check, and the handful of `save`/`create` methods that resolve their workspace
  via `WorkspaceContextService.getActiveWorkspaceId()` (no existing entity to hang
  `@RequiresMembership` off yet) call it explicitly. Bank management was deliberately left
  untouched — it's a per-user list (`UserBank`), not workspace-scoped, so a workspace role
  doesn't apply to it. Reads are unaffected: READ_ONLY members can still see everything, only
  mutations are blocked.

## [2.7.0] - 2026-08-31

### Added
- Cached the two api-identity calls that fired on almost every request (`UserService.getMe()`/
  `getMe(workspaceId)`, `WorkspaceQueryService.verifyUserIsMemberOfWorkspace`) for 5 hours via a
  new Redis `IDENTITY_CACHE`, keyed per-caller (and per-workspace where relevant) off the
  authenticated principal's email. Previously every one of those calls was a synchronous,
  uncached, timeout-less HTTP round-trip to api-identity — if it hung even briefly, this app
  couldn't serve a single operation despite the caller's JWT still being valid. A revoked
  membership is never masked by the cache: `verifyUserIsMemberOfWorkspace` only caches the
  successful (granted) outcome, so a removal always re-checks against api-identity immediately.

### Changed
- `GET /v1/users/me` now enriches the response with `metadata.workspaceRole` — the caller's role
  in their default workspace (`DEFAULT_WORKSPACE` setting), resolved server-side so the frontend
  doesn't need a second call. Omitted (stays whatever api-identity returned, i.e. absent) when the
  user has no default workspace configured.
- `WorkspaceMemberDTO.Metadata` dropped `members: string[]` — it was fully redundant with
  `memberDetails` (which already has email plus userId/role, everything `members` had and more).

### Security
- `application-prod.yaml` hardcoded the RabbitMQ username/password in plain text
  (`api-movements`/`api-movements`) while `DB_USERNAME`/`DB_PASSWORD`/`REDIS_PASSWORD`/
  `CORS_ALLOWED_ORIGINS` right next to it were already env vars — same pattern already fixed in
  api-identity this round. Now `${RABBIT_USERNAME}`/`${RABBIT_PASSWORD}`, no default.

## [2.5.0] - 2026-08-30

### Fixed
- N+1 in `GET /v1/expenses`, the highest-traffic endpoint in the app: `categories`/`currency`/`bank`
  on `Movement` are all `LAZY`, and `getExpenseBy`'s JPQL had no `JOIN FETCH`/`@EntityGraph`, so
  mapping a page of results (`movementMapper.toRecord` touches `currency`/`bank`,
  `enrichMovementWithIcons` touches `categories`) could run up to 3N+1 queries. `getExpenseBy` now
  `LEFT JOIN FETCH`es `currency`/`bank` directly (safe with `Pageable` since both are *-to-one). The
  `@ManyToMany categories` can't be fetch-joined the same way without Hibernate paginating in memory
  ("firstResult/maxResults specified with collection fetch"), so it's hydrated instead by a second,
  page-scoped query (`findByIdInFetchingCategories`) that populates it on the very same managed
  entity instances via Hibernate's session identity map — 2 queries total per page, regardless of N.
- `GoalAddService.update` silently ignored an explicit `targetDate: null` — it only overwrote the
  field when non-null, so "clear the target date" (the documented way to remove it, used by both
  web's `EditGoalModal` and mobile's `goal-sheet.tsx`) was indistinguishable from omitting the field
  and did nothing. `targetDate` is now always applied as sent, unlike `name`/`targetAmount` which
  stay partial-update (null = leave unchanged).

### Security
- No rate limiting anywhere in this backend, unlike api-identity — one of the home-lab's
  internet-exposed services, with neither the bank-statement import endpoint nor the standard CRUD
  under any abuse protection. New `RateLimiterService` (same Redis-backed fixed-window design as
  api-identity's) backs two limits: a generous global one (`RateLimitInterceptor`, 200
  req/min/user, applied to all of `/v1/**` via a `HandlerInterceptor` so it doesn't need touching
  every controller individually) and a much stricter one specific to
  `MovementImportFileService.importMovementsByFile` (10/hour/user) — that endpoint writes the
  upload to disk and parses it entirely with PDFBox, not a light CRUD operation. New
  `RateLimitExceededException` (429, same shape as api-identity's).
- `/ws/**` was (and stays) `permitAll()` at the HTTP layer — required for SockJS's handshake/XHR
  fallback requests, which aren't the STOMP CONNECT frame itself — but nothing validated the STOMP
  frames flowing over the resulting session: no `ChannelInterceptor` checked CONNECT or SUBSCRIBE at
  all. Topics are addressed by workspace id or by another user's email/Keycloak subject in plain
  text (`/topic/movimientos/{workspaceId}/new`, `/topic/invitations/{email}/new`), so any client
  that opened the SockJS connection — authenticated or not — could subscribe to any topic and
  passively harvest movements, services, categories, notifications and invitations from any
  workspace. New `StompAuthChannelInterceptor` on the client-inbound channel: CONNECT now requires a
  valid Bearer JWT (same `JwtDecoder`/`JwtAuthenticationConverter` beans the HTTP filter chain
  already uses — fe-movements and movements-mobile already send `Authorization: Bearer <token>` as
  a STOMP connect header, so no client-side change was needed), and every SUBSCRIBE is checked
  against the connected user before being allowed through — a workspace-scoped topic requires
  membership (verified against api-identity), an email-scoped topic requires the destination email
  to match the caller's own, and `/topic/workspace/default/{subject}` requires the destination's
  Keycloak subject to match the caller's own JWT `sub` claim. A destination matching none of the
  known topic shapes is rejected by default rather than let through.

### Changed
- Removed the unused `spring-boot-starter-oauth2-authorization-server` and
  `spring-boot-starter-security-oauth2-client` Gradle dependencies — this service only ever acts as
  an OAuth2 resource server validating Keycloak JWTs, never issues tokens, and is never itself an
  OAuth2 client. Both classes were dead classpath/native-image weight; the actual resource-server
  classes in use (`JwtDecoder`, `NimbusJwtDecoder`, `.oauth2ResourceServer()`) were only reachable
  as a transitive dependency of the authorization-server starter, which no longer holds — replaced
  with the correct, minimal `spring-boot-starter-oauth2-resource-server` declared directly.
- `CategoryInsightRecord.currency` (`GET /v1/insights`) is now a resolved `CurrencyRecord {symbol,
  id}`, matching `GoalRecord`/`BudgetRecord`/`MovementRecord`, instead of a bare currency-symbol
  `String` — the only money-bearing response in the API that didn't already do this. The rendered
  value was already identical either way (the string was `Currency.symbol` all along), but the
  inconsistent shape meant Insights couldn't carry a currency id the way every other card can.
  `InsightService` resolves it via the existing `CurrencyRepository`/`CurrencyMapper`, falling back
  to `CurrencyRecord(symbol, null)` if the symbol doesn't match a stored `Currency` (shouldn't
  happen in practice — the symbol always originates from a resolved `WorkspaceCurrency`). fe-movements
  (`InsightsPanel.tsx`) and movements-mobile (`insights-panel.tsx`) updated to read
  `insight.currency.symbol`.

### Added
- `GET /v1/workspace/invitations/sent` and `DELETE /v1/workspace/invitations/{invitationId}` proxy
  api-identity's new sent-invitations endpoints (`IdentityClient.getSentInvitations`/
  `cancelInvitation`), so a workspace owner/collaborator can list invitations they sent and cancel a
  still-pending one before the recipient responds.
- Lightweight gamification: registration streaks + "budget met" badges, no points system.
  `GET /v1/gamification/streak` reports the authenticated user's consecutive-days streak in the
  active workspace, fed in real time by a new `StreakEventHandler` listening on the same
  `MovementRecord` creation event `BudgetThresholdEventHandler` already uses (so only genuine new
  movements count, never edits). A broken streak (no activity yesterday or today) is detected lazily
  on read — no scheduled job needed for that part. `GET /v1/gamification/badges` lists
  `BUDGET_MET` badges (workspace + category + period), awarded by a new `BudgetBadgeJob`
  (`@Scheduled`, same cron as `MonthlySummaryJob`, last day of month 23:00) once a month's spend is
  final — a budget can't be "cumplido" mid-period. Yearly running-total budgets (year set, month
  null) are intentionally excluded from monthly badge evaluation to avoid a redundant badge every
  month the running total stays low; "always active" (year/month both null) and specific-month
  budgets are the ones this rewards. New `user_streaks`/`badges` tables (migration 057). No frontend
  wired up yet.

### Fixed
- `GoalAddService.update`/`.contribute` and `BudgetAddService.update` crashed with a
  `ClassCastException` on every call (`PATCH /v1/goals/{id}`, `PATCH /v1/goals/{id}/contribute`,
  `PATCH /v1/budgets/{id}`) — `MembershipCheckAspect` casts `args[idParamIndex()]` to `Long` to
  resolve the workspace before the method runs, but `@RequiresMembership` defaults `idParamIndex`
  to 0, and all three methods take the DTO first and the `Long id` second (`update(dto, id)`,
  `contribute(dto, id)`). Fixed by adding `idParamIndex = 1` to all three, matching the same
  `(dto, id)` shape `MovementAddService.updateMovement` already annotates correctly. Invisible to
  the existing unit-test suite: `GoalAddServiceTest`/`BudgetAddServiceTest` instantiate the service
  directly (bypassing the Spring AOP proxy, so the aspect never runs), and
  `MembershipCheckAspectTest` fabricates the annotation with whatever `idParamIndex` the test
  chooses, so a mismatch between a method's real parameter order and its own annotation can't
  surface in either suite — only a real Spring-context call does.
- `InvitationPublishServiceWebSocket.onInvitationReceived` was publishing the raw RabbitMQ
  `InvitationReceivedEvent` (field `invitationId`) straight over STOMP, but the frontend caches it
  as the same shape `GET /v1/workspace/invitations` returns (`WorkspaceInvitationDTO`, field `id`).
  A live-pushed invitation therefore had `id: undefined` in the frontend cache, and accepting it
  sent `PATCH /workspace/invitations/undefined`, which api-movements' `@PathVariable Long
  invitationId` rejected with `MethodArgumentTypeMismatchException`. Now maps the event into a
  `WorkspaceInvitationDTO` (status `PENDING`) before publishing, matching the REST shape exactly.
  Also updated `BaseControllerIntegrationTest`'s WireMock stubs and
  `OnboardingControllerIntegrationTest`'s assertions, which still mocked/verified the old two-call
  `POST /v1/users` + `POST /v1/workspaces` pattern instead of the new `POST /v1/onboarding/start` —
  a gap from the atomic-onboarding change above that the integration suite (not run at the time)
  would have caught.

### Added
- Onboarding now calls api-identity's new `POST /v1/onboarding/start` instead of two separate
  requests (`POST /v1/users` then `POST /v1/workspaces`), so a failure between the two calls can no
  longer leave a user with no workspace. `IdentityClient.createLogInUser(UserToAdd)` removed
  (dead — no remaining callers); `UserAddService.createLogInUser` renamed to `buildUserToAdd` and is
  now a pure builder with no HTTP call. `WorkspaceAddService.createWorkspaces` (batch) removed, only
  reachable from the old onboarding path.
- Gateway support for kicking a workspace member: `DELETE /v1/workspace/{workspaceId}/members/{userId}`
  forwards to api-identity via a new `IdentityClient.removeMember`, and clears the removed user's
  `DEFAULT_WORKSPACE` setting if it pointed to that workspace (same cleanup `leaveWorkspace` already
  did for a self-initiated departure). Mirrored `WorkspaceMemberDTO.Metadata.memberDetails` so the
  frontend has each member's userId, not just their email.
- Consume two new RabbitMQ events from api-identity: `identity.invitation.accepted` (pushes
  `MEMBERSHIP_UPDATED` to `/topic/workspace/{id}/members/update` so open clients refresh the member
  list when someone joins) and `identity.member.removed` (pushes `WORKSPACE_LEFT` to
  `/topic/membership/{email}/remove` so a kicked user's client reacts live). Previously only
  invitation-sent existed on this exchange.
- Goals and Insights now publish real-time notifications via the existing `NotificationService`,
  the same mechanism budgets/subscriptions already use. `GoalAddService.contribute()` notifies
  (`SUCCESS`) the first time a contribution makes `currentAmount` reach `targetAmount`. New
  `InsightThresholdEventHandler` mirrors `BudgetThresholdEventHandler`'s stateless before/after
  transition trick — on each non-income movement, it computes the affected category's spending
  deviation just before and just after the movement (via a new `InsightService.evaluateCategory`
  overload) and notifies (`INFO`) only on the exact movement that crosses the ±25% threshold, with
  no schema changes or "already notified" tracking needed.

### Removed
- Investments feature entirely: `Investment`/`InvestmentType` entities, controllers, services, the
  Yahoo Finance valuation client, and the plazo-fijo calculator. Migration `055_drop_tables_investment.sql`
  drops the `investment` and `investment_type` tables (`044`-`047` are left untouched as history).
  `MembershipDomain.INVESTMENT`, `EventType.INVESTMENT_*`, and `UserSettingKey.DEFAULT_INVESTMENT_TYPE`
  removed accordingly.

## [2.3.0] - 2026-08-18

### Added
- Savings goals (`Goal`): create/list/update goals per workspace with a target amount, optional target
  date and manual "contribute" action; response includes a computed `progressPercent` capped at 100.
  New `GET/POST/PATCH/DELETE /v1/goals` endpoints with workspace membership checks.
- Spending insights endpoint (`GET /v1/insights`): flags categories whose current-month spend deviates
  more than ±25% from the trailing 6-month average, built on top of the monthly summary snapshot data.
- Financial projection endpoint (`GET /v1/projection`): extrapolates a conservative linear cash-flow
  trend (current cumulative balance + average monthly net × months out) for 0/3/6/12 months ahead.
- `demo` Spring profile with idempotent seed data (movements, budgets, a subscription, recurring
  income, and goals) for workspace id 1, guarded by `@Profile("demo")`.
- CI step to auto-tag `main` with `vX.Y.Z` (read from `build.gradle`) after a successful build, skipped
  if the tag already exists.
- Per-category monthly breakdown (`gastosPorCategoria`) added to the monthly summary snapshot payload,
  enabling the insights/projection features to build on existing snapshot data instead of recomputing
  from raw movements.

### Changed
- `MonthlySummaryByCurrencyRecord` now includes a `gastosPorCategoria` field (per-category totals for
  that currency/month).

## [2.2.0]
### Added
- Rate limiting on sensitive endpoints and assorted security hardening.
- Swagger/OpenAPI documentation refresh across controllers.

## [2.1.0]
### Added
- Multi-app / multi-workspace migration: movements, income, subscriptions, categories and budgets are
  now scoped by workspace instead of a single implicit account.
- Notifications for subscription overdue payments and budget threshold crossings.
- Onboarding flow fixes for new workspaces.

## [2.0.0]
### Added
- Multiple categories per movement (`movement_categories` join table), replacing the single
  `category_id` column on `movements`.
- Workspace-scoped currencies (`workspace_currencies`) and per-workspace category catalog
  (`workspace_categories`).
- "Time to recover a expense" calculator based on trailing average savings.
- Chart of monthly savings evolution alongside spend.

## [1.0.x] - [0.8.x]
### Added
- Initial iterations of the movement tracking domain: banks, bank-statement PDF import (BBVA,
  Galicia), recurring income, subscriptions/services with payment tracking, budgets (monthly/annual/
  one-time) with threshold alerts, investments with live Yahoo Finance valuation and a time-deposit
  calculator, shared workspaces with role-based invitations, WebSocket (STOMP/SockJS) push updates,
  Keycloak OAuth2/JWT authentication, Liquibase migrations, and Prometheus metrics.

[Unreleased]: https://github.com/matiasferrerovilas/api-movements/compare/v2.3.0...HEAD
[2.3.0]: https://github.com/matiasferrerovilas/api-movements/compare/v2.2.0...v2.3.0
