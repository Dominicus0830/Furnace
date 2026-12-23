package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.vehicle.MinecartCommandBlock;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;

/**
 * 필드 리다이렉트 대상(명세 {@code commandBlock =>} 줄, 2026-12-21): {@code CommandBlockEntity.commandBlock}·{@code MinecartCommandBlock.commandBlock}(둘 다 final).
 * 바닐라는 생성자에서 한 번 만든 같은 객체를 늘 주므로 블록 엔티티·수레 자신의 칸에 보기 하나를 만들어 둔다. 보기와 주인은 서로 붙들고 함께 버려진다(전역 약한 맵에 두면 보기가 주인을 붙들어 영영 안 지워진다).
 */
public final class NmsCommandBlocks {

    private NmsCommandBlocks() {}

    public static BaseCommandBlock block(CommandBlockEntity self) { return (BaseCommandBlock) self.furnaceOwn("view:commandBlock", () -> new NmsLinkedCommandBlock(self)); }

    /** 수레는 월드에 들어가며 해시가 바뀌므로(떨어진 것은 신원, 들어간 것은 UUID) 맵이 아니라 수레 자신의 칸에 둔다. */
    public static BaseCommandBlock cart(MinecartCommandBlock self) { return (BaseCommandBlock) self.furnaceCommandBlockView(c -> new NmsLinkedCartCommandBlock((MinecartCommandBlock) c)); }
}
