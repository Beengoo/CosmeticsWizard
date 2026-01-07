package xyz.beengoo.cosmeticswizard.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class HatRegistry {

    private final Map<String, Hat> hats = new ConcurrentHashMap<>();

    public boolean register(@NotNull Hat hat) {
        return hats.putIfAbsent(hat.getId(), hat) == null;
    }

    public @Nullable Hat registerOrReplace(@NotNull Hat hat) {
        return hats.put(hat.getId(), hat);
    }

    public @Nullable Hat unregister(@NotNull String id) {
        return hats.remove(id);
    }

    public boolean unregister(@NotNull Hat hat) {
        return hats.remove(hat.getId(), hat);
    }

    public @NotNull Optional<Hat> get(@NotNull String id) {
        return Optional.ofNullable(hats.get(id));
    }

    public @Nullable Hat getOrNull(@NotNull String id) {
        return hats.get(id);
    }

    public boolean contains(@NotNull String id) {
        return hats.containsKey(id);
    }

    public @NotNull Collection<Hat> getAll() {
        return Collections.unmodifiableCollection(hats.values());
    }

    public @NotNull Collection<String> getAllIds() {
        return Collections.unmodifiableCollection(hats.keySet());
    }

    public int size() {
        return hats.size();
    }

    public void clear() {
        hats.clear();
    }
}
