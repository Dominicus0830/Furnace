package net.minecraft.commands.arguments;

import java.util.function.BiFunction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 명령의 시선 기준점(Mojang 이름 shim): 발(FEET) 또는 눈(EYES). 바닐라처럼 상수마다 위치 변환식을 든다. */
class EntityAnchorArgument {

    /** Furnace 에는 Brigadier 분배기가 없어 이 인자로 문장을 읽는 길이 없다(DimensionArgument 와 같음). */
    @Override
    public Anchor parse(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("EntityAnchorArgument#parse", "Furnace has no Brigadier command dispatcher (commands use the Bukkit dispatcher)");
    }

    public enum Anchor {
        FEET("feet", (pos, entity) -> pos),
        EYES("eyes", (pos, entity) -> new Vec3(pos.x, pos.y + entity.getEyeHeight(), pos.z));

        private final String name;
        private final BiFunction<Vec3, Entity, Vec3> transform;

        Anchor(String name, BiFunction<Vec3, Entity, Vec3> transform) { this.name = name; this.transform = transform; }
    }
}
