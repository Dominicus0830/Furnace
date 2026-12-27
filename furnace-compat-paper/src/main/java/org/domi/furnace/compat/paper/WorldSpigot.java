package org.domi.furnace.compat.paper;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LightningStrike;

/** {@code World#spigot()}: 소리 없는 번개. CraftWorld 안의 이름 없는 클래스로 두면 번호($1)가 Paper 의 다른 클래스와 겹쳐 밖에 둔다. */
public final class WorldSpigot extends World.Spigot {

    private final World world;

    public WorldSpigot(World world) { this.world = world; }

    @Override
    public LightningStrike strikeLightning(Location loc, boolean isSilent) { return silent(world.strikeLightning(loc), isSilent); }

    @Override
    public LightningStrike strikeLightningEffect(Location loc, boolean isSilent) { return silent(world.strikeLightningEffect(loc), isSilent); }

    private static LightningStrike silent(LightningStrike strike, boolean isSilent) {
        if (isSilent && strike != null) strike.setSilent(true);
        return strike;
    }
}
