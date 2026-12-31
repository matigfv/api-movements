package api.movements.application.movements;

import org.apache.commons.lang3.StringUtils;
import api.movements.domain.movements.ItemPriceRowProjection;
import api.movements.dto.movements.ItemPriceSeriesRecord;
import api.movements.domain.movements.MovementItemRepository;
import api.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MovementItemInsightService {

    private static final int MAX_DESCRIPTIONS = 200;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final MovementItemRepository movementItemRepository;
    private final WorkspaceContextService workspaceContextService;

    @Transactional(readOnly = true)
    public List<ItemPriceSeriesRecord> getPriceHistory(String description) {
        if (StringUtils.isBlank(description)) {
            return List.of();
        }
        var rows = movementItemRepository.findPriceRowsByDescription(
                workspaceContextService.getActiveWorkspaceId(), StringUtils.trim(description));

        var pointsBySeries = new LinkedHashMap<String, List<ItemPriceSeriesRecord.Point>>();
        for (ItemPriceRowProjection row : rows) {
            var key = row.getUnit().name() + "|" + row.getCurrency();
            pointsBySeries.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(ItemPriceSeriesRecord.Point.builder()
                            .date(row.getPurchaseDate())
                            .unitPrice(this.unitPrice(row))
                            .build());
        }

        return pointsBySeries.entrySet().stream()
                .map(entry -> {
                    var parts = entry.getKey().split("\\|");
                    var points = entry.getValue();
                    return ItemPriceSeriesRecord.builder()
                            .unit(parts[0])
                            .currency(parts[1])
                            .points(points)
                            .variationPercent(this.variation(points))
                            .build();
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
