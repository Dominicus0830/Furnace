package org.domi.furnace.compat.nms;

import java.lang.ref.WeakReference;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.MinecartCommandBlock;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCommandBlock;

/**
 * 바닐라 {@code MinecartCommandBlock.getCommandBlock()}(2026-12-21): 수레마다 같은 객체. 필드 일곱 칸({@link NmsCommandBlockState})은 서버 수레의 명령 블록에 묶이고,
 * 월드 밖 수레는 값을 이 객체가 들고 쓴 값을 수레에 기록한다. 위치·레벨·유효성·갱신은 Paper 의 {@code MinecartCommandBase} 처럼 수레에서 읽는다
 * (그 클래스를 직접 잇지 못하는 까닭: 껍데기 틀의 안쪽 클래스 생성자가 바깥 인자를 두 번 받는 모양이다 — {@code getMinecart()} 는 같게 둔다).
 */
public final class NmsLinkedCartCommandBlock extends BaseCommandBlock implements NmsBoundView {

    /** Paper 설정 {@code command-blocks.permissions-level} 의 기본값(바닐라 명령 블록은 늘 2). */
    private static final int COMMAND_BLOCK_PERMISSION_LEVEL = 2;

    private final WeakReference<MinecartCommandBlock> cartRef;
    private final NmsCommandBlockState state;

    public NmsLinkedCartCommandBlock(MinecartCommandBlock cart) {
        super();
        WeakReference<MinecartCommandBlock> ref = new WeakReference<>(cart);
        this.cartRef = ref;
        this.state = new NmsCommandBlockState(new NmsCommandBlockState.Host() {
            @Override public boolean detached() { return cart(ref).furnaceCommandBlockDetached(); }

            @Override public Object edit(String what, OnCommandBlock op) { return cart(ref).furnaceCommandBlockEdit(what, op); }
        });
    }

    private static MinecartCommandBlock cart(WeakReference<MinecartCommandBlock> ref) {
        MinecartCommandBlock c = ref.get();
        if (c == null) throw new IllegalStateException("the command block minecart of this view was garbage collected");
        return c;
    }

    @Override
    public boolean furnaceBound() { return state != null; }

    @Override
    public Object furnaceBoundField(String key) { return state.get(key); }

    @Override
    public void furnaceSetBoundField(String key, Object value) { state.set(key, value); }

    private MinecartCommandBlock cart() { return cart(cartRef); }

    /** Paper {@code MinecartCommandBase#getMinecart}. */
    public MinecartCommandBlock getMinecart() { return cart(); }

    @Override
    public net.minecraft.commands.CommandSourceStack createCommandSourceStack(net.minecraft.commands.CommandSource source) {
        MinecartCommandBlock c = cart();
        ServerLevel level = getLevel();
        return new net.minecraft.commands.CommandSourceStack(source, c.position(), new net.minecraft.world.phys.Vec2(c.getXRot(), c.getYRot()), level, COMMAND_BLOCK_PERMISSION_LEVEL,
                getName().getString(), getName(), level.getServer(), c);
    }

    /** performCommand: 서버 수레의 명령 블록에 맡긴다(월드 밖이면 돌 곳이 없어 false). */
    @Override
    public boolean performCommand(net.minecraft.world.level.Level level) { return state.perform(); }

    @Override
    public org.bukkit.command.CommandSender getBukkitSender(net.minecraft.commands.CommandSourceStack wrapper) { return cart().getBukkitEntity(); }

    @Override
    public ServerLevel getLevel() { return (ServerLevel) cart().level(); }

    @Override
    public Vec3 getPosition() { return cart().position(); }

    @Override
    public boolean isValid() { return !cart().isRemoved(); }

    /** Paper {@code MinecartCommandBase#onUpdated}: 명령·마지막 출력 칸 데이터를 지금 값으로 맞춘다(서버 수레가 한다). */
    @Override
    public void onUpdated() { cart().furnaceCommandBlockEdit("MinecartCommandBase#onUpdated", new OnCommandBlock("sync", true, null)); }
}
