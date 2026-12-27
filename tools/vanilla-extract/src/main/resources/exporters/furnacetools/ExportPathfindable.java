package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;

/** 상태마다 BlockState.isPathfindable(PathComputationType) 비트(땅 1·물 2·공중 4) 한 글자, 전체가 한 줄. 인자: <출력>. */
public class ExportPathfindable {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<Block> reg = BuiltInRegistries.BLOCK;
        int id = 0;
        for (Block block : reg) {
            for (BlockState st : block.getStateDefinition().getPossibleStates()) {
                out.print((st.isPathfindable(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO, PathComputationType.LAND) ? 1 : 0) + (st.isPathfindable(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO, PathComputationType.WATER) ? 2 : 0)
                        + (st.isPathfindable(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO, PathComputationType.AIR) ? 4 : 0));
                id++;
            }
        }
        out.print("\n");
        out.close();
        System.out.println("exported " + id);
    }
}
