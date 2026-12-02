package api.m2.movements.api.movements;

import api.m2.movements.dto.movements.ItemPriceSeriesRecord;
import api.m2.movements.application.movements.MovementItemInsightService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/expenses/items")
@Tag(name = "Movement items", description = "Lecturas derivadas del desglose de movimientos, del workspace activo")
public class MovementItemController {

    private final MovementItemInsightService movementItemInsightService;

    @Operation(
            summary = "Historial de precio de un producto",
            description = "Precio unitario (precio de la línea / cantidad) de cada vez que el producto "
                    + "apareció en un desglose, una serie por unidad y moneda, de más viejo a más nuevo."
    )
    @GetMapping("/price-history")
    public List<ItemPriceSeriesRecord> getPriceHistory(@RequestParam String description) {
        return movementItemInsightService.getPriceHistory(description);
    }

    @Operation(
            summary = "Productos ya cargados en desgloses",
            description = "Descripciones distintas de ítems del workspace, la más reciente primero. "
                    + "Pensado para autocompletar al cargar un desglose."
    )
    @GetMapping("/descriptions")
    public List<String> getKnownDescriptions() {
        return movementItemInsightService.getKnownDescriptions();
    }
}
