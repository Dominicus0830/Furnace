package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 상태별 블록 속성(공기·가림·교체·액체·모양 마스크 등). 인자: <출력>. */
public class ExportBlockAttrs {
    static final BlockPos ZERO = new BlockPos(0, 0, 0);

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<Block> reg = BuiltInRegistries.BLOCK;
        Direction[] dirs = Direction.values();
        int id = 0;
        int states = 0;
        for (Block block : reg) states += block.getStateDefinition().getPossibleStates().size();
        out.print("# states " + states + "\n");
        out.print("# 자동 생성(tools/vanilla-data/ExportBlockAttrs.java, 바닐라 1.21.1 서버 코드로 export): 줄 하나 = state id 하나.\n");
        out.print("# 필드: 비트(air occlude replaceable liquid blocksMotion solid solidRender collisionEmpty) 발광 면지지마스크(DOWN,UP,NORTH,SOUTH,WEST,EAST 비트0~5) 블록레지스트리순번 충돌모양면가득마스크(Block.isFaceFull(collisionShape,dir), 같은 비트순서)\n");
        int ordinal = 0;
        for (Block block : reg) {
            for (BlockState st : block.getStateDefinition().getPossibleStates()) {
                int mask = 0;
                for (int i = 0; i < dirs.length; i++) if (st.isFaceSturdy(EmptyBlockGetter.INSTANCE, ZERO, dirs[i])) mask |= 1 << i;
                int cmask = 0;
                VoxelShape collision = st.getCollisionShape(EmptyBlockGetter.INSTANCE, ZERO);   // BlockState.getCollisionShape(level,pos) (캐시값)
                for (int i = 0; i < dirs.length; i++) if (Block.isFaceFull(collision, dirs[i])) cmask |= 1 << i;
                boolean collisionEmpty = collision.isEmpty();
                out.print(b(st.isAir()) + b(st.canOcclude()) + b(st.canBeReplaced()) + b(st.liquid()) + b(Vanilla.blocksMotion(st)) + b(st.isSolid())
                        + b(solidRender(st)) + b(collisionEmpty) + " " + st.getLightEmission() + " " + mask + " " + ordinal + " " + cmask + "\n");
                id++;
            }
            ordinal++;
        }
        out.close();
        System.out.println("exported " + id);
    }

    /** 1.21.3 부터 인자 없음. */
    static boolean solidRender(BlockState st) {
        Object[] args = Vanilla.has(st.getClass(), "isSolidRender", 0) ? new Object[0] : new Object[] {EmptyBlockGetter.INSTANCE, ZERO};
        return (boolean) Vanilla.call(st, "isSolidRender", args);
    }

    static String b(boolean v) { return v ? "1" : "0"; }
}
