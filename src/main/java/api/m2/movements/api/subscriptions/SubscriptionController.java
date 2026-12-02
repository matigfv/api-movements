package api.m2.movements.api.subscriptions;

import api.m2.movements.dto.subscriptions.SubscriptionRecord;
import api.m2.movements.dto.subscriptions.SubscriptionToAdd;
import api.m2.movements.dto.subscriptions.UpdateSubscriptionRecord;
import api.m2.movements.application.subscriptions.SubscriptionAddService;
import api.m2.movements.application.subscriptions.SubscriptionQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/subscriptions")
@Tag(name = "Subscriptions", description = "API para la gestión de suscripciones personales")
public class SubscriptionController {
    private final SubscriptionQueryService subscriptionQueryService;
    private final SubscriptionAddService subscriptionAddService;

    @Operation(
            summary = "Obtener servicios",
            description = "Recupera una lista de servicios filtrados por diferentes criterios",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Lista de servicios encontrados",
                            content = @Content(
                                    mediaType = "application/json",
                                    array = @ArraySchema(schema = @Schema(implementation = SubscriptionRecord.class))
                            )
                    )
            }
    )
    @GetMapping
    public List<SubscriptionRecord> getSubscriptionBy(
            @Parameter(description = "ID de la moneda para filtrar")
            @RequestParam(required = false) List<String> currencySymbol,
            @Parameter(description = "Fecha de ultimo pago del servicio")
            @RequestParam(required = false) LocalDate lastPayment) {
        return subscriptionQueryService.getSubscriptionsBy(currencySymbol, lastPayment);
    }

    @Operation(
            summary = "Servicios sin pagar en un mes",
            description = "Servicios del workspace activo que quedaron sin pagar en el mes indicado — "
                    + "usado por el paso de conciliación del cierre de mes.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Lista de servicios impagos en ese mes",
                            content = @Content(
                                    mediaType = "application/json",
                                    array = @ArraySchema(schema = @Schema(implementation = SubscriptionRecord.class))
                            )
                    )
            }
    )
    @GetMapping("/unpaid")
    public List<SubscriptionRecord> getUnpaidForMonth(
            @Parameter(description = "Año del período") @RequestParam int year,
            @Parameter(description = "Mes del período (1-12)") @RequestParam int month) {
        return subscriptionQueryService.getUnpaidForMonth(year, month);
    }

    @Operation(
            summary = "Crear servicios",
            description = "Creo un servicio",
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Servicio creado",
                            content = @Content(
                                    mediaType = "application/json",
                                    array = @ArraySchema(schema = @Schema(implementation = SubscriptionRecord.class))
                            )
                    )
            }
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void saveService(@Valid @RequestBody SubscriptionToAdd subscriptionToAdd) {
        subscriptionAddService.save(subscriptionToAdd);
    }

    @Operation(
            summary = "Registrar pago del servicio",
            description = "Registra el pago de un servicio existente y genera un movimiento asociado",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Servicio pagado correctamente",
                            content = @Content(schema = @Schema(implementation = SubscriptionRecord.class))
                    )
            }
    )
    @PatchMapping("/{id}/payment")
    @ResponseStatus(HttpStatus.OK)
    public void payService(@PathVariable Long id) {
        subscriptionAddService.paySubscriptionById(id);
    }

    @Operation(
            summary = "Actualizar un servicio",
            description = "Actualiza los datos de un servicio existente",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Servicio actualizado correctamente",
                            content = @Content(schema = @Schema(implementation = SubscriptionRecord.class))
                    )
            }
    )
    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void updateService(@PathVariable Long id, @RequestBody UpdateSubscriptionRecord updateService) {
        subscriptionAddService.updateSubscription(id, updateService);
    }

    @Operation(
            summary = "Eliminar un servicio",
            description = "Elimina un servicio existente por ID",
            responses = {
                    @ApiResponse(
                            responseCode = "204",
                            description = "Servicio eliminado correctamente"
                    )
            }
    )
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteService(@PathVariable Long id) {
        subscriptionAddService.deleteSubscription(id);
    }
}
