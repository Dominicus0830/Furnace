// 바닐라 FlyingAnimal: 벌·앵무새 — calculateEntityAnimation 이 날 때는 y 이동도 센다.
package org.domi.furnace.server.entity;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.FlyingAnimal")
public interface FlyingAnimal {
    boolean isFlying();
}
