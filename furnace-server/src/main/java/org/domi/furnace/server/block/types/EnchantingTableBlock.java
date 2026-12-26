// 바닐라 EnchantingTableBlock: 마법 부여대. 누르면 마법 부여 화면(둘레 책장 수는 메뉴가 센다).
package org.domi.furnace.server.block.types;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.EnchantingTableBlock")
public class EnchantingTableBlock extends BaseEntityBlock {

    /** BOOKSHELF_OFFSETS: 둘레 5×5 고리(높이 0..1). */
    public static final java.util.List<Pos> BOOKSHELF_OFFSETS;
    static {
        java.util.List<Pos> l = new java.util.ArrayList<>();
        for (int y = 0; y <= 1; y++) for (int z = -2; z <= 2; z++) for (int x = -2; x <= 2; x++) {
            if (Math.abs(x) == 2 || Math.abs(z) == 2) l.add(new Pos(x, y, z));
        }
        BOOKSHELF_OFFSETS = java.util.List.copyOf(l);
    }

    public EnchantingTableBlock(int block) { super(block); }

    /** isValidBookShelf: 그 자리가 #enchantment_power_provider 이고 사이 칸이 #enchantment_power_transmitter. */
    public static boolean isValidBookShelf(BlockLevel level, Pos pos, Pos offset) {
        return B.isTag(level.getBlockState(pos.offset(offset.x(), offset.y(), offset.z())), "minecraft:enchantment_power_provider")
                && B.isTag(level.getBlockState(pos.offset(offset.x() / 2, offset.y(), offset.z() / 2)), "minecraft:enchantment_power_transmitter");
    }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) {
        return new org.domi.furnace.server.block.entity.EnchantingTableBlockEntity(pos, state);
    }

    /** getMenuProvider 의 제목: 블록 엔티티에 붙인 이름(없으면 null → 기본 제목). 이 칸의 region 스레드에서. */
    public static Text screenName(BlockLevel level, Pos pos) {
        if (!(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.EnchantingTableBlockEntity be) || be.customName == null) return null;
        return org.domi.furnace.server.block.entity.ContainerBlockEntity.displayName(be.customName, "container.enchant");
    }

    @Override
    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        player.openEnchanting(pos, screenName(level, pos));
        return InteractionResult.CONSUME;
    }
}
