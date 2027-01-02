package furnacetools;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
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
                BlockBehaviour.Properties p = block.properties();
                Object st = sounds(block, p);
                String[] snd = new String[5];
                for (int k = 0; k < 5; k++) snd[k] = Vanilla.sound(st, new String[] {"break", "step", "place", "hit", "fall"}[k]);
                w.println(reg.getKey(block) + " " + b((boolean) g(p, "hasCollision")) + " " + g(p, "explosionResistance") + " " + b((boolean) g(p, "requiresCorrectToolForDrops")) + " " + b((boolean) g(p, "isRandomlyTicking")) + " " + g(p, "friction") + " " + g(p, "speedFactor") + " " + g(p, "jumpFactor") + " " + b((boolean) g(p, "canOcclude"))
                        + " " + b((boolean) g(p, "ignitedByLava")) + " " + ((Enum<?>) g(p, "pushReaction")).name().toLowerCase() + " " + b((boolean) g(p, "replaceable")) + " " + b((boolean) g(p, "dynamicShape")) + " " + (g(p, "offsetFunction") != null ? 1 : 0)
                        + " " + Vanilla.soundNumber(st, "volume") + " " + Vanilla.soundNumber(st, "pitch") + " " + String.join(" ", snd) + " " + lootTable(block)
                        + " " + b((boolean) g(p, "forceSolidOn")) + " " + b((boolean) g(p, "forceSolidOff")) + " " + b((boolean) g(p, "spawnTerrainParticles")) + " " + offsetType(block, g(p, "offsetFunction")));
                for (BlockState t : block.getStateDefinition().getPossibleStates()) {
                    StringBuilder sb = new StringBuilder().append(Block.getId(t));
                    for (SupportType type : SupportType.values()) {
                        sb.append(' ');
                        for (Direction d : Direction.values()) sb.append(t.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, d, type) ? '1' : '0');
                    }
                    sb.append(' ').append(b(t.canBeReplaced())).append(b(t.isSolid())).append(b(Vanilla.blocksMotion(t))).append(b(t.hasBlockEntity())).append(b(t.hasAnalogOutputSignal()))
                      .append(b(((BlockBehaviour.StatePredicate) g(p, "isRedstoneConductor")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO))).append(b(((BlockBehaviour.StatePredicate) g(p, "isSuffocating")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO)))
                      .append(b(viewBlocking(g(p, "isViewBlocking"), t)))
                      .append(b(postProcess(p, t))).append(b(emissive(g(p, "emissiveRendering"), t)))
                      .append(' ').append(t.getLightEmission()).append(' ').append(mapColor(((java.util.function.Function<BlockState, ?>) g(p, "mapColor")).apply(t)));
                    s.println(sb);
                }
            }
        }
        System.out.println("done");
    }

    /** 전리품 표 식별자. 1.21.3 부터 Optional(없으면 예전의 빈 표 이름을 그대로 적는다). */
    static Object lootTable(Block block) {
        Object key = Vanilla.call(block, "getLootTable");
        if (key instanceof java.util.Optional<?> o) return o.map(Vanilla::location).map(Object::toString).orElse("minecraft:empty");
        return Vanilla.location(key);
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

    /** 속성이 정한 소리 묶음. 26.4.1 부터 SoundType 객체 대신 데이터 팩 레지스트리의 키(없을 수 있음)다. */
    static Object sounds(Block block, BlockBehaviour.Properties p) throws Exception {
        if (Vanilla.hasField(BlockBehaviour.Properties.class, "soundType")) return g(p, "soundType");
        java.util.Optional<?> key = (java.util.Optional<?>) g(p, "blockSoundSet");
        return key.isPresent() ? Vanilla.soundSet(key.get()) : Class.forName("net.minecraft.world.level.block.sounds.BlockSoundSet").getField("EMPTY").get(null);
    }

    /** 시야를 가리는가. 26.3 부터 카메라 앞면 상자를 함께 받는다: 칸 전체를 채운 상자로 묻는다. */
    static boolean viewBlocking(Object f, BlockState t) {
        if (f instanceof BlockBehaviour.StatePredicate old) return old.test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return (boolean) Vanilla.call(f, "test", t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, new net.minecraft.world.phys.AABB(BlockPos.ZERO));
    }

    /** 청크를 만든 뒤 다시 손보는가. 26.1 부터 조건이 아니라 손볼 위치(없으면 null)를 준다. */
    static boolean postProcess(BlockBehaviour.Properties p, BlockState t) throws Exception {
        if (Vanilla.hasField(BlockBehaviour.Properties.class, "hasPostProcess"))
            return ((BlockBehaviour.StatePredicate) g(p, "hasPostProcess")).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return Vanilla.call(g(p, "postProcess"), "getPostProcessPos", t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO) != null;
    }

    /** 빛나게 그리는가. 26.2 부터 상태만 받는다. */
    @SuppressWarnings("unchecked")
    static boolean emissive(Object f, BlockState t) {
        if (f instanceof java.util.function.Predicate<?> byState) return ((java.util.function.Predicate<BlockState>) byState).test(t);
        return ((BlockBehaviour.StatePredicate) f).test(t, EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    static int mapColor(Object c) throws Exception {
        for (Field f : c.getClass().getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && f.getType() == int.class) { f.setAccessible(true); return f.getInt(c); }
        }
        return -1;
    }
}
