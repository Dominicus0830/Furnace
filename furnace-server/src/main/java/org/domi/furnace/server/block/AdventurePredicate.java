// 바닐라 1.20.1 AdventureModeCheck.test: 모험 모드에서 손 아이템의 CanDestroy·CanPlaceOn 목록(블록 술어 글자)이 그 칸에 맞는가.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.arguments.BlockPredicateArgument;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.world.item.AdventureModeCheck")
public final class AdventurePredicate {
    private AdventurePredicate() {}

    public static final String CAN_DESTROY = "CanDestroy", CAN_PLACE_ON = "CanPlaceOn";

    /** key 목록의 술어 중 하나라도 맞으면 참. 목록이 없으면 거짓, 읽을 수 없는 술어는 건너뛴다. */
    public static boolean test(ItemStack stack, String key, BlockLevel level, Pos pos) {
        if (stack.isEmpty()) return false;
        NbtList l = stack.tag().getList(key, NbtIo.TAG_STRING);
        for (int i = 0; i < l.size(); i++) {
            try {
                if (BlockPredicateArgument.blockPredicate().parse(new StringReader(l.getString(i))).test(level, pos)) return true;
            } catch (CommandSyntaxException e) {
                // 바닐라도 읽을 수 없는 술어는 조용히 넘긴다
            }
        }
        return false;
    }
}
