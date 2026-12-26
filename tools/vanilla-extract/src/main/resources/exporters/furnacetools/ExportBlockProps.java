package furnacetools;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 블록 속성 추출. 두 파일:
 *  <출력1> 블록별: 이름 hasCollision explosionResistance requiresCorrectTool randomlyTicking friction speedFactor jumpFactor
 *          canOcclude ignitedByLava pushReaction replaceableProp dynamicShape offset soundType(volume,pitch,break,step,place,hit,fall) lootTable
 *          forceSolidOn forceSolidOff spawnTerrainParticles offsetType(none·xz·xyz — 어긋남 함수가 세로 값을 내는가, 탐침 위치 넷)
 *  <출력2>(gzip) 상태별: id FULL CENTER RIGID(DUNSWE 비트 6자리씩) replaceable legacySolid blocksMotion hasBlockEntity hasAnalogOutput
 *          redstoneConductor suffocating viewBlocking hasPostProcess emissive lightEmission mapColorId
 * BlockBehaviour.Properties 의 필드를 직접 읽는다(패키지 비공개 필드라 리플렉션으로 읽는다).
 */
public class ExportBlockProps {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        Registry<Block> reg = BuiltInRegistries.BLOCK;
        try (PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(a[0]), "UTF-8"));
             PrintWriter s = new PrintWriter(new OutputStreamWriter(new GZIPOutputStream(new FileOutputStream(a[1])), "UTF-8"))) {
            w.println("# 자동 생성: " + Vanilla.generator("ExportBlockProps") + ". 블록 hasCollision explosionResistance requiresCorrectTool randomlyTicking friction speedFactor jumpFactor canOcclude ignitedByLava pushReaction replaceable dynamicShape offset volume pitch break step place hit fall lootTable forceSolidOn forceSolidOff spawnTerrainParticles offsetType");
            s.println("# 자동 생성: " + Vanilla.generator("ExportBlockProps") + ". id FULL CENTER RIGID replaceable legacySolid blocksMotion hasBlockEntity hasAnalogOutput redstoneConductor suffocating viewBlocking hasPostProcess emissive light mapColor");
            for (Block block : reg) {
                BlockBehaviour.Properties p = properties(block);
                SoundType st = (SoundType) g(p, "soundType");
                String[] snd = sounds(st);
                w.println(reg.getKey(block) + " " + b((boolean) g(p, "hasCollision")) + " " + g(p, "explosionResistance") + " " + b((boolean) g(p, "requiresCorrectToolForDrops")) + " " + b((boolean) g(p, "isRandomlyTicking")) + " " + g(p, "friction") + " " + g(p, "speedFactor") + " " + g(p, "jumpFactor") + " " + b((boolean) g(p, "canOcclude"))
                        + " " + b((boolean) g(p, "ignitedByLava")) + " " + ((Enum<?>) g(p, "pushReaction")).name().toLowerCase() + " " + b((boolean) g(p, "replaceable")) + " " + b((boolean) g(p, "dynamicShape")) + " " + (((java.util.Optional<?>) g(p, "offsetFunction")).orElse(null) != null ? 1 : 0)
                        + " " + st.getVolume() + " " + st.getPitch() + " " + String.join(" ", snd) + " " + lootTable(block)
                        + " " + b((boolean) g(p, "forceSolidOn")) + " " + b((boolean) g(p, "forceSolidOff")) + " " + b((boolean) g(p, "spawnParticlesOnBreak")) + " " + offsetType(block, ((java.util.Optional<?>) g(p, "offsetFunction")).orElse(null)));
                for (BlockState t : block.getStateDefinition().getPossibleStates()) {
                    StringBuilder sb = new StringBuilder().append(Block.getId(t));
                    for (SupportType type : SupportType.values()) {
                        sb.append(' ');
                        for (Direction d : Direction.values()) sb.append(t.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, d, type) ? '1' : '0');
                    }
                    sb.append(' ').append(b(t.canBeReplaced())).append(b(t.isSolid())).append(b(t.blocksMotion())).append(b(t.hasBlockEntity())).append(b(t.hasAnalogOutputSignal()))
                      .append(b(((BlockBehaviour.StatePredicate) g(p, "isRedstoneConductor")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO))).append(b(((BlockBehaviour.StatePredicate) g(p, "isSuffocating")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO)))
                      .append(b(((BlockBehaviour.StatePredicate) g(p, "isViewBlocking")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO)))
                      .append(b(((BlockBehaviour.StatePredicate) g(p, "hasPostProcess")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO))).append(b(((BlockBehaviour.StatePredicate) g(p, "emissiveRendering")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO)))
                      .append(' ').append(t.getLightEmission()).append(' ').append(mapColor(((java.util.function.Function<BlockState, ?>) g(p, "mapColor")).apply(t)));
                    s.println(sb);
                }
            }
        }
        System.out.println("done");
    }

    /** 전리품 표 식별자. */
    static Object lootTable(Block block) {
        return block.getLootTable();
    }

    static BlockBehaviour.Properties properties(Block block) throws Exception {
        Field f = BlockBehaviour.class.getDeclaredField("properties");
        f.setAccessible(true);
        return (BlockBehaviour.Properties) f.get(block);
    }

    /** Properties 의 패키지 비공개 필드를 읽는다. */
    static Object g(Object o, String name) throws Exception {
        Field f = BlockBehaviour.Properties.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static String b(boolean v) { return v ? "1" : "0"; }
    /** 어긋남 함수의 꼴: 없으면 none, 탐침 위치 넷 중 세로 값이 0 아닌 것이 있으면 xyz, 아니면 xz. */
    static String offsetType(Block block, Object f) {
        if (f == null) return "none";
        BlockBehaviour.OffsetFunction o = (BlockBehaviour.OffsetFunction) f;
        for (BlockPos pos : new BlockPos[] {BlockPos.ZERO, new BlockPos(3, 64, 7), new BlockPos(-11, 70, 5), new BlockPos(29, 64, -17)}) {
            // 1.21.3 부터 (상태, 위치)
            Object[] args = Vanilla.has(BlockBehaviour.OffsetFunction.class, "evaluate", 2)
                    ? new Object[] {block.defaultBlockState(), pos} : new Object[] {block.defaultBlockState(), EmptyBlockGetter.INSTANCE, pos};
            if (((net.minecraft.world.phys.Vec3) Vanilla.call(o, "evaluate", args)).y != 0.0) return "xyz";
        }
        return "xz";
    }

    /** SoundType 의 소리 이벤트 5개(break step place hit fall) — 레코드 접근자 중 SoundEvent 를 돌려주는 것들을 선언 순서로. */
    static String[] sounds(SoundType st) throws Exception {
        List<String> out = new ArrayList<>();
        for (Field f : SoundType.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.getType() == float.class) continue;
            f.setAccessible(true);
            Object v = f.get(st);
            out.add(v instanceof SoundEvent e ? Vanilla.soundId(e) : String.valueOf(v));
        }
        return out.toArray(new String[0]);
    }

    static int mapColor(Object c) throws Exception {
        for (Field f : c.getClass().getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && f.getType() == int.class) { f.setAccessible(true); return f.getInt(c); }
        }
        return -1;
    }
}
