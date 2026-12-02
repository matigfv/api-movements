package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.MovementItem;
import api.m2.movements.domain.movements.MovementItemUnit;
import api.m2.movements.dto.movements.MovementItemDto;
import api.m2.movements.infrastructure.movements.MovementItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MovementItemService {
    private final MovementItemRepository movementItemRepository;

    @Transactional(readOnly = true)
    public List<MovementItemDto> getItems(Long movementId) {
        return movementItemRepository.findByMovementIdOrderByIdAsc(movementId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, List<MovementItemDto>> getItemsByMovementIds(List<Long> movementIds) {
        if (movementIds.isEmpty()) {
            return Map.of();
        }
        return movementItemRepository.findByMovementIdInOrderByIdAsc(movementIds).stream()
                .collect(Collectors.groupingBy(
                        MovementItem::getMovementId,
                        Collectors.mapping(this::toDto, Collectors.toList())));
    }

    @Transactional
    public void replaceItems(Long movementId, List<MovementItemDto> items) {
        movementItemRepository.deleteByMovementId(movementId);
        if (items == null || items.isEmpty()) {
            return;
        }

        var entities = items.stream()
                .map(dto -> MovementItem.builder()
                        .movementId(movementId)
                        .quantity(dto.quantity())
                        .unit(MovementItemUnit.valueOf(dto.unit()))
                        .description(dto.description())
                        .price(dto.price())
                        .build())
                .toList();
        movementItemRepository.saveAll(entities);
    }

    @Transactional
    public void deleteItemsOf(List<Long> movementIds) {
        if (movementIds.isEmpty()) {
            return;
        }
        movementItemRepository.deleteByMovementIdIn(movementIds);
    }

    private MovementItemDto toDto(MovementItem item) {
        return MovementItemDto.builder()
                .id(item.getId())
                .quantity(item.getQuantity())
                .unit(item.getUnit().name())
                .description(item.getDescription())
                .price(item.getPrice())
                .build();
    }
}
