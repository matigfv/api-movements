package api.m2.movements.domain.movements;

import java.util.List;

public enum MovementType {
    DEBITO,
    CREDITO,
    INGRESO,
    REINTEGRO;

    public static final List<String> INGRESO_TYPES = List.of(INGRESO.name());
    public static final List<String> GASTO_TYPES = List.of(DEBITO.name(), CREDITO.name());
    public static final List<String> REINTEGRO_TYPES = List.of(REINTEGRO.name());

    public static boolean isMoneyIn(String type) {
        return INGRESO.name().equals(type) || REINTEGRO.name().equals(type);
    }
}
