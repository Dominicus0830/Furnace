// 시험 종류별 본문: block_based 는 구조물 속 시험 블록의 신호를 보고, function 은 등록된 시험 함수를 부른다.
package org.domi.furnace.server.gametest;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.TestBlockEntity;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;

@VanillaPort({"net.minecraft.gametest.framework.BlockBasedTestInstance", "net.minecraft.gametest.framework.FunctionGameTestInstance",
        "net.minecraft.gametest.framework.BuiltinTestFunctions"})
final class TestBehaviors {

    private TestBehaviors() {}

    static void run(GameTestInfo info, RegionLevel level) {
        if (info.test.type().equals("minecraft:function")) {
            // 바닐라에 내장된 시험 함수는 always_pass 하나다
            if (!info.test.function().equals("minecraft:always_pass"))
                throw new IllegalStateException("Trying to access missing test function: " + info.test.function());
            info.succeed(level);
            return;
        }
        List<Pos> start = find(info, level, TestBlockMode.START);
        if (start.isEmpty()) throw info.assertion(Text.translatable("test_block.error.missing", TestBlockMode.START.displayName()));
        if (start.size() != 1) throw info.assertion(Text.translatable("test_block.error.too_many", TestBlockMode.START.displayName()));
        entity(info, level, start.get(0)).trigger(level);
        info.onEachTick(() -> {
            List<Pos> accept = find(info, level, TestBlockMode.ACCEPT);
            if (accept.isEmpty()) throw info.assertion(Text.translatable("test_block.error.missing", TestBlockMode.ACCEPT.displayName()));
            boolean accepted = false;
            for (Pos p : accept) accepted |= entity(info, level, p).hasTriggered();
            if (accepted) {
                info.succeed(level);
                return;
            }
            for (Pos p : find(info, level, TestBlockMode.FAIL)) {
                TestBlockEntity be = entity(info, level, p);
                if (be.hasTriggered()) throw info.assertion(Text.text(be.message()));
            }
            for (Pos p : find(info, level, TestBlockMode.LOG)) {
                TestBlockEntity be = entity(info, level, p);
                if (be.hasTriggered()) {
                    be.trigger(level);
                    be.reset(level);
                }
            }
        });
    }

    private static TestBlockEntity entity(GameTestInfo info, RegionLevel level, Pos pos) {
        if (level.getBlockEntity(pos) instanceof TestBlockEntity be) return be;
        throw info.assertion(Text.translatable("test.error.missing_block_entity"));
    }

    /** forEveryBlockInStructure: 템플릿 좌표(x 가 가장 안쪽)를 돌려 놓은 칸으로 옮겨 그 모드의 시험 블록을 모은다. */
    private static List<Pos> find(GameTestInfo info, RegionLevel level, TestBlockMode mode) {
        TestInstanceBlockEntity be = info.blockEntity();
        TestInstanceBlockEntity.Data d = be.data();
        Pos origin = be.startCorner();
        int rotation = be.rotation();
        int block = B.id("test_block");
        Prop prop = B.prop("mode");
        List<Pos> out = new ArrayList<>();
        for (int z = 0; z < d.sizeZ(); z++) {
            for (int y = 0; y < d.sizeY(); y++) {
                for (int x = 0; x < d.sizeX(); x++) {
                    Pos p = switch (rotation) {
                        case BlockStateTable.ROT_CW90 -> new Pos(origin.x() - z, origin.y() + y, origin.z() + x);
                        case BlockStateTable.ROT_CW180 -> new Pos(origin.x() - x, origin.y() + y, origin.z() - z);
                        case BlockStateTable.ROT_CCW90 -> new Pos(origin.x() + z, origin.y() + y, origin.z() - x);
                        default -> new Pos(origin.x() + x, origin.y() + y, origin.z() + z);
                    };
                    int state = level.getBlockState(p);
                    if (B.block(state) == block && mode.stateName.equals(prop.valueName(state))) out.add(p);
                }
            }
        }
        return out;
    }
}
