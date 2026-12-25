package org.bukkit.craftbukkit.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.command.BlockCommandSender;
import org.domi.furnace.compat.paper.Compat;

/**
 * 명령 블록 발신자(Paper {@code CraftBlockCommandSender}, 2026-12-21): {@code CommandBlockEntity.getCommandBlock().getBukkitSender(wrapper)} 가 돌려준다.
 * 이름은 명령 블록 이름("@" 또는 사용자 지정, 표지판·독서대면 출처의 글 이름), 연산자 권한을 모두 가지며, 보낸 글은 명령 블록의 마지막 출력({@code sendSystemMessage})에 남는다.
 * 권한 조회는 콘솔(모든 권한 허용)과 같다 — Paper 는 연산자 권한 {@code PermissibleBase} 를 쓴다.
 */
public class CraftBlockCommandSender extends ServerCommandSender implements BlockCommandSender {

    private final CommandSourceStack block;
    private final BlockEntity tile;

    public CraftBlockCommandSender(CommandSourceStack commandBlockListenerWrapper, BlockEntity tile) {
        super();
        this.block = commandBlockListenerWrapper;
        this.tile = tile;
    }

    @Override
    public Block getBlock() { return CraftBlock.at(tile.getLevel(), tile.getBlockPos()); }

    @Override
    public void sendMessage(String message) {
        if (message == null || !(tile instanceof net.minecraft.world.level.block.entity.CommandBlockEntity cbe)) return;
        for (net.minecraft.network.chat.Component c : org.bukkit.craftbukkit.util.CraftChatMessage.fromString(message)) {
            org.domi.furnace.compat.nms.NmsCommandBlocks.block(cbe).sendSystemMessage(c);
        }
    }

    @Override
    public void sendMessage(String... messages) {
        for (String m : messages) sendMessage(m);
    }

    public CommandSourceStack getWrapper() { return block; }

    @Override
    public String getName() {
        return tile instanceof net.minecraft.world.level.block.entity.CommandBlockEntity cbe
                ? org.domi.furnace.compat.nms.NmsCommandBlocks.block(cbe).getName().getString() : org.domi.furnace.compat.nms.NmsServerFields.stackTextName(block);
    }

    @Override
    public boolean isOp() { return true; }

    @Override
    public void setOp(boolean value) { throw new UnsupportedOperationException("Cannot change operator status of a block"); }

    @Override
    public boolean isPermissionSet(String name) { return Compat.furnace().console().isPermissionSet(name); }

    @Override
    public boolean hasPermission(String name) { return Compat.furnace().console().hasPermission(name); }
}
