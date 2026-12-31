package api.movements.application.category.rules;

import org.apache.commons.lang3.StringUtils;
import api.movements.domain.category.WorkspaceCategory;
import api.movements.domain.category.CategoryRule;
import api.movements.domain.movements.Movement;
import api.movements.domain.category.DefaultCategory;
import api.movements.domain.category.CategoryRuleRepository;
import api.movements.domain.movements.MovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryRuleService {

    private static final String UNCATEGORIZED = DefaultCategory.SIN_CATEGORIA.getDescription();

    private final CategoryRuleRepository categoryRuleRepository;
    private final MovementRepository movementRepository;
    private final MerchantKeyNormalizer normalizer;

    @Transactional
    public CategoryMatcher matcherFor(Long workspaceId) {
        if (!categoryRuleRepository.existsByWorkspaceId(workspaceId)) {
            this.bootstrapFromHistory(workspaceId);
        }
        Map<String, String> byKey = new HashMap<>();
        Map<String, CategoryRule> bestByHead = new HashMap<>();
        for (CategoryRule rule : categoryRuleRepository.findByWorkspaceIdWithCategory(workspaceId)) {
            byKey.put(rule.getMerchantKey(), rule.getCategory().getDescription());
            var head = normalizer.headOf(rule.getMerchantKey());
            if (StringUtils.isNotEmpty(head)) {
                bestByHead.merge(head, rule, (a, b) -> a.getHits() >= b.getHits() ? a : b);
            }
        }
        Map<String, String> byHead = new HashMap<>();
        bestByHead.forEach((head, rule) -> byHead.put(head, rule.getCategory().getDescription()));
        return new CategoryMatcher(normalizer, byKey, byHead);
    }

    @Transactional
    public void learn(Long workspaceId, String description, WorkspaceCategory category) {
        var key = normalizer.keyOf(description);
        if (StringUtils.isEmpty(key) || this.isUncategorized(category)) {
            return;
        }
        var rule = categoryRuleRepository.findByWorkspaceIdAndMerchantKey(workspaceId, key)
                .map(existing -> this.reinforce(existing, category))
                .orElseGet(() -> CategoryRule.builder()
                        .workspaceId(workspaceId)
                        .merchantKey(key)
                        .category(category)
                        .build());
        categoryRuleRepository.save(rule);
        log.info("Regla de categoría aprendida: workspace={}, comercio='{}', categoría='{}'",
                workspaceId, key, category.getDescription());
    }

    @Transactional
    public int applyToUncategorized(Long workspaceId, String description, WorkspaceCategory category) {
        var key = normalizer.keyOf(description);
        if (StringUtils.isEmpty(key) || this.isUncategorized(category)) {
            return 0;
        }
        var updated = movementRepository.findByWorkspaceIdAndCategoryDescription(workspaceId, UNCATEGORIZED).stream()
                .filter(movement -> key.equals(normalizer.keyOf(movement.getDescription())))
                .toList();
        updated.forEach(movement -> movement.setCategories(new HashSet<>(Set.of(category))));
        movementRepository.saveAll(updated);
        if (!updated.isEmpty()) {
            log.info("Recategorizados {} movimientos sin categoría de '{}' a '{}'", updated.size(), key, category.getDescription());
        }
        return updated.size();
    }

    private void bootstrapFromHistory(Long workspaceId) {
        Map<String, Map<WorkspaceCategory, Integer>> votes = new HashMap<>();
        for (Movement movement : movementRepository.findByWorkspaceIdWithCategories(workspaceId)) {
            this.singleRealCategory(movement).ifPresent(category -> {
                var key = normalizer.keyOf(movement.getDescription());
                if (StringUtils.isNotEmpty(key)) {
                    votes.computeIfAbsent(key, k -> new HashMap<>()).merge(category, 1, Integer::sum);
                }
            });
        }
        var rules = votes.entrySet().stream()
                .map(entry -> {
                    var winner = entry.getValue().entrySet().stream()
                            .max(Comparator.comparingInt(Map.Entry::getValue))
                            .orElseThrow();
                    return CategoryRule.builder()
                            .workspaceId(workspaceId)
                            .merchantKey(entry.getKey())
                            .category(winner.getKey())
                            .hits(winner.getValue())
                            .build();
                })
                .toList();
        categoryRuleRepository.saveAll(rules);
        log.info("Reglas de categoría iniciales para workspace={}: {}", workspaceId, rules.size());
    }

    private Optional<WorkspaceCategory> singleRealCategory(Movement movement) {
        var real = movement.getCategories().stream().filter(category -> !this.isUncategorized(category)).toList();
        return real.size() == 1 ? Optional.of(real.getFirst()) : Optional.empty();
    }

    private CategoryRule reinforce(CategoryRule rule, WorkspaceCategory category) {
        if (rule.getCategory().getId().equals(category.getId())) {
            rule.setHits(rule.getHits() + 1);
        } else {
            rule.setCategory(category);
            rule.setHits(1);
        }
        return rule;
    }

    private boolean isUncategorized(WorkspaceCategory category) {
        return UNCATEGORIZED.equals(category.getDescription());
    }
}
