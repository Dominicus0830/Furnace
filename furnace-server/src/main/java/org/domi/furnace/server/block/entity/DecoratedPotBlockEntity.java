// 바닐라 DecoratedPotBlockEntity(1.20.1): 네 면의 도자기 조각만 가진다(아이템은 담지 않는다). 저장 키 "sherds"(뒤·왼·오른·앞 4개, 늘 쓴다).
package org.domi.furnace.server.block.entity;

import java.util.Arrays;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.world.level.block.entity.DecoratedPotBlockEntity")
public class DecoratedPotBlockEntity extends BlockEntity {

    public static final String BRICK = "minecraft:brick";

    /** 뒤·왼·오른·앞 순서의 조각 아이템 이름(장식 없음 = 벽돌). */
    public final String[] sherds = {BRICK, BRICK, BRICK, BRICK};

    public DecoratedPotBlockEntity(Pos pos, int state) { super("minecraft:decorated_pot", pos, state); }

    @Override public boolean isValid(int state) { return org.domi.furnace.server.block.B.is(state, "decorated_pot"); }

    /** 장식 아이템 이름 4개를 넣는다(모자라면 벽돌, 없는 아이템은 공기 — 바닐라 아이템 레지스트리 기본값). */
    public void setSherds(java.util.List<?> names) {
        for (int i = 0; i < 4; i++) {
            if (i >= names.size() || !(names.get(i) instanceof String s)) sherds[i] = BRICK;
            else sherds[i] = ItemContext.installed() && ItemContext.id("minecraft:item", s) == null ? "minecraft:air" : s;
        }
    }

    @Override
    public void load(NbtCompound tag) {
        Arrays.fill(sherds, BRICK);
        if (tag.tags().get("sherds") instanceof NbtList l) setSherds(l.items());
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        NbtList l = new NbtList(NbtIo.TAG_STRING);
        for (String s : sherds) l.add(s);
        tag.putList("sherds", l);
    }

    /** getUpdateTag(saveWithoutMetadata): 클라이언트가 면 무늬를 그린다. */
    @Override
    public NbtCompound updateTag() { return saveWithoutMetadata(); }

    /** 바닐라 getUpdatePacket: ClientboundBlockEntityDataPacket.create(this). */
    @Override public boolean hasUpdatePacket() { return true; }

    /** 바닐라 1.20.1 의 이 블록 엔티티는 이름을 갖지 않는다. */
    @Override
    public void setPlacedName(String json) { }
}
