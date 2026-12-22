package org.domi.furnace.compat.nms;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.warden.WardenSpawnTracker;

/** 바닐라 {@code ServerPlayer.wardenSpawnTracker}(2026-12-22): 필드 셋이 그 플레이어의 서버 값에 묶인 보기 — 계산은 Paper 몸통이 한다. */
public final class NmsLinkedWardenTracker extends WardenSpawnTracker implements NmsBoundView {

    private final ServerPlayer player;

    private NmsLinkedWardenTracker(ServerPlayer player) {
        super(0, 0, 0);
        this.player = player;
    }

    /** 필드 읽기: 플레이어마다 같은 보기. */
    public static WardenSpawnTracker of(ServerPlayer self) {
        return (WardenSpawnTracker) self.furnacePaperValue("ServerPlayer#wardenSpawnTracker", () -> new NmsLinkedWardenTracker(self));
    }

    @Override
    public boolean furnaceBound() { return player != null; }

    @Override
    public Object furnaceBoundField(String key) { return NmsEntityFields.named(player, key); }

    @Override
    public void furnaceSetBoundField(String key, Object value) { NmsEntityFields.setNamed(player, key, value); }
}
