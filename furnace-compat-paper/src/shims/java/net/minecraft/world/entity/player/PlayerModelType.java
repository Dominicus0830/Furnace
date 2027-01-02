package net.minecraft.world.entity.player;

/** 플레이어 모델 모양 shim(1.21.9). 상수와 인자는 명세가 정한다. {@code CODEC}·{@code STREAM_CODEC} 은 두지 않았다. */
enum PlayerModelType {

    private final String id;
    private final String legacyServicesId;

    PlayerModelType(String id, String legacyServicesId) {
        this.id = id;
        this.legacyServicesId = legacyServicesId;
    }

    /** 스킨 서버가 쓰는 옛 이름으로. 모르면 넓은 팔. */
    public static PlayerModelType byLegacyServicesName(String name) {
        for (PlayerModelType t : values()) if (t.legacyServicesId.equals(name)) return t;
        return WIDE;
    }

    @Override
    public String getSerializedName() { return id; }
}
