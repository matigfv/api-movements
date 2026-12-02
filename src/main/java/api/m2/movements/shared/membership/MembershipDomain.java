package api.m2.movements.shared.membership;

import api.m2.movements.domain.budgets.Budget;
import api.m2.movements.domain.goals.Goal;
import api.m2.movements.domain.income.Income;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.subscriptions.Subscription;
import api.m2.movements.domain.shared.WorkspaceScoped;

public enum MembershipDomain {
    MOVEMENT(Movement.class, "Movimiento no encontrado"),
    INCOME(Income.class, "Ingreso no encontrado"),
    SUBSCRIPTION(Subscription.class, "Servicio no encontrado"),
    BUDGET(Budget.class, "Presupuesto no encontrado"),
    GOAL(Goal.class, "Meta de ahorro no encontrada");

    private final Class<? extends WorkspaceScoped> entityType;
    private final String notFoundMessage;

    MembershipDomain(Class<? extends WorkspaceScoped> entityType, String notFoundMessage) {
        this.entityType = entityType;
        this.notFoundMessage = notFoundMessage;
    }

    public Class<? extends WorkspaceScoped> entityType() {
        return entityType;
    }

    public String notFoundMessage() {
        return notFoundMessage;
    }
}
