package api.m2.movements.application.keep;

import api.m2.movements.dto.balance.CategoryAmountRecord;
import api.m2.movements.dto.balance.MonthlySummaryByCurrencyRecord;
import api.m2.movements.infrastructure.balance.MonthlyMovementProjection;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Component
public class MonthlyReportPdf {

    private static final Locale LOCALE = Locale.of("es", "AR");
    private static final DateTimeFormatter TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", LOCALE);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");
    private static final float TITLE_SIZE = 18;
    private static final float HEADING_SIZE = 13;
    private static final float TEXT_SIZE = 9;
    private static final float SPACING = 8;
    private static final float FULL_WIDTH = 100;
    private static final float[] DETAIL_WIDTHS = {1.0f, 4.0f, 2.0f, 1.0f, 2.0f};

    public byte[] render(YearMonth month, List<MonthlySummaryByCurrencyRecord> summaries,
                         List<MonthlyMovementProjection> movements) {
        var out = new ByteArrayOutputStream();
        var document = new Document(PageSize.A4);
        PdfWriter.getInstance(document, out);
        document.open();
        document.add(paragraph("Resumen de " + TITLE.format(month), TITLE_SIZE));

        for (var summary : summaries) {
            document.add(paragraph(summary.currency(), HEADING_SIZE));
            var totals = table(2, 1);
            row(totals, "Ingresos", money(summary.totalIncome()));
            row(totals, "Gastos", money(summary.totalSpent()));
            row(totals, "Balance", money(summary.net()));
            document.add(totals);
            if (!summary.spendingByCategory().isEmpty()) {
                document.add(categories(summary.spendingByCategory()));
            }
        }

        document.add(paragraph("Movimientos", HEADING_SIZE));
        if (movements.isEmpty()) {
            document.add(paragraph("Sin movimientos en el mes", TEXT_SIZE));
        } else {
            document.add(detail(movements));
        }
        document.close();
        return out.toByteArray();
    }

    private static PdfPTable categories(List<CategoryAmountRecord> categories) {
        var table = table(2, 1);
        header(table, "Categoría", "Gasto");
        categories.forEach(category -> row(table, category.category(), money(category.amount())));
        return table;
    }

    private static PdfPTable detail(List<MonthlyMovementProjection> movements) {
        var table = table(DETAIL_WIDTHS);
        header(table, "Fecha", "Descripción", "Tipo", "Moneda", "Monto");
        movements.forEach(movement -> row(table, DAY.format(movement.getCashDate()), movement.getDescription(),
                movement.getType(), movement.getCurrency(), money(movement.getAmount())));
        return table;
    }

    private static Paragraph paragraph(String text, float size) {
        var paragraph = new Paragraph(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, size));
        paragraph.setSpacingBefore(SPACING);
        paragraph.setSpacingAfter(SPACING);
        return paragraph;
    }

    private static PdfPTable table(float... widths) {
        var table = new PdfPTable(widths);
        table.setWidthPercentage(FULL_WIDTH);
        table.setSpacingAfter(SPACING);
        return table;
    }

    private static void header(PdfPTable table, String... titles) {
        cells(table, FontFactory.getFont(FontFactory.HELVETICA_BOLD, TEXT_SIZE), titles);
        table.setHeaderRows(1);
    }

    private static void row(PdfPTable table, String... values) {
        cells(table, FontFactory.getFont(FontFactory.HELVETICA, TEXT_SIZE), values);
    }

    private static void cells(PdfPTable table, Font font, String... values) {
        for (var i = 0; i < values.length; i++) {
            var cell = new PdfPCell(new Phrase(values[i], font));
            cell.setHorizontalAlignment(i > 0 && i == values.length - 1 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(cell);
        }
    }

    private static String money(BigDecimal amount) {
        return String.format(LOCALE, "%,.2f", amount.setScale(2, RoundingMode.HALF_UP));
    }
}
