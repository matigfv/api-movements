package api.m2.movements.integration

import api.m2.movements.domain.banks.Bank
import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.domain.banks.BankRepository
import api.m2.movements.infrastructure.movements.datasource.jpa.MovementJpaRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType

import java.time.LocalDate

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

class MovementControllerIntegrationTest extends BaseControllerIntegrationTest {

    @Autowired
    MovementJpaRepository movementRepository

    @Autowired
    BankRepository bankRepository

    def "GET /v1/movement - should return paginated movements"() {
        given:
        def category = getOrCreateCategory("SIN_CATEGORIA")
        movementRepository.saveAndFlush(Movement.builder()
                .amount(new BigDecimal("100.00"))
                .description("Test expense")
                .type(MovementType.DEBITO)
                .date(LocalDate.now())
                .ownerId(testUserId)
                .workspaceId(testWorkspaceId)
                .currency(testCurrency)
                .categories([category] as Set)
                .cuotaActual(0)
                .cuotasTotales(0)
                .build())

        when:
        def result = mockMvc.perform(get("/v1/movement")
                .with(jwtAuth())
                .param("page", "0")
                .param("size", "10"))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.content').isArray())
    }

    def "GET /v1/movement - should return empty page when no movements"() {
        when:
        def result = mockMvc.perform(get("/v1/movement")
                .with(jwtAuth())
                .param("page", "0")
                .param("size", "10"))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.content').isArray())
                .andExpect(jsonPath('$.content.length()').value(0))
    }

    def "POST /v1/movement - should create movement and return 201"() {
        given:
        def category = getOrCreateCategory("COMIDA")
        def bank = bankRepository.findByDescription("GALICIA")
                .orElseGet { bankRepository.save(Bank.builder().description("GALICIA").build()) }

        def request = [
                amount     : 250.50,
                date       : LocalDate.now().toString(),
                description: "Almuerzo",
                categories : [[description: "COMIDA"]],
                type       : "DEBITO",
                currency   : "ARS",
                cuotaActual: 0,
                cuotaTotal : 0,
                bank       : "GALICIA"
        ]

        when:
        def result = mockMvc.perform(post("/v1/movement")
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))

        then:
        result.andExpect(status().isCreated())
                .andExpect(jsonPath('$.description').value("Almuerzo"))
                .andExpect(jsonPath('$.amount').value(250.5))
                .andExpect(jsonPath('$.type').value("DEBITO"))
    }

    def "POST /v1/movement - should return 400 for invalid data"() {
        given:
        def request = [
                amount     : null,
                date       : LocalDate.now().toString(),
                description: "",
                categories : [[description: "COMIDA"]],
                type       : "DEBITO",
                currency   : "ARS"
        ]

        when:
        def result = mockMvc.perform(post("/v1/movement")
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))

        then:
        result.andExpect(status().isBadRequest())
    }

    def "POST /v1/movement/batch - should create every movement in one request and return 201"() {
        given:
        getOrCreateCategory("COMIDA")
        bankRepository.findByDescription("GALICIA")
                .orElseGet { bankRepository.save(Bank.builder().description("GALICIA").build()) }
        def request = ["Pan", "Leche"].collect { name ->
            [
                    amount     : 10.00,
                    date       : LocalDate.now().toString(),
                    description: name,
                    categories : [[description: "COMIDA"]],
                    type       : "DEBITO",
                    currency   : "ARS",
                    bank       : "GALICIA"
            ]
        }

        when:
        def result = mockMvc.perform(post("/v1/movement/batch")
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))

        then:
        result.andExpect(status().isCreated())
                .andExpect(jsonPath('$.length()').value(2))
                .andExpect(jsonPath('$[0].description').value("Pan"))
                .andExpect(jsonPath('$[1].description').value("Leche"))
    }

    def "POST /v1/movement/batch - should return 400 and save nothing when one item is invalid"() {
        given:
        def request = [
                [amount: 10.00, date: LocalDate.now().toString(), description: "Pan", type: "DEBITO",
                 currency: "ARS", bank: "GALICIA"],
                [amount: null, date: LocalDate.now().toString(), description: "", type: "DEBITO",
                 currency: "ARS", bank: "GALICIA"]
        ]
        def before = movementRepository.count()

        when:
        def result = mockMvc.perform(post("/v1/movement/batch")
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))

        then:
        result.andExpect(status().isBadRequest())
        movementRepository.count() == before
    }

    def "PATCH /v1/movement/{id} - should update movement"() {
        given:
        def category = getOrCreateCategory("SIN_CATEGORIA")
        def movement = movementRepository.save(Movement.builder()
                .amount(new BigDecimal("100.00"))
                .description("Original description")
                .type(MovementType.DEBITO)
                .date(LocalDate.now())
                .ownerId(testUserId)
                .workspaceId(testWorkspaceId)
                .currency(testCurrency)
                .categories([category] as Set)
                .cuotaActual(0)
                .cuotasTotales(0)
                .build())

        def updateRequest = [
                description: "Updated description",
                amount     : 150.00
        ]

        when:
        def result = mockMvc.perform(patch("/v1/movement/{id}", movement.id)
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateRequest)))

        then:
        result.andExpect(status().isNoContent())

        and:
        def updated = movementRepository.findById(movement.id).get()
        updated.description == "Updated description"
        updated.amount == new BigDecimal("150.00")
    }

    def "DELETE /v1/movement/{id} - should delete movement and return 204"() {
        given:
        def category = getOrCreateCategory("SIN_CATEGORIA")
        def movement = movementRepository.save(Movement.builder()
                .amount(new BigDecimal("100.00"))
                .description("To be deleted")
                .type(MovementType.DEBITO)
                .date(LocalDate.now())
                .ownerId(testUserId)
                .workspaceId(testWorkspaceId)
                .currency(testCurrency)
                .categories([category] as Set)
                .cuotaActual(0)
                .cuotasTotales(0)
                .build())

        when:
        def result = mockMvc.perform(delete("/v1/movement/{id}", movement.id)
                .with(jwtAuth()))

        then:
        result.andExpect(status().isNoContent())

        and:
        !movementRepository.findById(movement.id).isPresent()
    }

    def "DELETE /v1/movement/all - should delete the caller's movements and keep other users' ones"() {
        given:
        def category = getOrCreateCategory("SIN_CATEGORIA")
        def buildMovement = { Long ownerId ->
            movementRepository.save(Movement.builder()
                    .amount(new BigDecimal("100.00"))
                    .description("Bulk delete")
                    .type(MovementType.DEBITO)
                    .date(LocalDate.now())
                    .ownerId(ownerId)
                    .workspaceId(testWorkspaceId)
                    .currency(testCurrency)
                    .categories([category] as Set)
                    .cuotaActual(0)
                    .cuotasTotales(0)
                    .build())
        }
        def mine = [buildMovement(testUserId), buildMovement(testUserId)]
        def othersMovement = buildMovement(testUserId + 1000)

        when:
        def result = mockMvc.perform(delete("/v1/movement/all")
                .with(jwtAuth()))

        then:
        result.andExpect(status().isNoContent())

        and:
        mine.every { !movementRepository.findById(it.id).isPresent() }
        movementRepository.findById(othersMovement.id).isPresent()
    }

    def "DELETE /v1/movement/{id} - should return 404 for non-existent movement"() {
        when:
        def result = mockMvc.perform(delete("/v1/movement/{id}", 999999L)
                .with(jwtAuth()))

        then:
        result.andExpect(status().isNotFound())
    }

    def "GET /v1/movement - should require authentication"() {
        when:
        def result = mockMvc.perform(get("/v1/movement"))

        then:
        result.andExpect(status().isUnauthorized())
    }

    def "PATCH /v1/movement/{id} - changing the date of a CREDITO purchase across the closing moves it to the next statement"() {
        given:
        def category = getOrCreateCategory("SIN_CATEGORIA")
        def movement = movementRepository.save(Movement.builder()
                .amount(new BigDecimal("100.00"))
                .description("Compra con tarjeta")
                .type(MovementType.CREDITO)
                .date(LocalDate.of(2026, 11, 3))
                .ownerId(testUserId)
                .workspaceId(testWorkspaceId)
                .currency(testCurrency)
                .categories([category] as Set)
                .build())

        when:
        def patch = mockMvc.perform(patch("/v1/movement/{id}", movement.id)
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString([date: "2026-11-28"])))

        then:
        patch.andExpect(status().isNoContent())

        when:
        def list = mockMvc.perform(get("/v1/movement")
                .with(jwtAuth())
                .param("page", "0")
                .param("size", "10"))

        then:
        list.andExpect(status().isOk())
                .andExpect(jsonPath('$.content[0].date').value("2026-11-28"))
                .andExpect(jsonPath('$.content[0].statementClosing').value("2026-12-30"))
    }

    def "GET /v1/movement/items/descriptions - should merge movement and item descriptions, newest first"() {
        given:
        def save = { String description, LocalDate date, Long workspaceId ->
            movementRepository.saveAndFlush(Movement.builder()
                    .amount(new BigDecimal("10.00"))
                    .description(description)
                    .type(MovementType.DEBITO)
                    .date(date)
                    .ownerId(testUserId)
                    .workspaceId(workspaceId)
                    .currency(testCurrency)
                    .cuotaActual(0)
                    .cuotasTotales(0)
                    .build())
        }
        save("Nafta", LocalDate.now().minusDays(2), testWorkspaceId)
        save("nafta", LocalDate.now().minusDays(5), testWorkspaceId)
        save("Supermercado", LocalDate.now(), testWorkspaceId)
        save("De otro workspace", LocalDate.now(), testWorkspaceId + 1)

        when:
        def result = mockMvc.perform(get("/v1/movement/items/descriptions").with(jwtAuth()))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.length()').value(2))
                .andExpect(jsonPath('$[0]').value("Supermercado"))
                .andExpect(jsonPath('$[1]').value("Nafta"))
    }
}
