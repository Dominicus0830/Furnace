// 드래곤 전투 보스바(Paper CraftDragonBattle#getBossBar 의 CraftBossBar(dragonEvent))의 Bukkit 모습 — 읽고 쓰기가 모두 그 전투 막대에 닿는다.
package org.domi.furnace.compat.paper;

import org.domi.furnace.api.bossbar.LiveBossBar;

public final class DragonFightBossBar extends LiveBossBarView {

    private final org.bukkit.craftbukkit.boss.CraftDragonBattle battle;

    public DragonFightBossBar(org.bukkit.craftbukkit.boss.CraftDragonBattle battle) { this.battle = battle; }

    @Override
    protected <T> T read(java.util.function.Function<LiveBossBar, T> op) {
        return battle.readFight(a -> op.apply(a.bossBar()), null);
    }

    @Override
    protected void write(java.util.function.Consumer<LiveBossBar> op, String what) { battle.writeFight(a -> op.accept(a.bossBar()), what); }
}
