package api.m2.movements.domain.category;

import java.util.Arrays;

public enum DefaultCategory {

    SIN_CATEGORIA("SIN CATEGORIA", false),
    SERVICIOS("SERVICIOS", false),
    HOGAR("HOGAR", false),
    STREAMING("STREAMING", true),
    SUPERMERCADO("SUPERMERCADO", true),
    TRANSPORTE("TRANSPORTE", true),
    SALUD("SALUD", true),
    ENTRETENIMIENTO("ENTRETENIMIENTO", true);

    private final String description;
    private final boolean deletable;

    DefaultCategory(String description, boolean deletable) {
        this.description = description;
        this.deletable = deletable;
    }

    public String getDescription() {
        return description;
    }

    public boolean isDeletable() {
        return deletable;
    }

    public static boolean isDefault(String description) {
        if (description == null) {
            return false;
        }
        return Arrays.stream(values())
                .anyMatch(cat -> cat.description.equalsIgnoreCase(description.trim()));
    }

    public static DefaultCategory fromDescription(String description) {
        if (description == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(cat -> cat.description.equalsIgnoreCase(description.trim()))
                .findFirst()
                .orElse(null);
    }
}
