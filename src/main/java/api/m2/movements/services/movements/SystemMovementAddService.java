package api.m2.movements.services.movements;

import lombok.Builder;
import api.m2.movements.entities.movements.Movement;
import api.m2.movements.helpers.GeneratedLedger;
import api.m2.movements.records.categories.CategoryUpdateRecord;
import api.m2.movements.records.movements.MovementItemDto;
import api.m2.movements.records.movements.MovementRecord;
import api.m2.movements.records.movements.MovementToAdd;
import api.m2.movements.repositories.MovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class SystemMovementAddService implements MovementSaver {

    private final MovementRepository movementRepository;
    private final MovementFactory movementFactory;
    private final MovementPersister movementPersister;
    private final MovementRecordAssembler assembler;

    @Override
    @Transactional
    public MovementRecord saveMovement(MovementToAdd dto, Long workspaceId, Long ownerId) {
        var movementRecord = movementPersister.persistAndPublish(
                movementFactory.create(dto, workspaceId, ownerId), dto, this::enrich);

        log.info("Movimiento de sistema guardado: id={}, type={}", movementRecord.id(), dto.type());
        return movementRecord;
    }

    private MovementRecord enrich(Movement movement, List<MovementItemDto> items) {
        var context = assembler.contextWithoutIdentity(movement.getWorkspaceId());
        return assembler.assemble(movement, context, items);
    }

    @Transactional
    public int generateNextCreditInstallments(YearMonth statementMonth) {
        var targetMonth = statementMonth.plusMonths(1);
        var pending = this.inStatement(statementMonth, statementMonth.minusMonths(1), statementMonth);
        var alreadyGenerated = this.alreadyGeneratedInstallments(statementMonth, targetMonth);

        int generated = 0;
        for (var previous : pending) {
            if (alreadyGenerated.consume(this.installmentKey(previous, previous.getCuotaActual() + 1))) {
                continue;
            }
            this.saveMovement(this.buildNextInstallment(previous, targetMonth),
                    previous.getWorkspaceId(), previous.getOwnerId());
            generated++;
        }

        log.info("Cuotas de crédito (resumen de {}): {} generadas, {} ya existían",
                statementMonth, generated, pending.size() - generated);
        return generated;
    }

    private List<Movement> inStatement(YearMonth statementMonth, YearMonth... queryMonths) {
        return Arrays.stream(queryMonths)
                .flatMap(month -> movementRepository.findCreditoMovementsWithPendingInstallments(
                        month.getYear(), month.getMonthValue()).stream())
                .filter(movement -> this.statementOf(movement).equals(statementMonth))
                .toList();
    }

    private YearMonth statementOf(Movement movement) {
        return movement.getCreditCycle().statementMonth(movement.getDate());
    }

    private GeneratedLedger<InstallmentKey> alreadyGeneratedInstallments(YearMonth statementMonth,
                                                                          YearMonth targetMonth) {
        var existing = movementRepository.findCreditoInstallmentsBetween(
                statementMonth.atDay(1), targetMonth.plusMonths(1).atDay(1));
        return new GeneratedLedger<>(existing.stream()
                .filter(movement -> this.statementOf(movement).equals(targetMonth))
                .map(movement -> this.installmentKey(movement, movement.getCuotaActual()))
                .toList());
    }

    private InstallmentKey installmentKey(Movement movement, Integer cuotaActual) {
        return InstallmentKey.builder()
                .workspaceId(movement.getWorkspaceId())
                .ownerId(movement.getOwnerId())
                .description(movement.getDescription())
                .amount(movement.getAmount().stripTrailingZeros())
                .currency(movement.getCurrency().getSymbol())
                .cuotaActual(cuotaActual)
                .cuotasTotales(movement.getCuotasTotales())
                .build();
    }

    @Builder
    private record InstallmentKey(Long workspaceId, Long ownerId, String description, BigDecimal amount,
                                  String currency, Integer cuotaActual, Integer cuotasTotales) {
    }

    private MovementToAdd buildNextInstallment(Movement previous, YearMonth targetMonth) {
        var categories = previous.getCategories().stream()
                .map(c -> CategoryUpdateRecord.builder().description(c.getDescription()).build())
                .toList();

        return MovementToAdd.builder()
                .amount(previous.getAmount())
                .date(targetMonth.atDay(1))
                .description(previous.getDescription())
                .categories(categories)
                .type(previous.getType().name())
                .currency(previous.getCurrency().getSymbol())
                .cuotaActual(previous.getCuotaActual() + 1)
                .cuotasTotales(previous.getCuotasTotales())
                .bank(previous.getBank() != null ? previous.getBank().getDescription() : null)
                .lastCreditPayment(previous.getLastCreditPayment())
                .build();
    }
}
