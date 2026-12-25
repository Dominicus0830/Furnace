package com.destroystokyo.paper.inventory.meta;

import org.bukkit.inventory.meta.ItemMeta;

/** Paper API: 갑옷 거치대 아이템의 메타(놓을 거치대의 상태). */
public interface ArmorStandMeta extends ItemMeta {

    boolean isInvisible();

    boolean hasNoBasePlate();

    boolean shouldShowArms();

    boolean isSmall();

    boolean isMarker();

    void setInvisible(boolean invisible);

    void setNoBasePlate(boolean noBasePlate);

    void setShowArms(boolean showArms);

    void setSmall(boolean small);

    void setMarker(boolean marker);
}
