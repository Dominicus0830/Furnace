// 바닐라 CopperGolemStatueBlockEntity: 조각상이 된 골렘의 이름을 컴포넌트로 품었다가, 도끼로 깨우면 돌려준다.
package org.domi.furnace.server.block.entity;

import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.CopperGolem;
import org.domi.furnace.server.item.Codecs;

@VanillaPort("net.minecraft.world.level.block.entity.CopperGolemStatueBlockEntity")
public class CopperGolemStatueBlockEntity extends BlockEntity {

    public CopperGolemStatueBlockEntity(Pos pos, int state) { super("minecraft:copper_golem_statue", pos, state); }

    @Override public boolean isValid(int state) { return B.isTag(state, "minecraft:copper_golem_statues"); }

    public void createStatue(CopperGolem golem, BlockLevel level) {
        Map<String, Object> m = new LinkedHashMap<>(components());
        m.put("minecraft:custom_name", golem.hasCustomName() ? Codecs.textValue(golem.getCustomName()) : null);
        setComponents(m);
        setChanged(level);
    }

    /** 저장된 이름을 가진 골렘을 조각상 자리에 만든다(월드에 넣는 일은 부른 쪽). */
    public CopperGolem removeStatue(ChunkLevel level, int blockState) {
        CopperGolem golem = new CopperGolem(level, level.nextEntityId());
        Object name = components().get("minecraft:custom_name");
        if (name != null) golem.setCustomName(Codecs.text(name));
        float yaw = switch (Dir.byName(B.prop("facing").valueName(blockState))) {
            case Dir.NORTH -> 180.0F;
            case Dir.WEST -> 90.0F;
            case Dir.EAST -> 270.0F;
            default -> 0.0F;
        };
        golem.moveTo(pos.x() + 0.5, pos.y(), pos.z() + 0.5, yaw, 0.0F);
        golem.setYHeadRot(yaw);
        golem.setYBodyRot(yaw);
        golem.playSpawnSound();
        return golem;
    }

    @Override public boolean hasUpdatePacket() { return true; }
}
