package api.m2.movements.unit.services

import api.m2.movements.domain.movements.MovementType
import api.m2.movements.infrastructure.movements.pdf.ParserRegistry
import api.m2.movements.infrastructure.movements.pdf.PdfExtractorHelper
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.dto.movements.MovementFileToAdd
import api.m2.movements.dto.movements.MovementToAdd
import api.m2.movements.domain.movements.ParsedExpense
import api.m2.movements.application.category.CategoryAddService
import api.m2.movements.application.category.rules.CategoryMatcher
import api.m2.movements.application.category.rules.CategoryRuleService
import api.m2.movements.application.category.rules.MerchantKeyNormalizer
import api.m2.movements.application.movements.MovementAddService
import api.m2.movements.application.movements.files.strategies.SantanderImportService
import spock.lang.Specification

import java.time.LocalDate

class SantanderImportServiceTest extends Specification {

    MovementAddService movementAddService = Mock(MovementAddService)
    ParserRegistry parserRegistry = Stub(ParserRegistry)
    CategoryAddService categoryAddService = Stub(CategoryAddService)
    PdfExtractorHelper parser = Stub(PdfExtractorHelper)
    CategoryRuleService categoryRuleService = Stub(CategoryRuleService)
    SantanderImportService service

    String eur = "EUR"

    def setup() {
        service = new SantanderImportService(movementAddService, parserRegistry, categoryAddService, categoryRuleService)
        parserRegistry.getParser("SANTANDER") >> parser
        categoryRuleService.matcherFor(1L) >> new CategoryMatcher(new MerchantKeyNormalizer(), ["MERCADONA": "SUPERMERCADO"], [:])
        categoryAddService.resolveDefaultCategory(_ as String) >> CategoryRecord.builder().id(1L).description("SIN_CATEGORIA").isActive(true).isDeletable(false).build()
    }

    def "match - should match SANTANDER case insensitively and not SANTANDER RIO"() {
        expect:
        service.match("santander")
        !service.match("SANTANDER RIO")
        !service.match("BBVA")
    }

    def "process - should map parsed lines to movements keeping the per-line type"() {
        given:
        parser.parse("texto") >> [
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 8))
                        .reference("Mercadona")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("2.50"))
                        .type(MovementType.DEBITO)
                        .build(),
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 7))
                        .reference("Bizum De Ana")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("111.72"))
                        .type(MovementType.INGRESO)
                        .build(),
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 9, 26))
                        .reference("VENPAY IVS")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("3.00"))
                        .type(MovementType.REINTEGRO)
                        .build()
        ]

        when:
        service.process(MovementFileToAdd.builder().file("texto").workspaceId(1L).build())

        then:
        1 * movementAddService.saveExpenseAll(_ as List<MovementToAdd>) >> { List args ->
            def movements = args[0] as List<MovementToAdd>
            assert movements*.type() == ["DEBITO", "INGRESO", "REINTEGRO"]
            assert movements*.amount() == [new BigDecimal("2.50"), new BigDecimal("111.72"), new BigDecimal("3.00")]
            assert movements.every { it.currency() == "EUR" && it.bank() == "SANTANDER" }
            assert movements.every { it.cuotaActual() == 0 && it.cuotasTotales() == 0 }
        }
    }

    def "process - should truncate descriptions longer than the movements column"() {
        given:
        def longConcept = "Transferencia Inmediata A Favor De Fulano De Tal Concepto Alquiler Octubre"
        parser.parse("texto") >> [
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 8))
                        .reference(longConcept)
                        .currencySymbol(eur)
                        .amount(new BigDecimal("700.00"))
                        .type(MovementType.DEBITO)
                        .build(),
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 8))
                        .reference("Mercadona")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("2.50"))
                        .type(MovementType.DEBITO)
                        .build()
        ]

        when:
        service.process(MovementFileToAdd.builder().file("texto").workspaceId(1L).build())

        then:
        1 * movementAddService.saveExpenseAll(_ as List<MovementToAdd>) >> { List args ->
            def movements = args[0] as List<MovementToAdd>
            assert movements[0].description().length() <= 60
            assert longConcept.startsWith(movements[0].description())
            assert movements[1].description() == "Mercadona"
        }
    }

    def "process - should use the learned rule category and fall back to the default one"() {
        given:
        parser.parse("texto") >> [
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 8))
                        .reference("Mercadona")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("2.50"))
                        .type(MovementType.DEBITO)
                        .build(),
                ParsedExpense.builder()
                        .date(LocalDate.of(2026, 10, 8))
                        .reference("Kiosko Nuevo")
                        .currencySymbol(eur)
                        .amount(new BigDecimal("1.00"))
                        .type(MovementType.DEBITO)
                        .build()
        ]

        when:
        service.process(MovementFileToAdd.builder().file("texto").workspaceId(1L).build())

        then:
        1 * movementAddService.saveExpenseAll(_ as List<MovementToAdd>) >> { List args ->
            def movements = args[0] as List<MovementToAdd>
            assert movements[0].categories()*.description() == ["SUPERMERCADO"]
            assert movements[1].categories()*.description() == ["SIN_CATEGORIA"]
        }
    }
}
