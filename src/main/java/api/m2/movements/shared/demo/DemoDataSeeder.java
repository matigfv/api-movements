package api.m2.movements.shared.demo;

import api.m2.movements.domain.budgets.Budget;
import api.m2.movements.domain.goals.Goal;
import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.domain.currencies.WorkspaceCurrency;
import api.m2.movements.domain.banks.Bank;
import api.m2.movements.domain.category.Category;
import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.domain.income.Income;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.subscriptions.Subscription;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.domain.banks.BankRepository;
import api.m2.movements.domain.budgets.BudgetRepository;
import api.m2.movements.domain.category.CategoryRepository;
import api.m2.movements.domain.currencies.CurrencyRepository;
import api.m2.movements.domain.goals.GoalRepository;
import api.m2.movements.domain.income.IncomeRepository;
import api.m2.movements.domain.movements.MovementRepository;
import api.m2.movements.domain.subscriptions.SubscriptionRepository;
import api.m2.movements.domain.category.WorkspaceCategoryRepository;
import api.m2.movements.domain.currencies.WorkspaceCurrencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;

@Component
@Profile("demo")
@Slf4j
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    static final long DEMO_WORKSPACE_ID = 1L;

    private static final long DEMO_USER_ID = 1L;
    private static final String DEMO_CURRENCY_SYMBOL = "ARS";
    private static final String DEMO_BANK = "GALICIA";

    private static final List<String> EXPENSE_CATEGORIES =
            List.of("Supermercado", "Transporte", "Servicios", "Streaming", "Restaurante", "Hogar");
    private static final int SEED_MONTHS = 3;
    private static final long AMOUNT_VARIATION_STEP = 137L;
    private static final int FIRST_MOVEMENT_DAY = 3;
    private static final int DAY_STEP_PER_CATEGORY = 4;
    private static final int GOAL_TARGET_MONTHS_AHEAD = 6;

    private final MovementRepository movementRepository;
    private final IncomeRepository incomeRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BudgetRepository budgetRepository;
    private final GoalRepository goalRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final BankRepository bankRepository;
    private final WorkspaceCategoryRepository workspaceCategoryRepository;
    private final WorkspaceCurrencyRepository workspaceCurrencyRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (movementRepository.existsByWorkspaceId(DEMO_WORKSPACE_ID)) {
            log.info("Demo profile: demo data already present for workspace id={}, skipping seed",
                    DEMO_WORKSPACE_ID);
            return;
        }

        Currency currency = findOrCreateCurrency();
        Bank bank = findOrCreateBank();
        List<WorkspaceCategory> categories = EXPENSE_CATEGORIES.stream()
                .map(this::findOrCreateCategory)
                .map(this::ensureWorkspaceCategory)
                .toList();

        ensureWorkspaceCurrency(currency);

        int movementsCreated = seedMovements(currency, bank, categories);
        int incomesCreated = seedRecurringIncome(currency, bank);
        seedBudgets(currency, categories);
        seedSubscription(currency);
        seedGoals(currency);

        log.info("Demo profile seed ready — workspace id={}, movements={}, incomes={}",
                DEMO_WORKSPACE_ID, movementsCreated, incomesCreated);
    }

    private Currency findOrCreateCurrency() {
        return currencyRepository.findBySymbol(DEMO_CURRENCY_SYMBOL)
                .orElseGet(() -> currencyRepository.save(Currency.builder()
                        .symbol(DEMO_CURRENCY_SYMBOL)
                        .description("Peso Argentino")
                        .enabled(true)
                        .build()));
    }

    private Bank findOrCreateBank() {
        return bankRepository.findByDescription(DEMO_BANK)
                .orElseGet(() -> bankRepository.save(Bank.builder().description(DEMO_BANK).build()));
    }

    private Category findOrCreateCategory(String description) {
        return categoryRepository.findByDescription(description)
                .orElseGet(() -> categoryRepository.save(Category.builder().description(description).build()));
    }

    private void ensureWorkspaceCurrency(Currency currency) {
        workspaceCurrencyRepository.findByWorkspaceIdAndCurrencyId(DEMO_WORKSPACE_ID, currency.getId())
                .orElseGet(() -> workspaceCurrencyRepository.save(WorkspaceCurrency.builder()
                        .workspaceId(DEMO_WORKSPACE_ID)
                        .currency(currency)
                        .build()));
    }

    private WorkspaceCategory ensureWorkspaceCategory(Category category) {
        return workspaceCategoryRepository.findByWorkspaceIdAndCategoryId(DEMO_WORKSPACE_ID, category.getId())
                .orElseGet(() -> workspaceCategoryRepository.save(WorkspaceCategory.builder()
                        .workspaceId(DEMO_WORKSPACE_ID)
                        .category(category)
                        .isActive(true)
                        .build()));
    }

    private int seedMovements(Currency currency, Bank bank, List<WorkspaceCategory> categories) {
        YearMonth currentMonth = YearMonth.from(LocalDate.now());
        BigDecimal[] baseAmounts = {
                new BigDecimal("45000.00"), new BigDecimal("18000.00"), new BigDecimal("12000.00"),
                new BigDecimal("4500.00"), new BigDecimal("22000.00"), new BigDecimal("30000.00"),
        };

        int created = 0;
        for (int monthsAgo = SEED_MONTHS - 1; monthsAgo >= 0; monthsAgo--) {
            YearMonth yearMonth = currentMonth.minusMonths(monthsAgo);
            for (int i = 0; i < categories.size(); i++) {
                WorkspaceCategory category = categories.get(i);
                BigDecimal amount = baseAmounts[i % baseAmounts.length]
                        .add(BigDecimal.valueOf((i + monthsAgo) * AMOUNT_VARIATION_STEP));
                int day = Math.min(FIRST_MOVEMENT_DAY + i * DAY_STEP_PER_CATEGORY, yearMonth.lengthOfMonth());

                Movement movement = Movement.builder()
                        .amount(amount)
                        .description(category.getDescription() + " - compra habitual")
                        .categories(new HashSet<>(List.of(category)))
                        .currency(currency)
                        .ownerId(DEMO_USER_ID)
                        .workspaceId(DEMO_WORKSPACE_ID)
                        .bank(bank)
                        .type(MovementType.DEBITO)
                        .date(yearMonth.atDay(day))
                        .build();
                movementRepository.save(movement);
                created++;
            }
        }
        return created;
    }

    private int seedRecurringIncome(Currency currency, Bank bank) {
        YearMonth currentMonth = YearMonth.from(LocalDate.now());
        int created = 0;
        for (int monthsAgo = SEED_MONTHS - 1; monthsAgo >= 0; monthsAgo--) {
            Income income = Income.builder()
                    .amount(new BigDecimal("650000.00"))
                    .currency(currency)
                    .userId(DEMO_USER_ID)
                    .bank(bank)
                    .workspaceId(DEMO_WORKSPACE_ID)
                    .build();
            incomeRepository.save(income);
            created++;
        }
        return created;
    }

    private void seedBudgets(Currency currency, List<WorkspaceCategory> categories) {
        WorkspaceCategory supermercado = categories.get(0);
        WorkspaceCategory transporte = categories.get(1);

        budgetRepository.save(Budget.builder()
                .workspaceId(DEMO_WORKSPACE_ID)
                .category(supermercado)
                .currency(currency)
                .amount(new BigDecimal("150000.00"))
                .build());

        budgetRepository.save(Budget.builder()
                .workspaceId(DEMO_WORKSPACE_ID)
                .category(transporte)
                .currency(currency)
                .amount(new BigDecimal("40000.00"))
                .build());
    }

    private void seedSubscription(Currency currency) {
        subscriptionRepository.save(Subscription.builder()
                .description("Netflix")
                .amount(new BigDecimal("4990.00"))
                .currency(currency)
                .workspaceId(DEMO_WORKSPACE_ID)
                .ownerId(DEMO_USER_ID)
                .lastPayment(LocalDate.now().minusMonths(1))
                .build());
    }

    private void seedGoals(Currency currency) {
        goalRepository.save(Goal.builder()
                .workspaceId(DEMO_WORKSPACE_ID)
                .name("Viaje a Bariloche")
                .targetAmount(new BigDecimal("500000.00"))
                .currentAmount(new BigDecimal("120000.00"))
                .currency(currency)
                .targetDate(LocalDate.now().plusMonths(GOAL_TARGET_MONTHS_AHEAD))
                .build());

        goalRepository.save(Goal.builder()
                .workspaceId(DEMO_WORKSPACE_ID)
                .name("Fondo de emergencia")
                .targetAmount(new BigDecimal("1000000.00"))
                .currentAmount(new BigDecimal("400000.00"))
                .currency(currency)
                .build());
    }
}
