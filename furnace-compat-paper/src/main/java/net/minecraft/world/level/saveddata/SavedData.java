package net.minecraft.world.level.saveddata;

/**
 * 저장 데이터 상위(Mojang 이름 shim). Paper 계층과 같게 {@code RandomSequences}·{@code MapItemSavedData} 의 상위다 — 상위 사슬이 같아야
 * 몸통 복사 생성기가 그 하위 클래스들을 건너뛰지 않는다. 바닐라와 같은 비공개 {@code dirty} 필드와 그것을 켜고 읽는 메서드(손 습격 목록이 부른다)만 갖고,
 * 나머지 멤버(save …)는 생성기가 Paper 몸통으로 합친다.
 */
public abstract class SavedData {

    private boolean dirty;

    public SavedData() {}

    public void setDirty() { setDirty(true); }

    public void setDirty(boolean dirty) { this.dirty = dirty; }

    public boolean isDirty() { return dirty; }

    /** 바닐라 SavedData.Factory: 새로 만들기·읽기·자료 고침 종류(DimensionDataStorage#computeIfAbsent 가 받는다). */
    public record Factory<T extends SavedData>(java.util.function.Supplier<T> constructor,
                                               java.util.function.BiFunction<net.minecraft.nbt.CompoundTag, net.minecraft.core.HolderLookup.Provider, T> deserializer,
                                               net.minecraft.util.datafix.DataFixTypes type) {}
}
