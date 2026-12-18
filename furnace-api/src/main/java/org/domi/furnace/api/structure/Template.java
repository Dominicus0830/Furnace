// 구조물 템플릿 손잡이(Bukkit Structure 의 몸) — Structures 의 떼어 낸 템플릿 메서드가 만들고 받는다.
// 바닐라 StructureTemplate 처럼 고쳐 쓰는 객체다: 저장소에 넣은 템플릿을 fillTemplateNow 로 채우면 저장소·구조물 블록·/place template 가 보는 것도 바뀐다.
// 손잡이는 매번 새로 만들어질 수 있다 — 같은 템플릿인지는 sameTemplate 으로 본다.
package org.domi.furnace.api.structure;

import java.util.List;
import java.util.function.Function;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;

public interface Template {

    int sizeX();

    int sizeY();

    int sizeZ();

    int paletteCount();

    /** 팔레트 palette 의 블록(템플릿 안 좌표, 저장 순서). 범위 밖이면 IndexOutOfBoundsException. */
    List<TemplateBlock> blocks(int palette);

    /** 팔레트 palette 의 블록 수. 범위 밖이면 IndexOutOfBoundsException. */
    int blockCount(int palette);

    /** 템플릿에 든 엔티티(저장 순서). */
    List<TemplateEntity> entities();

    int entityCount();

    /** 바닐라 구조물 NBT(구조물 블록이 저장하는 모양, DataVersion 과 비어 있지 않은 BukkitValues 포함). */
    NbtCompound toNbt();

    /** 템플릿의 플러그인 영속 데이터(Paper 의 BukkitValues)를 잠근 채 op 로 읽고 고친다. 컨테이너를 op 밖으로 들고 나가지 않는다. */
    <T> T persistentData(Function<PersistentDataContainer, T> op);

    /** 두 손잡이가 같은 템플릿 객체를 가리키는가. */
    boolean sameTemplate(Template other);
}
