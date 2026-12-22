package org.bukkit.inventory.meta;

import org.bukkit.Location;

/** 자석석 나침반이 가리키는 곳. */
public interface CompassMeta extends ItemMeta {

    boolean hasLodestone();

    Location getLodestone();

    void setLodestone(Location lodestone);

    boolean isLodestoneTracked();

    void setLodestoneTracked(boolean tracked);

    boolean isLodestoneCompass();

    void clearLodestone();

    @Override
    CompassMeta clone();
}
