package api.movements.application.category.rules;

import org.apache.commons.lang3.StringUtils;
import java.util.Map;
import java.util.Optional;

public class CategoryMatcher {

    private final MerchantKeyNormalizer normalizer;
    private final Map<String, String> categoryByKey;
    private final Map<String, String> categoryByHead;

    public CategoryMatcher(MerchantKeyNormalizer normalizer, Map<String, String> categoryByKey, Map<String, String> categoryByHead) {
        this.normalizer = normalizer;
        this.categoryByKey = categoryByKey;
        this.categoryByHead = categoryByHead;
    }

    public Optional<String> match(String description) {
        var key = normalizer.keyOf(description);
        if (StringUtils.isEmpty(key)) {
            return Optional.empty();
        }
        var exact = categoryByKey.get(key);
        if (exact != null) {
            return Optional.of(exact);
        }
        var head = normalizer.headOf(description);
        return StringUtils.isEmpty(head) ? Optional.empty() : Optional.ofNullable(categoryByHead.get(head));
    }
}
