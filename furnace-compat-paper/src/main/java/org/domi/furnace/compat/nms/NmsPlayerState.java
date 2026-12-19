package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.domi.furnace.api.entity.Player;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄): 접속한 플레이어의 서버 상태를 Paper {@code ServerPlayer} 필드 모양으로 보여 준다.
 * 플레이어 값은 서버가 잠그거나 사본으로 들고 있어 아무 스레드에서 읽어도 된다.
 */
public final class NmsPlayerState {

    private NmsPlayerState() {}

    private static Player f(ServerPlayer self) { return self.getBukkitEntity().furnaceHandle(); }

    /** {@code ServerPlayer.weather}: 그 플레이어만의 날씨(없으면 null — 월드 날씨를 따른다). */
    public static org.bukkit.WeatherType weather(ServerPlayer self) {
        var w = f(self).playerWeather();
        return w == null ? null : org.bukkit.WeatherType.valueOf(w.name());
    }

    /** {@code ServerPlayer.respawnDimension}: 리스폰 지점의 차원(지점이 없으면 바닐라처럼 오버월드). */
    public static ResourceKey<Level> respawnDimension(ServerPlayer self) {
        var p = f(self).respawnPoint();
        return p == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(p.dimension()));
    }

    /** {@code ServerPlayer.respawnPosition}: 리스폰 지점 칸(없으면 null). */
    public static BlockPos respawnPosition(ServerPlayer self) {
        var p = f(self).respawnPoint();
        return p == null ? null : new BlockPos(p.x(), p.y(), p.z());
    }

    /** {@code ServerPlayer.respawnAngle}: 리스폰 지점의 시선 요(없으면 0). */
    public static float respawnAngle(ServerPlayer self) {
        var p = f(self).respawnPoint();
        return p == null ? 0.0F : p.angle();
    }

    /** {@code ServerPlayer.respawnForced}: 침대·정박기 없이도 되살아나는 강제 지점인가(없으면 거짓). */
    public static boolean respawnForced(ServerPlayer self) {
        var p = f(self).respawnPoint();
        return p != null && p.forced();
    }

    /**
     * {@code ServerPlayer.isRealPlayer}: Moonrise 는 실제 접속(연결이 있는) 플레이어에게만 참을 준다. Furnace 서버의 플레이어는 모두 접속 연결이 있는
     * 실제 플레이어다(연결 없는 가짜 플레이어를 서버가 만들지 않는다).
     */
    public static boolean isRealPlayer(ServerPlayer self) { return true; }
}
