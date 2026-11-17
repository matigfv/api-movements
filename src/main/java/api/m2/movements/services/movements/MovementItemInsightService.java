package api.m2.movements.services.movements;

import api.m2.movements.projections.ItemPriceRowProjection;
import api.m2.movements.records.movements.ItemPriceSeriesRecord;
import api.m2.movements.repositories.MovementItemRepository;
import api.m2.movements.services.workspaces.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Lecturas derivadas del desglose, acotadas al workspace activo. Cualquier miembro (incluido
 * READ_ONLY) puede leerlas, por eso no llevan {@code @RequiresMembership}.
 */
@Service
@RequiredArgsConstructor
public class MovementItemInsightService {

    // shortcut: tope fijo de sugerencias, subir o paginar si un workspace tiene más productos distintos.
    private static final int MAX_DESCRIPTIONS = 200;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final MovementItemRepository movementItemRepository;
    private final WorkspaceContextService workspaceContextService;

    @Transactional(readOnly = true)
    public List<ItemPriceSeriesRecord> getPriceHistory(String description) {
        if (description == null || description.isBlank()) {
            return List.of();
        }
        var rows = movementItemRepository.findPriceRowsByDescription(
                workspaceContextService.getActiveWorkspaceId(), description.trim());

        var pointsBySeries = new LinkedHashMap<String, List<ItemPriceSeriesRecord.Point>>();
        for (ItemPriceRowProjection row : rows) {
            var key = row.getUnit().name() + "|" + row.getCurrency();
            pointsBySeries.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(new ItemPriceSeriesRecord.Point(row.getPurchaseDate(), this.unitPrice(row)));
        }

        return pointsBySeries.entrySet().stream()
                .map(entry -> {
                    var parts = entry.getKey().split("\\|");
                    var points = entry.getValue();
                    return new ItemPriceSeriesRecord(parts[0], parts[1], points, this.variation(points));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getKnownDescriptions() {
        return movementItemRepository.findDistinctDescriptions(
                workspaceContextService.getActiveWorkspaceId(), PageRequest.of(0, MAX_DESCRIPTIONS));
    }

    private BigDecimal unitPrice(ItemPriceRowProjection row) {
        return row.getPrice().divide(row.getQuantity(), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal variation(List<ItemPriceSeriesRecord.Point> points) {
        if (points.size() < 2) {
            return null;
        }
        var first = points.getFirst().unitPrice();
        var last = points.getLast().unitPrice();
        if (first.signum() == 0) {
            return null;
        }
        return last.subtract(first)
                .multiply(ONE_HUNDRED)
                .divide(first, 1, RoundingMode.HALF_UP);
    }
}
