package org.domi.furnace.compat.nms;

/** 필드 리다이렉트 대상(level-chunk.spec 의 {@code =>} 줄): 레벨 shim 의 Paper 인스턴스 필드를 서버 월드의 값으로 보여 준다. */
public final class NmsLevelFields {

    private NmsLevelFields() {}

    /** Paper Level#levelData: 서버 월드에서는 {@code serverLevelData} 와 같은 객체다(ServerLevel 생성자가 둘에 같은 것을 넣는다). */
    public static net.minecraft.world.level.storage.WritableLevelData levelData(net.minecraft.world.level.Level self) {
        return ((net.minecraft.server.level.ServerLevel) self).serverLevelData;
    }

    /** Paper Level#pvpMode(CraftWorld#getPVP 가 읽는 칸): 서버 월드의 pvp 값. 아무 스레드. */
    public static boolean pvpMode(net.minecraft.world.level.Level self) { return self.getWorld().furnaceHandle().isPvp(); }

    /** Paper Level#pvpMode 쓰기(CraftWorld#setPVP 와 같다): 서버 월드의 pvp 를 바꾼다(저장되지 않는다). 아무 스레드. */
    public static void pvpMode(net.minecraft.world.level.Level self, boolean on) { self.getWorld().furnaceHandle().setPvp(on); }

    /** {@code Level.rainLevel}: 서버 날씨 시계의 비 세기(보간 전). */
    public static float rainLevel(net.minecraft.world.level.Level self) { return self.getWorld().furnaceHandle().rainStrength(); }

    /** {@code Level.thunderLevel}: 서버 날씨 시계의 천둥 세기(보간 전, 비 세기를 곱하지 않은 값). */
    public static float thunderLevel(net.minecraft.world.level.Level self) { return self.getWorld().furnaceHandle().thunderStrength(); }
}
