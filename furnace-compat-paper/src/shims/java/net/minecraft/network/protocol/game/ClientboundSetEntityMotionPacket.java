package net.minecraft.network.protocol.game;

import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.compat.nms.NmsPacket;

/**
 * 엔티티 속도(Mojang 이름, H7c). 1.21.9 부터 바닐라는 벡터를 그대로 담고 보낼 때 LpVec3 로 줄인다.
 * 바닐라의 {@code (Entity)} 생성자는 네트워크 엔티티 id 를 내보내지 않아 두지 않았다.
 */
class ClientboundSetEntityMotionPacket implements NmsPacket {

    private final int id;
    private final Vec3 movement;

    public ClientboundSetEntityMotionPacket(int id, Vec3 movement) {
        this.id = id;
        this.movement = movement;
    }

    public int getId() { return id; }

    public Vec3 getMovement() { return movement; }

    @Override
    public ClientboundPacket toFurnace() {
        return new org.domi.furnace.api.packet.clientbound.ClientboundSetEntityMotionPacket(id, movement.x, movement.y, movement.z);
    }
}
