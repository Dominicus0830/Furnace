import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;

/**
 * Paper jar(Mojang 이름)를 부트스트랩해 {@code NmsFaweSurfaceTest} 의 정답표 둘을 잰다. 인자: material 결과(압축 전), 속성 결과.
 * 돌리는 법은 {@code run.sh}. Paper jar 는 커밋하지 않는다.
 */
public final class PaperBlockOracle {
    private PaperBlockOracle() {}

    public static void main(String[] args) {
        // Bootstrap 이 System.err 를 로거로 바꾸므로 실패는 원래 오류 출력에 직접 쓴다
        PrintStream err = new PrintStream(new FileOutputStream(FileDescriptor.err), true);
        try {
            dump(args);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
        System.exit(0);
    }

    private static void dump(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        defaultPaperConfig();
        try (PrintStream out = new PrintStream(args[0], StandardCharsets.UTF_8)) {
            out.print("# id\tlightBlock\tsolidRender\tcanOcclude\tfullShape\tsignal\temission\tpush\tblocksMotion\treplaceable\tfluidEmpty\t"
                    + "destroySpeed\tresistance\tfriction\tmapCol\trandomTick\tair\tentityBlock\n");
            var g = EmptyBlockGetter.INSTANCE;
            var z = BlockPos.ZERO;
            for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
                BlockState s = Block.stateById(id);
                Block b = s.getBlock();
                out.print(id + "\t" + s.getLightBlock(g, z) + "\t" + bit(s.isSolidRender(g, z)) + "\t" + bit(s.canOcclude()) + "\t"
                        + bit(Block.isShapeFullBlock(s.getShape(g, z))) + "\t" + bit(s.isSignalSource()) + "\t" + s.getLightEmission() + "\t"
                        + s.getPistonPushReaction().name() + "\t" + bit(s.blocksMotion()) + "\t" + bit(s.canBeReplaced()) + "\t"
                        + bit(s.getFluidState().is(Fluids.EMPTY)) + "\t" + s.destroySpeed + "\t" + b.getExplosionResistance() + "\t"
                        + b.getFriction() + "\t" + b.defaultMapColor().col + "\t" + bit(s.isRandomlyTicking()) + "\t" + bit(s.isAir()) + "\t"
                        + bit(b instanceof EntityBlock) + "\n");
            }
        }
        try (PrintStream out = new PrintStream(args[1], StandardCharsets.UTF_8)) {
            for (Field f : BlockStateProperties.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || !(f.get(null) instanceof Property<?> p)) continue;
                out.print(f.getName() + "\t" + p.getClass().getSimpleName() + "\t" + p.getName() + "\t" + String.join(",", names(p)) + "\n");
            }
        }
    }

    /** 서버 없이 부르면 Paper 설정이 없어 {@code Block#isDestroyable} 이 죽는다 — 설정 파일이 없을 때의 처음 값을 넣는다. */
    private static void defaultPaperConfig() throws Exception {
        Class<?> type = Class.forName("io.papermc.paper.configuration.GlobalConfiguration");
        var ctor = type.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object config = ctor.newInstance();
        for (Field f : type.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && f.get(config) == null) {
                var c = f.getType().getDeclaredConstructors()[0];
                c.setAccessible(true);
                f.set(config, c.getParameterCount() == 0 ? c.newInstance() : c.newInstance(config));
            }
        }
        Field instance = type.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, config);
    }

    private static String bit(boolean b) { return b ? "1" : "0"; }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<String> names(Property p) {
        List<String> out = new ArrayList<>();
        for (Object v : p.getPossibleValues()) out.add(p.getName((Comparable) v));
        return out;
    }
}
