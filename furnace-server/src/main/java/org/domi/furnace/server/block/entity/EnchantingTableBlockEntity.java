// 바닐라 EnchantingTableBlockEntity: 사용자 지정 이름(CustomName)만 서버 상태다. 책 넘김은 클라이언트만 돈다(getTicker 가 서버에선 null).
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.EnchantingTableBlockEntity")
public class EnchantingTableBlockEntity extends BlockEntity {

    /** 컴포넌트 JSON 문자열(없으면 null). */
    public String customName;

    public EnchantingTableBlockEntity(Pos pos, int state) { super("minecraft:enchanting_table", pos, state); }

    @Override
    public boolean isValid(int state) { return B.is(state, "enchanting_table"); }

    @Override
    public void load(NbtCompound tag) {
        customName = org.domi.furnace.server.item.FlatText.ofTag(tag.tags().get("CustomName"));   // 없으면 옛 값 그대로(바닐라)
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        if (customName != null) tag.put("CustomName", org.domi.furnace.server.item.FlatText.toTag(customName));
    }

    @Override
    protected void applyImplicitComponents(ComponentInput in) {
        customName = org.domi.furnace.server.item.FlatText.ofValue(in.get("minecraft:custom_name"));
    }

    @Override
    protected void collectImplicitComponents(java.util.Map<String, Object> out) {
        out.put("minecraft:custom_name", org.domi.furnace.server.item.FlatText.toValue(customName));
    }

    /** 컴포넌트로 옮겨지는 저장 항목(removeComponentsFromTag). */
    @Override
    public void removeComponentsFromTag(NbtCompound tag) { tag.tags().remove("CustomName"); }
}
