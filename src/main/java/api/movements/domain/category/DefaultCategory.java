package api.movements.domain.category;

import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.StringUtils;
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
                .anyMatch(cat -> Strings.CI.equals(cat.description, StringUtils.trim(description)));
    }

    public static DefaultCategory fromDescription(String description) {
        if (description == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(cat -> Strings.CI.equals(cat.description, StringUtils.trim(description)))
                .findFirst()
                .orElse(null);
    }
}
