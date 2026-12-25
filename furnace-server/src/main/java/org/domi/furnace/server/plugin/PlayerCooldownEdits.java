package org.domi.furnace.server.plugin;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.server.entity.Player;

/** {@link EntityEdit.OnCooldowns}: 서버 플레이어의 아이템 재사용 대기 표 조작(호환 모듈 {@code Player.cooldowns} NMS 보기). 플레이어 주인 스레드에서. */
final class PlayerCooldownEdits {

    private PlayerCooldownEdits() {}

    static Object apply(EntityEdit.OnCooldowns op, Player p) {
        return switch (op.op()) {
            case "span" -> p.cooldownSpan(group(op.group()));
            case "tick" -> p.cooldownTick();
            case "setTick" -> {
                p.cooldownTick(op.ticks());
                yield null;
            }
            case "add" -> {
                p.addCooldown(group(op.group()), op.ticks());
                yield null;
            }
            case "remove" -> {
                p.removeCooldown(group(op.group()));
                yield null;
            }
            case "tickAll" -> {
                p.tickCooldowns();
                yield null;
            }
            case "all" -> {
                yield p.cooldownsSnapshot();
            }
            default -> throw new IllegalArgumentException("unknown cooldown op " + op.op());
        };
    }

    private static String group(String key) {
        if (key == null) throw new IllegalArgumentException("no cooldown group");
        return key;
    }
}
