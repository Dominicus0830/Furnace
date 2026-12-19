package net.minecraft.commands.arguments;

import java.util.function.BiFunction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 명령의 시선 기준점(Mojang 이름 shim): 발(FEET) 또는 눈(EYES). 바닐라처럼 상수마다 위치 변환식을 든다. */
class EntityAnchorArgument {

    /** 바닐라 parse: 따옴표 없는 낱말 하나를 이름으로 찾고, 없으면 자리를 처음으로 되돌려 ERROR_INVALID(Paper 정적 상수 — 손 조각 컴파일 때는 이름으로 읽는다). */
    @Override
    public Anchor parse(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        int start = reader.getCursor();
        String name = reader.readUnquotedString();
        Anchor anchor = Anchor.getByName(name);
        if (anchor == null) {
            reader.setCursor(start);
            throw invalid().createWithContext(reader, name);
        }
        return anchor;
    }

    private static com.mojang.brigadier.exceptions.DynamicCommandExceptionType invalid() {
        try {
            if (EntityAnchorArgument.class.getDeclaredField("ERROR_INVALID").get(null) instanceof com.mojang.brigadier.exceptions.DynamicCommandExceptionType t) return t;
        } catch (ReflectiveOperationException e) {
            // 껍데기 없는 빌드: 같은 번역 키
        }
        return new com.mojang.brigadier.exceptions.DynamicCommandExceptionType(n -> net.minecraft.network.chat.Component.translatable("argument.anchor.invalid", n));
    }

    public enum Anchor {
        FEET("feet", (pos, entity) -> pos),
        EYES("eyes", (pos, entity) -> new Vec3(pos.x, pos.y + entity.getEyeHeight(), pos.z));

        private final String name;
        private final BiFunction<Vec3, Entity, Vec3> transform;

        Anchor(String name, BiFunction<Vec3, Entity, Vec3> transform) { this.name = name; this.transform = transform; }

        /** 바닐라 getByName: 이름이 같은 상수, 없으면 null. */
        public static Anchor getByName(String id) {
            for (Anchor a : values()) if (a.name.equals(id)) return a;
            return null;
        }
    }
}
