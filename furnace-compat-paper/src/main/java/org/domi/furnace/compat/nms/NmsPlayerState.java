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

    /** {@code ServerPlayer.listName}: 탭 목록 표시 이름(정하지 않았으면 null). */
    public static net.minecraft.network.chat.Component listName(ServerPlayer self) { return self.getTabListDisplayName(); }

    /** {@code ServerPlayer.listName} 쓰기(Paper 는 필드 대입뿐 — 탭 갱신 패킷은 setPlayerListName 이 따로 낸다): 서버의 탭 표시 이름을 바꾸고 이 플레이어를 보는 접속자의 탭에 갱신 패킷이 간다. */
    public static void listName(ServerPlayer self, net.minecraft.network.chat.Component value) {
        f(self).listName(value == null ? null : net.minecraft.network.chat.Component.furnace(value));
    }

    /** {@code ChunkTrackingView.EMPTY}(인터페이스 상수라 껍데기에서 찾는다). 껍데기 없는 얇은 세계에는 상수도 이 칸을 읽을 몸통도 없어 null. */
    public static net.minecraft.server.level.ChunkTrackingView emptyTrackingView() {
        try {
            return (net.minecraft.server.level.ChunkTrackingView) net.minecraft.server.level.ChunkTrackingView.class.getField("EMPTY").get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** {@code ServerPlayer.pluginRainPosition}: 그 플레이어만의 날씨 비 세기(지금). */
    public static float pluginRainPosition(ServerPlayer self) { return f(self).pluginRainPositions()[0]; }

    /** {@code ServerPlayer.pluginRainPositionPrevious}: 직전 틱 값. */
    public static float pluginRainPositionPrevious(ServerPlayer self) { return f(self).pluginRainPositions()[1]; }

    public static void pluginRainPosition(ServerPlayer self, float value) { NmsEntityFields.setNamed(self, "ServerPlayer#pluginRainPosition", value); }

    public static void pluginRainPositionPrevious(ServerPlayer self, float value) { NmsEntityFields.setNamed(self, "ServerPlayer#pluginRainPositionPrevious", value); }

    /** {@code Player#getShoulderEntityLeft()}: 왼 어깨 몹의 NBT(비었으면 빈 태그). */
    public static net.minecraft.nbt.CompoundTag shoulderEntityLeft(net.minecraft.world.entity.player.Player self) { return shoulder(self, true); }

    public static void shoulderEntityLeft(net.minecraft.world.entity.player.Player self, net.minecraft.nbt.CompoundTag tag) { shoulder(self, true, tag); }

    /** {@code Player#getShoulderEntityRight()}: 오른 어깨 몹의 NBT(비었으면 빈 태그). */
    public static net.minecraft.nbt.CompoundTag shoulderEntityRight(net.minecraft.world.entity.player.Player self) { return shoulder(self, false); }

    public static void shoulderEntityRight(net.minecraft.world.entity.player.Player self, net.minecraft.nbt.CompoundTag tag) { shoulder(self, false, tag); }

    private static net.minecraft.network.syncher.EntityDataAccessor<net.minecraft.nbt.CompoundTag> shoulderSlot(boolean left) {
        return NmsEntityData.accessor(net.minecraft.world.entity.player.Player.class, left ? "DATA_SHOULDER_LEFT" : "DATA_SHOULDER_RIGHT");
    }

    /** 접속한 플레이어는 서버의 지금 값, 월드 밖 플레이어(플러그인 NPC)는 제 칸. */
    private static net.minecraft.nbt.CompoundTag shoulder(net.minecraft.world.entity.player.Player self, boolean left) {
        if (self.furnaceOutsideWorld()) return self.getEntityData().get(shoulderSlot(left));
        return net.minecraft.nbt.CompoundTag.fromFurnace(((org.domi.furnace.api.entity.Player) self.getBukkitEntity().furnaceHandle()).shoulderEntity(left));
    }

    private static void shoulder(net.minecraft.world.entity.player.Player self, boolean left, net.minecraft.nbt.CompoundTag tag) {
        NmsEntityOwner.write(self, "Player#setShoulderEntity");
        if (self.furnaceOutsideWorld()) self.getEntityData().set(shoulderSlot(left), tag);
        else ((org.domi.furnace.api.entity.Player) self.getBukkitEntity().furnaceHandle()).setShoulderEntity(left, tag.furnace());
    }
}
