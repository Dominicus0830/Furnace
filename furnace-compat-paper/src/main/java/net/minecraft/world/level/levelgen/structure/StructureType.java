package net.minecraft.world.level.levelgen.structure;

/**
 * 구조물 종류(Mojang 이름 shim). 바닐라는 종류마다 코덱을 가진 인터페이스지만, 여기서는 종류 키만 안다
 * (구조물 생성은 서버가 한다 — {@link Structure#generate}). 인스턴스는 키마다 하나({@link FurnaceStructureType}).
 */
public interface StructureType<S extends Structure> {

    /** Furnace: 종류 키(minecraft:jigsaw). */
    String furnaceKey();
}
