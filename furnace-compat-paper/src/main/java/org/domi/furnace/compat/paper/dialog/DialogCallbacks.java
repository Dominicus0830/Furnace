package org.domi.furnace.compat.paper.dialog;

import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.event.ClickCallback;
import org.domi.furnace.api.nbt.NbtCompound;

/** {@code DialogAction.customClick(callback, options)}: 누름은 {@code paper:click_callback} 알림으로 돌아온다(Paper 와 같은 이름). */
final class DialogCallbacks {
    private DialogCallbacks() {}

    static final Key ID = Key.key("paper", "click_callback");

    private record Entry(DialogActionCallback callback, AtomicInteger uses, long expiresAt) {}

    private static final Map<UUID, Entry> CALLBACKS = new ConcurrentHashMap<>();

    static BinaryTagHolder register(DialogActionCallback callback, ClickCallback.Options options) {
        long now = System.nanoTime();
        CALLBACKS.values().removeIf(e -> e.expiresAt() - now <= 0);
        UUID id = UUID.randomUUID();
        Duration lifetime = options.lifetime();
        long nanos = lifetime.compareTo(Duration.ofDays(36500)) > 0 ? Duration.ofDays(36500).toNanos() : lifetime.toNanos();
        int uses = options.uses();
        CALLBACKS.put(id, new Entry(callback, new AtomicInteger(uses == ClickCallback.UNLIMITED_USES ? Integer.MAX_VALUE : uses), now + nanos));
        return BinaryTagHolder.binaryTagHolder(new NbtCompound().putString("id", id.toString()).toString());
    }

    /** 알림 하나를 등록한 곳에 넘긴다. 없거나 다 썼거나 지난 것은 버린다. */
    static void run(NbtCompound payload, Audience audience) {
        UUID id;
        try {
            id = UUID.fromString(payload.getString("id"));
        } catch (IllegalArgumentException e) {
            return;
        }
        Entry e = CALLBACKS.get(id);
        if (e == null) return;
        int left = e.uses().getAndDecrement();
        if (left <= 1 || e.expiresAt() - System.nanoTime() <= 0) CALLBACKS.remove(id);
        if (left > 0 && e.expiresAt() - System.nanoTime() > 0) e.callback().accept(new ResponseView(payload), audience);
    }
}
