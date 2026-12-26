// 관리자만 적용할 수 있는 아이템 NBT(block_entity_data·entity_data): 바닐라 1.21.4 CustomData.parseEntityId 와
// BlockItem·SpawnEggItem.shouldPrintOpWarning 의 설명 경고 줄.
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Set;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockItems;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort({"net.minecraft.world.item.component.CustomData", "net.minecraft.world.item.BlockItem", "net.minecraft.world.item.SpawnEggItem"})
public final class OpItemData {
    private OpItemData() {}

    /** BlockEntityType.OP_ONLY_CUSTOM_DATA. */
    private static final Set<String> OP_BLOCK_ENTITIES = Set.of("minecraft:command_block", "minecraft:lectern", "minecraft:sign",
            "minecraft:hanging_sign", "minecraft:mob_spawner", "minecraft:trial_spawner");

    /** EntityType.OP_ONLY_CUSTOM_DATA. */
    private static final Set<String> OP_ENTITIES = Set.of("minecraft:falling_block", "minecraft:command_block_minecart", "minecraft:spawner_minecart");

    /** CustomData.parseEntityId: "id" 글자를 네임스페이스 id 로(없거나 읽을 수 없으면 null). */
    public static String parseEntityId(NbtCompound data) {
        if (data == null || !(data.tags().get("id") instanceof String id)) return null;
        try {
            return ResourceId.parse(id).toString();
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    /** block_entity_data 의 블록 엔티티 종류(모르는 종류면 null). */
    public static String blockEntityType(NbtCompound data) {
        String id = parseEntityId(data);
        return id != null && BlockEntity.typeId(id) >= 0 ? id : null;
    }

    public static boolean opOnlyBlockEntity(String type) { return OP_BLOCK_ENTITIES.contains(type); }

    /** ItemStack.OP_NBT_WARNING 을 붙여야 하는가(블록 아이템의 block_entity_data, 스폰 알의 entity_data). */
    public static boolean shouldPrintWarning(ItemStack s, int permissionLevel) {
        if (permissionLevel < 2 || s.isEmpty()) return false;
        if (ItemTools.itemName(s).endsWith("_spawn_egg")) {
            return ItemTools.component(s, "minecraft:entity_data") instanceof NbtCompound data && OP_ENTITIES.contains(parseEntityId(data) + "");
        }
        return BlockItems.entry(s.itemId()) != null && ItemTools.component(s, "minecraft:block_entity_data") instanceof NbtCompound data
                && OP_BLOCK_ENTITIES.contains(blockEntityType(data) + "");
    }

    public static List<Text> warningLines() {
        return List.of(Text.translatable("item.op_warning.line1").color(NamedTextColor.RED).decorate(TextDecoration.BOLD),
                Text.translatable("item.op_warning.line2").color(NamedTextColor.RED),
                Text.translatable("item.op_warning.line3").color(NamedTextColor.RED));
    }
}
