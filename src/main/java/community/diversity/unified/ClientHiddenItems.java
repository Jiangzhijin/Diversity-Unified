package community.diversity.unified;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;

final class ClientHiddenItems {
    private static volatile List<Identifier> hidden = List.of();
    private static final Map<String, Consumer<List<Identifier>>> LISTENERS = new ConcurrentHashMap<>();

    private ClientHiddenItems() {}

    static List<Identifier> current() {
        return hidden;
    }

    static void update(List<Identifier> items) {
        var snapshot = List.copyOf(items);
        if (hidden.equals(snapshot)) return;
        hidden = snapshot;
        LISTENERS.values().forEach(listener -> listener.accept(snapshot));
    }

    static void subscribe(String viewer, Consumer<List<Identifier>> callback) {
        if (callback == null) {
            LISTENERS.remove(viewer);
        } else {
            LISTENERS.put(viewer, callback);
            callback.accept(hidden);
        }
    }
}
