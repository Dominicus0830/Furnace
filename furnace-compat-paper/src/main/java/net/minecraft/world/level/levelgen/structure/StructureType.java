package net.minecraft.world.level.levelgen.structure;

/**
 * 구조물 종류(Mojang 이름 shim). 전체 껍데기에는 바닐라 상수({@code StructureType.JIGSAW} 등, 코덱을 돌려주는 람다)가 있고 서버 구조물의
 * {@code type()} 도 그 객체다({@link FurnaceStructureType#of}). 껍데기 없는 축소 빌드는 키만 아는 {@link FurnaceStructureType}.
 */
public interface StructureType<S extends Structure> {

    /** 바닐라: 이 종류의 구조물 설정 코덱. */
    com.mojang.serialization.MapCodec<S> codec();

    /** Furnace: 종류 키(minecraft:jigsaw). 레지스트리에 없는(플러그인이 만들고 등록하지 않은) 종류는 null. */
    default String furnaceKey() {
        net.minecraft.core.Registry<StructureType<?>> r = FurnaceStructureType.paperRegistry();
        Object key = r == null ? null : r.getKey(this);
        return key == null ? null : key.toString();
    }
}
