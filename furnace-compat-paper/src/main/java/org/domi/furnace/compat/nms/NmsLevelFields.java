package org.domi.furnace.compat.nms;

/** 필드 리다이렉트 대상(level-chunk.spec 의 {@code =>} 줄): 레벨 shim 의 Paper 인스턴스 필드를 서버 월드의 값으로 보여 준다. */
public final class NmsLevelFields {

    private NmsLevelFields() {}

    /** Paper Level#levelData: 서버 월드에서는 {@code serverLevelData} 와 같은 객체다(ServerLevel 생성자가 둘에 같은 것을 넣는다). */
    public static net.minecraft.world.level.storage.WritableLevelData levelData(net.minecraft.world.level.Level self) {
        return ((net.minecraft.server.level.ServerLevel) self).serverLevelData;
    }
}
