package org.domi.furnace.compat.nms;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * {@code ServerPlayerGameMode#useItemOn}: 접속한 플레이어의 블록 우클릭을 서버의 같은 처리로 돌린다
 * ({@link org.domi.furnace.api.internal.ChunkInternals#useItemOnAsPlayer}). 결과를 돌려줘야 해서 다른 region 의 틱 스레드에서는 던진다.
 * Paper 와 다른 점: 넘긴 스택은 그 손에 든 것과 같아야 하고, 월드는 그 플레이어의 월드여야 한다. 접속하지 않은 플레이어는 받지 않는다.
 */
public final class NmsInteract {

    private static final String WHAT = "ServerPlayerGameMode#useItemOn";

    private NmsInteract() {}

    public static InteractionResult useItemOn(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit) {
        if (player.furnaceDetached()) throw new UnsupportedNmsCall(WHAT, "the player is not connected to the server");
        if (level != player.serverLevel()) throw new UnsupportedNmsCall(WHAT, "the level is not the player's level");
        if (!player.getItemInHand(hand).furnaceValue().equals(stack.furnaceValue())) {
            throw new UnsupportedNmsCall(WHAT, "the stack is not the one held in that hand");
        }
        var world = player.serverLevel().getWorld().furnaceHandle();
        var handle = player.getBukkitEntity().furnaceHandle();
        var pos = hit.getBlockPos();
        var at = hit.getLocation();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (!player.serverLevel().hasChunk(x >> 4, z >> 4)) throw NmsChunks.notLoaded(world, x >> 4, z >> 4, WHAT);
        var bridge = NmsChunks.bridge();
        String result = NmsOwner.call(world, x, y, z, WHAT, () -> bridge.useItemOnAsPlayer(world, handle, hand == InteractionHand.MAIN_HAND ? 0 : 1,
                x, y, z, hit.getDirection().get3DDataValue(), at.x, at.y, at.z, hit.isInside()));
        return InteractionResult.valueOf(result);
    }
}
