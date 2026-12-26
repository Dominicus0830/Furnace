package net.minecraft.world.level.saveddata;

/**
 * 저장 데이터 상위(Mojang 이름 shim). Paper 계층과 같게 {@code RandomSequences}·{@code MapItemSavedData} 의 상위다 — 상위 사슬이 같아야
 * 몸통 복사 생성기가 그 하위 클래스들을 건너뛰지 않는다. 바닐라와 같은 비공개 {@code dirty} 필드와 그것을 켜고 읽는 메서드(손 습격 목록이 부른다)만 갖고,
 * 나머지 멤버(save …)는 생성기가 Paper 몸통으로 합친다.
 */
public abstract class SavedData {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(SavedData.class);

    private boolean dirty;

    public SavedData() {}

    public void setDirty() { setDirty(true); }

    public void setDirty(boolean dirty) { this.dirty = dirty; }

    public boolean isDirty() { return dirty; }

    public abstract net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag nbt);

    /** 바닐라 save(File): 바뀐 것만 "data" 묶음과 데이터 판을 적어 쓴다(못 쓰면 로그만). */
    public void save(java.io.File file) {
        if (!isDirty()) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.put("data", save(new net.minecraft.nbt.CompoundTag()));
        tag.putInt("DataVersion", net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        try {
            net.minecraft.nbt.NbtIo.writeCompressed(tag, file);
        } catch (java.io.IOException e) {
            LOGGER.error("Could not save data {}", this, e);
        }
        setDirty(false);
    }
}
