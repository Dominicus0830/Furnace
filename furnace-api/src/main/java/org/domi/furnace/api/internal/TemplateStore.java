// 구조물 템플릿 저장소 다리(2026-12-22). 호환 계층의 NMS StructureTemplateManager 가 서버 저장소를 자기 structureRepository 로 보는 길이다(불안정한 내부 다리).
package org.domi.furnace.api.internal;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.structure.Template;

/**
 * 월드 폴더 하나의 템플릿 저장소(바닐라 {@code StructureTemplateManager.structureRepository} — 없음도 기억한다). 이름은 {@code 이름공간:경로}, 아무 스레드에서나 부른다.
 * 여기 메서드는 {@link #outside} 로 건 쪽을 부르지 않는다(그쪽이 안에서 다시 부른다).
 */
public interface TemplateStore {

    /** 저장소 항목. template 이 null 이면 "없음"을 기억한 이름이다. */
    record Entry(Template template) {}

    /** 저장소 항목, 모르는 이름이면 null(파일은 읽지 않는다). */
    Entry entry(String id);

    /** 저장소에 있는 이름(없음을 기억한 것도). 그때의 사본. */
    Set<String> names();

    /** 항목을 둔다(template 이 null 이면 "없음"). 앞 항목, 없었으면 null. */
    Entry put(String id, Template template);

    /** 모르는 이름일 때만 둔다. 이미 있던 항목, 없었으면 null. */
    Entry putIfAbsent(String id, Template template);

    /** 항목을 뺀다(파일은 그대로). 앞 항목, 없었으면 null. */
    Entry remove(String id);

    /** 저장소를 거치지 않고 월드 generated → 데이터 팩 → 내장 순으로 읽는다(바닐라 tryLoad). */
    Optional<Template> read(String id);

    /** 읽을 수 있는 이름(바닐라 listTemplates: 월드 generated 와 켜진 데이터 팩). */
    List<String> list();

    /** 월드 폴더의 generated 폴더(없을 수도 있다). */
    Path generatedFolder();

    /** 바닐라 {@code StructureTemplate.author}(파일에는 없다). */
    String author(Template template);

    void author(Template template, String author);

    /** 템플릿 내용의 번호 — 크기·블록·엔티티를 갈아 끼우거나 작성자·영속 데이터가 바뀌면 달라진다. */
    long version(Template template);

    /** 템플릿 객체를 그대로 두고 내용(크기·팔레트·엔티티·영속 데이터)만 구조물 NBT 의 것으로 바꾼다. */
    void rewrite(Template template, NbtCompound nbt);

    /**
     * 저장소의 템플릿을 밖에서 고치는 쪽을 건다(하나). 서버는 저장소를 읽기 직전에 그 이름으로 부른다(모두 읽을 때는 null) — 부름을 받으면 바뀐 내용을
     * {@link #rewrite} 로 넣는다. 부르는 스레드는 정해져 있지 않다(구조물 생성 스레드 포함).
     */
    void outside(Consumer<String> settle);
}
