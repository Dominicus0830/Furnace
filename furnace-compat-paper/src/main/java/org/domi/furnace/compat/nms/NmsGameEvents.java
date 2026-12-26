package org.domi.furnace.compat.nms;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** NMS 게임 이벤트(진동) → 서버(2026-12-22). 주크박스 멈춤·독서대 책 꺼내기 같은 Paper 몸통이 {@code LevelAccessor.gameEvent} 로 여기에 온다. */
public final class NmsGameEvents {
    private NmsGameEvents() {}

    public static void post(ServerLevel level, GameEvent event, Vec3 pos, Entity source, BlockState state) {
        String what = "ServerLevel#gameEvent";
        var key = NmsGameEventRegistry.events().getResourceKey(event);
        String name = key.orElseThrow(() -> new UnsupportedNmsCall(what, "the game event has no registry key")).location().toString();
        var world = level.getWorld().furnaceHandle();
        var from = source == null ? null : source.furnaceHandleOrNull();   // 월드 밖 객체는 서버가 모르는 원인 — 원인 없이 보낸다
        int id = state == null ? -1 : state.furnaceStateId();
        NmsOwner.call(world, (int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z), what, () -> {
            NmsChunks.bridge().gameEventNow(world, name, pos.x, pos.y, pos.z, from, id);
            return null;
        });
    }
}
