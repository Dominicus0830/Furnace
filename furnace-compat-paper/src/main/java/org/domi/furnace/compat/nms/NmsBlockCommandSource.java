package org.domi.furnace.compat.nms;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.command.CraftBlockCommandSender;

/** 표지판·독서대가 자기 안의 글로 명령을 돌릴 때 쓰는 출력 대상(필드 {@code commandSource}, 1.21.3): 결과를 아무에게도 알리지 않는다. */
public final class NmsBlockCommandSource implements CommandSource {

    private final BlockEntity block;

    private NmsBlockCommandSource(BlockEntity block) { this.block = block; }

    /** 블록 엔티티마다 늘 같은 객체. */
    public static CommandSource of(BlockEntity block) {
        return (CommandSource) block.furnaceOwn("commandSource", () -> new NmsBlockCommandSource(block));
    }

    @Override public void sendSystemMessage(Component message) {}

    @Override
    public CommandSender getBukkitSender(CommandSourceStack stack) {
        var entity = stack.getEntity();
        return entity != null ? entity.getBukkitEntity() : new CraftBlockCommandSender(stack, block);
    }

    @Override public boolean acceptsSuccess() { return false; }

    @Override public boolean acceptsFailure() { return false; }

    @Override public boolean shouldInformAdmins() { return false; }
}
