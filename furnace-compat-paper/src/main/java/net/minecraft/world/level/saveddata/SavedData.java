package net.minecraft.world.level.saveddata;

/**
 * 저장 데이터 상위(Mojang 이름 shim). Paper 계층과 같게 {@code RandomSequences}·{@code MapItemSavedData} 의 상위다 — 상위 사슬이 같아야
 * 몸통 복사 생성기가 그 하위 클래스들을 건너뛰지 않는다. 바닐라와 같은 비공개 {@code dirty} 필드만 갖고, 나머지 멤버(setDirty·isDirty·save …)는
 * 생성기가 Paper 몸통으로 합친다.
 */
public abstract class SavedData {

    private boolean dirty;

    public SavedData() {}
}
