package api.movements.api.admin;

import api.movements.application.gamification.BudgetBadgeJob;
import api.movements.application.income.RecurringIncomeJob;
import api.movements.application.movements.CreditInstallmentJob;
import api.movements.application.movements.MovementResyncService;
import api.movements.application.subscriptions.SubscriptionOverdueJob;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/admin")
@Tag(name = "Admin", description = "Endpoints administrativos — requieren ROLE_ADMIN")
public class AdminController {

    private final RecurringIncomeJob recurringIncomeJob;
    private final CreditInstallmentJob creditInstallmentJob;
    private final SubscriptionOverdueJob subscriptionOverdueJob;
    private final BudgetBadgeJob budgetBadgeJob;
    private final MovementResyncService movementResyncService;

    @Operation(
            summary = "Ejecutar job de ingresos recurrentes",
            description = "Corre manualmente RecurringIncomeJob (normalmente el 1° de cada mes a las 6:00).",
            responses = @ApiResponse(responseCode = "200", description = "Job ejecutado")
    )
    @PostMapping("/crons/recurring-income")
    @ResponseStatus(HttpStatus.OK)
    public void runRecurringIncomeJob() {
        recurringIncomeJob.generateRecurringIncomes();
    }

    @Operation(
            summary = "Ejecutar job de cuotas de crédito",
            description = "Corre manualmente CreditInstallmentJob (normalmente el 1° de cada mes a las 6:30).",
            responses = @ApiResponse(responseCode = "200", description = "Job ejecutado")
    )
    @PostMapping("/crons/credit-installments")
    @ResponseStatus(HttpStatus.OK)
    public void runCreditInstallmentJob() {
        creditInstallmentJob.generateNextInstallments();
    }

    @Operation(
            summary = "Ejecutar job de servicios vencidos",
            description = "Corre manualmente SubscriptionOverdueJob (normalmente todos los días a las 9:00).",
            responses = @ApiResponse(responseCode = "200", description = "Job ejecutado")
    )
    @PostMapping("/crons/subscription-overdue")
    @ResponseStatus(HttpStatus.OK)
    public void runSubscriptionOverdueJob() {
        subscriptionOverdueJob.notifyOverdueSubscriptions();
    }

    @Operation(
            summary = "Ejecutar job de badges de presupuesto",
            description = "Corre manualmente BudgetBadgeJob (normalmente el último día del mes a las 23:00).",
            responses = @ApiResponse(responseCode = "200", description = "Job ejecutado")
    )
    @PostMapping("/crons/budget-badges")
    @ResponseStatus(HttpStatus.OK)
    public void runBudgetBadgeJob() {
        budgetBadgeJob.evaluateClosedBudgets();
    }

    @Operation(
            summary = "Reenviar todos los movimientos",
            description = "Publica cada movimiento existente en movements.topic como movement.updated, para que "
                    + "los consumidores (Eva) reconstruyan su copia. Devuelve la cantidad reenviada.",
            responses = @ApiResponse(responseCode = "200", description = "Movimientos reenviados")
    )
    @PostMapping("/movements/resync")
    @ResponseStatus(HttpStatus.OK)
    public int resyncMovements() {
        return movementResyncService.resyncAll();
    }
}
