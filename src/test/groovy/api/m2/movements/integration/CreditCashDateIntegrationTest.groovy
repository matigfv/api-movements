package api.m2.movements.integration

import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.movements.CreditCycle
import api.m2.movements.domain.movements.MovementSearchCriteria
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.infrastructure.movements.datasource.jpa.MovementJpaRepository
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.PageRequest
import spock.lang.Unroll

import java.time.LocalDate

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class CreditCashDateIntegrationTest extends BaseControllerIntegrationTest {

    @Autowired
    MovementJpaRepository movementRepository

    @Autowired
    EntityManager entityManager

    private LocalDate cashDateOf(MovementType type, String date, CreditCycle cycle = CreditCycle.CLOSING) {
        def saved = movementRepository.saveAndFlush(Movement.builder()
                .amount(new BigDecimal("10.00"))
                .description("probe")
                .date(LocalDate.parse(date))
                .type(type)
                .creditCycle(cycle)
                .currency(testCurrency)
                .workspaceId(testWorkspaceId)
                .ownerId(testUserId)
                .build())
        entityManager.clear()
        def raw = entityManager.createNativeQuery("SELECT cash_date FROM movements WHERE id = ?1")
                .setParameter(1, saved.id)
                .singleResult
        return raw instanceof java.sql.Date ? raw.toLocalDate() : LocalDate.parse(raw.toString())
    }

    @Unroll
    def "CREDITO bought #date should be charged on #expected (statement closing on the business day before the last business day)"() {
        expect:
        cashDateOf(MovementType.CREDITO, date) == LocalDate.parse(expected)

        where:
        date         | expected
        "2026-10-29" | "2026-11-01"
        "2026-10-30" | "2026-12-01"
        "2026-11-03" | "2026-12-01"
        "2026-11-27" | "2026-12-01"
        "2026-11-28" | "2027-01-01"
        "2026-12-30" | "2027-01-01"
        "2026-12-31" | "2027-02-01"
        "2026-08-28" | "2026-09-01"
        "2026-09-29" | "2026-10-01"
        "2026-09-30" | "2026-11-01"
    }

    def "non-CREDITO movements count on their own date"() {
        expect:
        cashDateOf(MovementType.DEBITO, "2026-11-28") == LocalDate.parse("2026-11-28")
        cashDateOf(MovementType.INGRESO, "2026-11-30") == LocalDate.parse("2026-11-30")
    }

    @Unroll
    def "ONE_MONTH CREDITO bought #date should keep the legacy rule: charged #expected (one month later)"() {
        expect:
        cashDateOf(MovementType.CREDITO, date, CreditCycle.ONE_MONTH) == LocalDate.parse(expected)

        where:
        date         | expected
        "2026-11-28" | "2026-12-28"
        "2026-01-31" | "2026-02-28"
    }

    def "currentStatement returns only the credit purchases of the open statement"() {
        given:
        [["in", MovementType.CREDITO, "2026-11-28", CreditCycle.CLOSING],
         ["closed", MovementType.CREDITO, "2026-11-27", CreditCycle.CLOSING],
         ["debit", MovementType.DEBITO, "2026-12-01", CreditCycle.CLOSING],
         ["one-month", MovementType.CREDITO, "2026-11-05", CreditCycle.ONE_MONTH]].each { row ->
            cashDateOf(row[1], row[2], row[3])
        }
        def criteria = MovementSearchCriteria.builder()
                .currentStatement(true)
                .closingFrom(LocalDate.parse("2026-11-28"))
                .closingTo(LocalDate.parse("2026-12-30"))
                .monthFrom(LocalDate.parse("2026-11-01"))
                .monthTo(LocalDate.parse("2026-11-30"))
                .build()

        when:
        def found = movementRepository.getExpenseBy([testWorkspaceId], criteria, PageRequest.of(0, 20))

        then:
        found.content*.date*.toString() == ["2026-11-28", "2026-11-05"]
    }

    def "GET movement with currentStatement - should return only the credit purchases of the open statement"() {
        given:
        def today = LocalDate.now()
        cashDateOf(MovementType.CREDITO, today.toString())
        cashDateOf(MovementType.DEBITO, today.toString())
        cashDateOf(MovementType.CREDITO, today.minusMonths(3).toString())

        when:
        def result = mockMvc.perform(get("/v1/movement")
                .param("currentStatement", "true")
                .param("isLive", "false")
                .with(jwtAuth()))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.totalElements').value(1))
                .andExpect(jsonPath('$.content[0].type').value("CREDITO"))
    }
}
