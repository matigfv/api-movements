package api.m2.movements.infrastructure.movements.pdf;

import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.shared.exception.BusinessException;
import api.m2.movements.domain.movements.ParsedExpense;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class SantanderPdfExtractorHelper extends PdfExtractorHelper {

    private static final String BANK = "SANTANDER";
    private static final String CURRENCY_SYMBOL = "EUR";

    private static final String CREDIT_MARKER = "CREDITO SANTANDER";
    private static final String ACCOUNT_MARKER = "CUENTA ONLINE SANTANDER";

    private static final DateTimeFormatter ACCOUNT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter CREDIT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private static final Pattern ACCOUNT_DATE_LINE = Pattern.compile("^\\d{2}/\\d{2}/\\d{4}$");
    private static final String ACCOUNT_VALUE_DATE_PREFIX = "Fecha valor:";
    private static final Pattern ACCOUNT_PAGE_NOISE = Pattern.compile(
            "^(TITULAR:|CUENTA ONLINE SANTANDER|Saldo:|Últimos movimientos|Fecha operación|Documento impreso|Página \\d+).*");
    private static final Pattern ACCOUNT_AMOUNT_TAIL = Pattern.compile("(-?[\\d.]+,\\d{2}) EUR\\s+-?[\\d.]+,\\d{2} EUR$");

    private static final Pattern CREDIT_LINE = Pattern.compile(
            "^(\\d{2}-\\d{2}-\\d{4})\\s+\\d{2}-\\d{2}-\\d{4}\\s+(.+?)\\s+(-?[\\d.]+,\\d{2})$");
    private static final int CREDIT_DATE_POSITION = 1;
    private static final int CREDIT_CONCEPT_POSITION = 2;
    private static final int CREDIT_AMOUNT_POSITION = 3;

    private static final Pattern ACCOUNT_PREFIXES = Pattern.compile(
            "^(Transaccion Contactless En|Pago Movil En|Compra Internet En|Compra Normal|Compra)\\s+",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ACCOUNT_CARD_SUFFIX = Pattern.compile(
            ",?\\s*Tarj(?:\\.|eta)\\s*:?\\s*\\*?\\s*\\d+.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREDIT_PREFIXES = Pattern.compile(
            "^(TRANSACCION CONTACTLESS|COMPRA PAISES UME|COMPRA INTERNET|COMPRA)\\s+");
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("\\s+");

    @Override
    public String getBank() {
        return BANK;
    }

    @Override
    public List<ParsedExpense> parse(String pdfText) {
        if (pdfText.contains(CREDIT_MARKER)) {
            return this.parseCreditStatement(pdfText);
        }
        if (pdfText.contains(ACCOUNT_MARKER)) {
            return this.parseAccountMovements(pdfText);
        }
        throw new BusinessException("El PDF no parece un extracto de cuenta ni de tarjeta de Santander");
    }

    private List<ParsedExpense> parseAccountMovements(String pdfText) {
        var result = new ArrayList<ParsedExpense>();

        LocalDate currentDate = null;
        var concept = new StringBuilder();

        for (String rawLine : pdfText.lines().toList()) {
            String line = rawLine.trim();
            if (ACCOUNT_DATE_LINE.matcher(line).matches()) {
                currentDate = LocalDate.parse(line, ACCOUNT_DATE_FORMAT);
                concept.setLength(0);
                continue;
            }
            if (currentDate == null || line.isEmpty() || line.startsWith(ACCOUNT_VALUE_DATE_PREFIX)
                    || ACCOUNT_PAGE_NOISE.matcher(line).matches()) {
                continue;
            }

            Matcher amountMatcher = ACCOUNT_AMOUNT_TAIL.matcher(line);
            if (!amountMatcher.find()) {
                concept.append(line).append(' ');
                continue;
            }

            concept.append(line, 0, amountMatcher.start());
            this.buildAccountExpense(currentDate, concept.toString(), amountMatcher.group(1))
                    .ifPresent(result::add);
            currentDate = null;
            concept.setLength(0);
        }
        return result;
    }

    private Optional<ParsedExpense> buildAccountExpense(LocalDate date, String rawConcept, String rawAmount) {
        var amount = parseAmount(rawAmount);
        if (amount.isEmpty() || amount.get().signum() == 0) {
            log.warn("Movimiento de cuenta Santander sin importe válido: '{}'", rawConcept);
            return Optional.empty();
        }
        var type = amount.get().signum() < 0 ? MovementType.DEBITO : MovementType.INGRESO;
        return Optional.of(ParsedExpense.builder()
                .date(date)
                .reference(this.cleanAccountConcept(rawConcept))
                .currencySymbol(CURRENCY_SYMBOL)
                .amount(amount.get().abs())
                .type(type)
                .build());
    }

    private List<ParsedExpense> parseCreditStatement(String pdfText) {
        return pdfText.lines()
                .map(String::trim)
                .map(CREDIT_LINE::matcher)
                .filter(Matcher::matches)
                .map(this::buildCreditExpense)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<ParsedExpense> buildCreditExpense(Matcher matcher) {
        var amount = parseAmount(matcher.group(CREDIT_AMOUNT_POSITION));
        if (amount.isEmpty() || amount.get().signum() == 0) {
            log.warn("Línea de tarjeta Santander sin importe válido: '{}'", matcher.group(0));
            return Optional.empty();
        }
        var type = amount.get().signum() < 0 ? MovementType.REINTEGRO : MovementType.CREDITO;
        return Optional.of(ParsedExpense.builder()
                .date(LocalDate.parse(matcher.group(CREDIT_DATE_POSITION), CREDIT_DATE_FORMAT))
                .reference(this.cleanCreditConcept(matcher.group(CREDIT_CONCEPT_POSITION)))
                .currencySymbol(CURRENCY_SYMBOL)
                .amount(amount.get().abs())
                .type(type)
                .build());
    }

    private String cleanAccountConcept(String concept) {
        String cleaned = MULTIPLE_SPACES.matcher(concept.trim()).replaceAll(" ");
        cleaned = ACCOUNT_CARD_SUFFIX.matcher(cleaned).replaceFirst("");
        cleaned = ACCOUNT_PREFIXES.matcher(cleaned).replaceFirst("");
        return this.stripTrailingSeparators(cleaned);
    }

    private String cleanCreditConcept(String concept) {
        String cleaned = MULTIPLE_SPACES.matcher(concept.trim()).replaceAll(" ");
        cleaned = CREDIT_PREFIXES.matcher(cleaned).replaceFirst("");
        return this.stripTrailingSeparators(cleaned);
    }

    private String stripTrailingSeparators(String value) {
        return value.replaceAll("[,\\s]+$", "").trim();
    }
}
