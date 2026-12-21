package org.domi.furnace.server.plugin;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.ItemRegistry;

/** {@link EntityEdit.OnCooldowns}: 서버 플레이어의 아이템 재사용 대기 표 조작(호환 모듈 {@code Player.cooldowns} NMS 보기). 플레이어 주인 스레드에서. */
final class PlayerCooldownEdits {

    private PlayerCooldownEdits() {}

    static Object apply(EntityEdit.OnCooldowns op, Player p, ItemRegistry items) {
        return switch (op.op()) {
            case "span" -> p.cooldownSpan(id(items, op.item()));
            case "tick" -> p.cooldownTick();
            case "setTick" -> {
                p.cooldownTick(op.ticks());
                yield null;
            }
            case "add" -> {
                p.addCooldown(id(items, op.item()), op.ticks());
                yield null;
            }
            case "remove" -> {
                p.removeCooldown(id(items, op.item()));
                yield null;
            }
            case "tickAll" -> {
                p.tickCooldowns();
                yield null;
            }
            case "all" -> {
                var m = new java.util.LinkedHashMap<String, int[]>();
                p.cooldownsSnapshot().forEach((k, v) -> m.put(items.nameOf(k), v));
                yield m;
            }
            default -> throw new IllegalArgumentException("unknown cooldown op " + op.op());
        };
    }

    private static int id(ItemRegistry items, String key) {
        int id = key == null ? -1 : items.idOf(key);
        if (id < 0) throw new IllegalArgumentException("unknown item " + key);
        return id;
    }
}
