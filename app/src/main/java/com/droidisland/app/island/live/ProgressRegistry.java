package com.droidisland.app.island.live;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** Bounded, process-only set of independent notification keys. Caller serializes access. */
public final class ProgressRegistry<T> {
    private final int capacity;
    private final Function<T, String> key;
    private final Predicate<T> navigation;
    private final LinkedHashMap<String, T> items = new LinkedHashMap<>();

    public ProgressRegistry(int capacity, Function<T, String> key, Predicate<T> navigation) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.key = key;
        this.navigation = navigation;
    }

    public void put(T item) {
        String id = key.apply(item);
        items.remove(id);
        items.put(id, item);
        while (items.size() > capacity) items.remove(items.keySet().iterator().next());
    }

    public boolean remove(String id) { return items.remove(id) != null; }
    public void removeIf(Predicate<T> predicate) { items.values().removeIf(predicate); }
    public void clear() { items.clear(); }

    public List<T> snapshot(boolean prioritizeNavigation) {
        ArrayList<T> result = new ArrayList<>(items.values());
        Collections.reverse(result);
        if (prioritizeNavigation) result.sort((a, b) ->
                Boolean.compare(navigation.test(b), navigation.test(a)));
        return Collections.unmodifiableList(result);
    }
}
