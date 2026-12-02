package api.m2.movements.shared.util;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class GeneratedLedger<K> {

    private final Map<K, Integer> remaining = new HashMap<>();

    public GeneratedLedger(Collection<K> existing) {
        existing.forEach(key -> remaining.merge(key, 1, Integer::sum));
    }

    public boolean consume(K key) {
        Integer count = remaining.get(key);
        if (count == null) {
            return false;
        }
        if (count == 1) {
            remaining.remove(key);
        } else {
            remaining.put(key, count - 1);
        }
        return true;
    }
}
