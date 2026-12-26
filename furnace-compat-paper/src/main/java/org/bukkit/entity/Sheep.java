// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

import org.bukkit.material.Colorable;

/** Paper 1.21.1 Sheep 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Sheep extends Animals, org.bukkit.material.Colorable, Shearable, io.papermc.paper.entity.Shearable {

    /**
     * @return Whether the sheep is sheared.
     */
    public boolean isSheared();

    /**
     * @param flag Whether to shear the sheep
     */
    public void setSheared(boolean flag);
}
