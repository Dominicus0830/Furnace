package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.SetEquipment;

/** 남에게 보내는 장비에서 아이템 정보를 지운다(Paper anticheat.obfuscation.items, LivingEntity.stripMeta). 모두 꺼짐이 기본이라 그때는 아무것도 하지 않는다. */
public final class ItemObfuscation {
    private ItemObfuscation() {}

    public static List<SetEquipment.Entry> equipment(List<SetEquipment.Entry> slots, GameValues game) {
        if (game == null) return slots;
        boolean durability = game.bool(GameKeys.OBFUSCATE_DURABILITY), meta = game.bool(GameKeys.OBFUSCATE_META),
                visual = game.bool(GameKeys.OBFUSCATE_VISUAL_META);
        if (!durability && !meta && !visual) return slots;
        List<SetEquipment.Entry> out = new ArrayList<>(slots.size());
        for (SetEquipment.Entry e : slots) out.add(new SetEquipment.Entry(e.slot(), strip(e.stack(), durability, meta, visual)));
        return out;
    }

    static ItemStack strip(ItemStack stack, boolean durability, boolean meta, boolean visual) {
        if (stack.isEmpty() || !stack.tag().present() && stack.count() < 2) return stack;
        NbtCompound tag = stack.tag().copy();
        int count = stack.count();
        if (durability && tag != null && tag.contains("Damage")) {
            ItemProps.Props props = ItemProps.of(stack.itemId());
            // 겉날개는 거의 부서진 모습(남은 내구도 1)이 눈에 보이는 상태라 그대로 둔다
            boolean brokenElytra = "minecraft:elytra".equals(org.domi.furnace.server.item.ItemContext.name("minecraft:item", stack.itemId()))
                    && tag.getInt("Damage") >= props.maxDamage() - 1;
            if (!brokenElytra) tag.putInt("Damage", 0);
        }
        if (meta) {
            count = count > 1 ? 2 : 1;
            if (tag != null) stripMeta(tag);
        }
        if (visual && tag != null) {   // 나침반이 가리키는 자석석 위치
            tag.remove("LodestonePos");
            if (tag.contains("LodestoneDimension")) tag.putString("LodestoneDimension", "paper:paper");
        }
        return new ItemStack(stack.itemId(), count, ItemTag.of(tag));
    }

    private static void stripMeta(NbtCompound tag) {
        if (tag.contains("display", 10)) {
            NbtCompound display = tag.getCompound("display");
            display.remove("Lore");
            display.remove("Name");
        }
        if (tag.contains("Enchantments", 9)) {
            NbtList enchantments = tag.getList("Enchantments");
            if (enchantments.size() > 0) {
                boolean soulSpeed = false;
                for (int i = 0; i < enchantments.size(); i++) {
                    if (enchantments.get(i) instanceof NbtCompound e && e.getString("id").endsWith("soul_speed")) soulSpeed = true;
                }
                // 반짝임만 남긴다(영혼 가속은 발밑 입자가 보이므로 남긴다)
                NbtCompound dummy = new NbtCompound();
                if (soulSpeed) {
                    dummy.putString("id", "minecraft:soul_speed");
                    dummy.putInt("lvl", 1);
                }
                NbtList only = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
                only.add(dummy);
                tag.put("Enchantments", only);
            }
        }
        for (String key : new String[] {"AttributeModifiers", "author", "filtered_title", "pages", "filtered_pages", "title", "generation"}) {
            tag.remove(key);
        }
    }
}
