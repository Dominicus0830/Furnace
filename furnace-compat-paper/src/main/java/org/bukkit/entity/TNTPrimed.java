package org.bukkit.entity;

import org.bukkit.Location;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 TNTPrimed. */
public interface TNTPrimed extends Explosive {

    public void setFuseTicks(int fuseTicks);

    public int getFuseTicks();

    @Nullable
    public Entity getSource();

    public void setSource(@Nullable Entity source);





    /**
     * 이 TNT 가 만들어진 자리.
     * @deprecated {@link Entity#getOrigin()} 로 바뀌었다.
     */
    @Deprecated
    default org.bukkit.Location getSourceLoc() {
        return this.getOrigin();
    }
}
