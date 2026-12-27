package net.minecraft.server.level;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;

/**
 * 플레이어의 게임 모드·블록 부수기({@code ServerPlayer#gameMode}, NMS shim 3번 묶음 — VeinMiner·squaremap). 서버 상태를 따로 들지 않는 보기다:
 * 게임 모드는 그 순간 플레이어의 것을 읽고, 블록 부수기는 서버의 같은 길로 보낸다. 부수는 중인 칸·진행도 같은 Paper 의 내부 필드는 두지 않는다.
 */
class ServerPlayerGameMode {

    /** 바닐라: 이 게임 모드의 플레이어. */
    protected final ServerPlayer player;

    /**
     * Paper: 블록 부수기 이벤트 동안 그 플레이어에게 가는 블록 엔티티 패킷을 붙잡았는가. 이 서버는 붙잡지 않고 이벤트가 끝난 뒤 스스로 다시 보내므로
     * 부수기 이벤트 안에서도 거짓이다(플러그인이 쓴 값은 들고 있는다).
     */
    public boolean captureSentBlockEntities;
    public boolean capturedBlockEntity;

    public ServerPlayerGameMode(ServerPlayer player) { this.player = java.util.Objects.requireNonNull(player, "player"); }

    /** 호환 모듈 전용: 이 게임 모드의 플레이어. */
    public ServerPlayer compatPlayer() { return player; }

    /** 바닐라: 지금 게임 모드. */
    public GameType getGameModeForPlayer() { return GameType.valueOf(player.getBukkitEntity().getGameMode().name()); }

    /** 바닐라: 바로 앞 게임 모드(바꾼 적이 없으면 null — 서버 플레이어의 것, 저장·접속 사이에도 이어진다). */
    public GameType getPreviousGameModeForPlayer() {
        return ((org.bukkit.craftbukkit.entity.CraftPlayer) player.getBukkitEntity()).furnaceHandle().previousGameMode().map(m -> GameType.valueOf(m.name())).orElse(null);
    }

    /**
     * Paper changeGameModeForPlayer(모드, 까닭, 취소 문구): 이벤트를 거쳐 모드·능력을 바꾸고 탭 목록에 알린다(게임 이벤트 패킷·탈것·카메라는
     * {@code ServerPlayer#setGameMode} 의 몫). 이미 그 모드면 null, 취소되면 취소된 이벤트. 아무 스레드.
     */
    public org.bukkit.event.player.PlayerGameModeChangeEvent changeGameModeForPlayer(GameType gameMode,
            org.bukkit.event.player.PlayerGameModeChangeEvent.Cause cause, net.kyori.adventure.text.Component cancelMessage) {
        return org.domi.furnace.compat.nms.NmsGameModes.change(player, gameMode, cause, cancelMessage, false);
    }

    /** 바닐라: 서바이벌·모험이면 참. */
    public boolean isSurvival() { return getGameModeForPlayer().isSurvival(); }

    /** 바닐라: 크리에이티브면 참. */
    public boolean isCreative() { return getGameModeForPlayer().isCreative(); }

    /**
     * 바닐라 {@code destroyBlock(pos)}(Paper 는 블록 부수기 이벤트를 더한다): 그 플레이어가 손으로 부순 것과 같다 — 이벤트를 취소하면 안 부순다, 드롭·경험치·
     * 도구 닳기·허기. 다른 region 의 칸은 그 region 으로 넘기고 true 를 준다(결정 D3-1, {@link org.domi.furnace.compat.nms.NmsBreaking}).
     * 로드되지 않은 칸은 IllegalStateException(Paper 는 그 자리에서 불러온다).
     */
    public boolean destroyBlock(BlockPos pos) { return org.domi.furnace.compat.nms.NmsBreaking.destroyBlock(player, pos); }

    /** 바닐라 {@code useItemOn}: 그 플레이어가 손에 든 것으로 그 블록을 우클릭한 것({@link org.domi.furnace.compat.nms.NmsInteract}). */
    public net.minecraft.world.InteractionResult useItemOn(ServerPlayer player, net.minecraft.world.level.Level world, net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hitResult) {
        return org.domi.furnace.compat.nms.NmsInteract.useItemOn(player, world, stack, hand, hitResult);
    }

    /** 바닐라 {@code setLevel}: 게임 모드가 일하는 레벨 — 플레이어가 있는 레벨이다(다른 레벨로는 플레이어를 옮겨야 한다). */
    public void setLevel(ServerLevel level) {
        if (level != player.serverLevel()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayerGameMode#setLevel", "the player is in another world - move the player with teleportTo");
        }
    }
}
