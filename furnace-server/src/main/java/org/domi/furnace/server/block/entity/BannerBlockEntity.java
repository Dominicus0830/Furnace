// 바닐라 BannerBlockEntity: 이름(CustomName, 글 JSON)과 무늬(Patterns [{Pattern, Color}]). 바탕 색은 블록에서 나온다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractBannerBlock;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.world.level.block.entity.BannerBlockEntity")
public class BannerBlockEntity extends BlockEntity {

    /** CraftBukkit: 읽을 때 무늬를 스무 개까지만 남긴다. */
    private static final int MAX_LOADED_PATTERNS = 20;

    public String customName;
    /** itemPatterns: [{Pattern: 무늬 글자, Color: 염료 번호}]. 읽은 적이 없으면 null. */
    private NbtList patterns;

    public BannerBlockEntity(Pos pos, int state) { super("minecraft:banner", pos, state); }

    @Override
    public boolean isValid(int state) { return BlockBehaviors.of(state) instanceof AbstractBannerBlock; }

    /** getBaseColor: 블록의 색(DyeColor 이름). */
    public String baseColor() {
        return BlockBehaviors.of(blockState) instanceof AbstractBannerBlock b ? b.color() : "white";
    }

    public NbtList patterns() { return patterns; }

    @Override
    public void load(NbtCompound tag) {
        if (tag.tags().get("CustomName") instanceof String s) customName = org.domi.furnace.server.item.FlatText.reserialized(s);
        patterns = tag.getList("Patterns", NbtIo.TAG_COMPOUND).copy();
        while (patterns.items().size() > MAX_LOADED_PATTERNS) patterns.items().remove(MAX_LOADED_PATTERNS);
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        if (patterns != null) tag.putList("Patterns", patterns.copy());
        if (customName != null) tag.putString("CustomName", customName);
    }

    /** getUpdateTag = saveWithoutMetadata — 클라이언트가 무늬를 그린다. */
    @Override
    public NbtCompound updateTag() { return saveWithoutMetadata(); }

    @Override
    public boolean hasUpdatePacket() { return true; }

    /** 이름 붙은 아이템으로 놓았을 때(블록 setPlacedBy 의 setCustomName). */
    @Override
    public void setPlacedName(String json) { customName = json == null ? null : org.domi.furnace.server.item.FlatText.reserialized(json); }
}
