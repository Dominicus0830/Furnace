package org.domi.furnace.compat.nms;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.bukkit.GameMode;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent.Cause;
import org.domi.furnace.api.internal.Internals;

/**
 * 게임 모드 바꾸기(Paper {@code ServerPlayer#setGameMode(mode, cause, message)} 와 {@code ServerPlayerGameMode#changeGameModeForPlayer})와
 * {@code ServerPlayerGameMode} 의 필드. 값은 서버 플레이어의 것이다(이름 필드 표).
 */
public final class NmsGameModes {

    private NmsGameModes() {}

    /** 지금 부르고 있는 바꾸기: 부른 쪽의 취소 문구를 이벤트에 싣고, 처리기들이 본 이벤트 객체를 돌려주기 위해서다. */
    private static final class Call {
        final GameMode mode;
        final Cause cause;
        final Component message;
        volatile PlayerGameModeChangeEvent event;

        Call(GameMode mode, Cause cause, Component message) {
            this.mode = mode;
            this.cause = cause;
            this.message = message;
        }
    }

    private static final ConcurrentHashMap<UUID, Call> CALLS = new ConcurrentHashMap<>();

    /** 서버 이벤트를 Bukkit 이벤트로 옮길 때: 플러그인이 NMS 로 부른 것이면 그 문구로 만들고 기억한다. */
    public static PlayerGameModeChangeEvent event(org.bukkit.entity.Player player, GameMode mode, Cause cause) {
        Call c = CALLS.get(player.getUniqueId());
        if (c != null && c.mode == mode && c.cause == cause) return c.event = new PlayerGameModeChangeEvent(player, mode, cause, c.message);
        boolean command = cause == Cause.COMMAND || cause == Cause.DEFAULT_GAMEMODE;
        return new PlayerGameModeChangeEvent(player, mode, cause, command ? Component.empty() : null);   // Paper: 명령만 빈 문구에서 시작한다
    }

    /** 바꾸고 이벤트를 돌려준다(취소됐으면 취소된 이벤트, 이미 그 모드면 null). whole 이면 {@code ServerPlayer#setGameMode} 의 나머지까지. */
    public static PlayerGameModeChangeEvent change(ServerPlayer player, GameType mode, Cause cause, Component message, boolean whole) {
        if (player.furnaceDetached()) {
            if (java.util.Objects.requireNonNull(mode, "mode") == GameType.DEFAULT_MODE) return null;
            throw new UnsupportedNmsCall("ServerPlayer#setGameMode", "a player that is not in a world has no connection to send"
                    + " the game mode to (Paper throws NullPointerException after the change event)");
        }
        var bukkit = player.getBukkitEntity();
        Call call = new Call(GameMode.valueOf(mode.name()), java.util.Objects.requireNonNull(cause, "cause"), message);
        Call outer = CALLS.put(bukkit.getUniqueId(), call);
        Boolean changed;
        try {
            changed = Internals.get().changeGameMode(bukkit.furnaceHandle(), org.domi.furnace.api.entity.GameMode.valueOf(mode.name()),
                    org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause.valueOf(cause.name()), whole);
        } finally {
            if (outer == null) CALLS.remove(bukkit.getUniqueId(), call);
            else CALLS.replace(bukkit.getUniqueId(), call, outer);
        }
        if (changed == null) return null;
        // 듣는 플러그인이 없으면 이벤트가 만들어지지 않는다. Furnace 이벤트 쪽에서 취소했으면 그 결과를 싣는다
        PlayerGameModeChangeEvent e = call.event != null ? call.event : new PlayerGameModeChangeEvent(bukkit, call.mode, cause, message);
        e.setCancelled(!changed);
        return e;
    }

    // ------------------------------------------------------------------ ServerPlayerGameMode 의 필드

    private static Object get(ServerPlayerGameMode self, String field) { return NmsEntityFields.named(self.compatPlayer(), "ServerPlayerGameMode#" + field); }

    private static void set(ServerPlayerGameMode self, String field, Object value) {
        NmsEntityFields.setNamed(self.compatPlayer(), "ServerPlayerGameMode#" + field, value);
    }

    private static GameType mode(ServerPlayerGameMode self, String field) {
        return get(self, field) instanceof String s ? GameType.valueOf(s) : null;
    }

    private static BlockPos pos(ServerPlayerGameMode self, String field) {
        var p = (org.domi.furnace.api.world.BlockPos) get(self, field);
        return new BlockPos(p.x(), p.y(), p.z());
    }

    private static org.domi.furnace.api.world.BlockPos pos(BlockPos p) { return new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()); }

    public static GameType gameModeForPlayer(ServerPlayerGameMode self) { return mode(self, "gameModeForPlayer"); }

    public static void gameModeForPlayer(ServerPlayerGameMode self, GameType v) { set(self, "gameModeForPlayer", v.name()); }

    public static GameType previousGameModeForPlayer(ServerPlayerGameMode self) { return mode(self, "previousGameModeForPlayer"); }

    public static void previousGameModeForPlayer(ServerPlayerGameMode self, GameType v) { set(self, "previousGameModeForPlayer", v == null ? null : v.name()); }

    public static boolean isDestroyingBlock(ServerPlayerGameMode self) { return (Boolean) get(self, "isDestroyingBlock"); }

    public static void isDestroyingBlock(ServerPlayerGameMode self, boolean v) { set(self, "isDestroyingBlock", v); }

    public static int destroyProgressStart(ServerPlayerGameMode self) { return (Integer) get(self, "destroyProgressStart"); }

    public static void destroyProgressStart(ServerPlayerGameMode self, int v) { set(self, "destroyProgressStart", v); }

    public static BlockPos destroyPos(ServerPlayerGameMode self) { return pos(self, "destroyPos"); }

    public static void destroyPos(ServerPlayerGameMode self, BlockPos v) { set(self, "destroyPos", pos(v)); }

    public static int gameTicks(ServerPlayerGameMode self) { return (Integer) get(self, "gameTicks"); }

    public static void gameTicks(ServerPlayerGameMode self, int v) { set(self, "gameTicks", v); }

    public static boolean hasDelayedDestroy(ServerPlayerGameMode self) { return (Boolean) get(self, "hasDelayedDestroy"); }

    public static void hasDelayedDestroy(ServerPlayerGameMode self, boolean v) { set(self, "hasDelayedDestroy", v); }

    public static BlockPos delayedDestroyPos(ServerPlayerGameMode self) { return pos(self, "delayedDestroyPos"); }

    public static void delayedDestroyPos(ServerPlayerGameMode self, BlockPos v) { set(self, "delayedDestroyPos", pos(v)); }

    public static int delayedTickStart(ServerPlayerGameMode self) { return (Integer) get(self, "delayedTickStart"); }

    public static void delayedTickStart(ServerPlayerGameMode self, int v) { set(self, "delayedTickStart", v); }

    public static int lastSentState(ServerPlayerGameMode self) { return (Integer) get(self, "lastSentState"); }

    public static void lastSentState(ServerPlayerGameMode self, int v) { set(self, "lastSentState", v); }
}
