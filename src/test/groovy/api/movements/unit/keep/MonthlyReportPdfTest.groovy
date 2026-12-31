package api.movements.unit.keep

import api.movements.application.keep.MonthlyReportPdf
import api.movements.dto.balance.CategoryAmountRecord
import api.movements.dto.balance.MonthlySummaryByCurrencyRecord
import api.movements.infrastructure.balance.MonthlyMovementProjection
import org.openpdf.text.pdf.PdfReader
import org.openpdf.text.pdf.parser.PdfTextExtractor
import spock.lang.Specification

import java.time.LocalDate
import java.time.YearMonth

class MonthlyReportPdfTest extends Specification {

    def "prints the totals, the categories and each movement of the month"() {
        given:
        def summary = MonthlySummaryByCurrencyRecord.builder()
                .currency("ARS")
                .totalIncome(2000000.00G)
                .totalSpent(1234.50G)
                .net(1998765.50G)
                .spendingByCategory([CategoryAmountRecord.builder()
                        .category("Supermercado")
                        .amount(1234.50G)
                        .build()])
                .build()
        def movement = Stub(MonthlyMovementProjection) {
            getCashDate() >> LocalDate.of(2026, 12, 3)
            getDescription() >> "Compra del mes"
            getType() >> "DEBITO"
            getCurrency() >> "ARS"
            getAmount() >> 1234.50G
        }

        when:
        def bytes = new MonthlyReportPdf().render(YearMonth.of(2026, 12), [summary], [movement])
        def text = new PdfTextExtractor(new PdfReader(bytes)).getTextFromPage(1)

        then:
        ["Resumen de diciembre 2026", "ARS", "2.000.000,00", "Supermercado", "Compra del mes", "03/12", "1.234,50"]
                .every { text.contains(it) }
    }
}
