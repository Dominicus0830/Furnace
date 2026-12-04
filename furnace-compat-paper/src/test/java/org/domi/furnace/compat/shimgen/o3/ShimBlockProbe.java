package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * T-263 S4 블록 상태 정답기의 shim 쪽. 시험이 따로 된 로더(전체 껍데기 jar 가 앞)에 올리고, 시험 서버를 띄워 블록 표(서버 블록 종류)를 만든다.
 * 아래 몸통은 바닐라 쪽 VanillaBlockProbe(시험 자원)와 글자 그대로 같다.
 */
public final class ShimBlockProbe {
    static final ClassLoader LOADER = ShimBlockProbe.class.getClassLoader();
    static FurnaceTestServer server;

    private ShimBlockProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    /**
     * shim 에만 있는 카나리 도우미(상태 정의 정답기): 관용구 block-state-define 몸통을 받는 쪽 블록과 주어진 속성 값(쉼표로 이은 a.b.C.F)으로 직접
     * 불러 짓는 이에 든 속성을 적는다 — 다른 줄의 값으로 부르면 "잘못 이은 몸통"이다.
     */
    public static String defineWith(String receiver, String values) throws Throwable {
        Block b = block(receiver);
        StateDefinition.Builder<Block, BlockState> builder = new StateDefinition.Builder<>(b);
        String[] vs = values.split(",");
        Object[] args = new Object[vs.length + 2];
        args[0] = b;
        for (int i = 0; i < vs.length; i++) {
            String v = vs[i].trim();
            int dot = v.lastIndexOf('.');
            Class<?> c = Class.forName(v.substring(0, dot), true, LOADER);
            java.lang.reflect.Field f = c.getField(v.substring(dot + 1));
            args[i + 1] = f.get(null);
        }
        args[args.length - 1] = builder;
        java.lang.reflect.Method idiom = null;
        for (java.lang.reflect.Method m : org.domi.furnace.compat.nms.NmsBlockStateIdioms.class.getMethods()) {
            if (m.getName().equals("define") && m.getParameterCount() == args.length) idiom = m;
        }
        if (idiom == null) throw new IllegalStateException("no block-state-define overload for " + vs.length + " properties");
        idiom.invoke(null, args);
        return describe(builder);
    }

    /** 모양의 상자 좌표(이 쪽만의 읽기 — 바닐라는 toAabbs, shim 은 상자 목록). 아래 같은 글 부분이 쓴다. */
    static String boxes(VoxelShape s) {
        StringBuilder b = new StringBuilder();
        for (double d : s.furnaceBoxes()) b.append(b.length() == 0 ? "" : ",").append(d);
        return b.toString();
    }

    static final String OPAQUE = "<?>";
    static final int[] INTS = {0, 1, 7, 15};

    /** 그 멤버가 소유 클래스의 선언에 닿는 블록(등록 이름, 등록 순). 정적 멤버면 "-". 없으면 "". */
    public static String receivers(String owner, String name, String desc) throws Exception {
        Class<?> want = Class.forName(owner, false, LOADER);
        Found decl = find(want, name, desc);
        if (decl == null) return "";
        if (decl.isStatic()) return "-";
        StringBuilder sb = new StringBuilder();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (!want.isInstance(b)) continue;
            Found m = find(b.getClass(), name, desc);
            if (m == null || m.decl() != want) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(BuiltInRegistries.BLOCK.getKey(b));
        }
        return sb.toString();
    }

    /** 모든 블록(등록 이름, 등록 순). */
    public static String allBlocks() {
        StringBuilder sb = new StringBuilder();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (sb.length() > 0) sb.append(',');
            sb.append(BuiltInRegistries.BLOCK.getKey(b));
        }
        return sb.toString();
    }

    /**
     * 받는 쪽(블록 이름 또는 "-")의 멤버를 stateBlocks(쉼표로 이은 블록 이름)의 모든 상태로 부른다. 상태가 아닌 인자: 정수는 INTS 하나씩,
     * 참거짓은 둘 다, 그 밖 참조는 neutral(위치·중립 지도 Proxy·null). 지도 밖 읽음은 "UNMODELED:…". 줄마다 "입력\t결과".
     */
    public static String run(String owner, String name, String desc, String receiver, String stateBlocks) throws Exception {
        Class<?> oc = Class.forName(owner, false, LOADER);
        Found m = find(oc, name, desc);
        if (m == null) return "NOMEMBER";
        Object self = receiver.equals("-") ? null : block(receiver);
        Class<?>[] ps = m.params();
        int prim = -1;
        for (int i = 0; i < ps.length; i++) if (ps[i] == int.class || ps[i] == boolean.class) prim = i;
        StringBuilder out = new StringBuilder();
        for (String key : stateBlocks.split(",")) {
            for (Object st : states(block(key))) {
                BlockState s = (BlockState) st;
                Object[] vals = prim < 0 ? new Object[] {null} : ps[prim] == int.class ? new Object[] {0, 1, 7, 15} : new Object[] {false, true};
                for (Object pv : vals) {
                    Object[] args = new Object[ps.length];
                    for (int i = 0; i < ps.length; i++) args[i] = ps[i] == BlockState.class ? s : i == prim ? pv : neutral(ps[i], s);
                    String r;
                    try {
                        r = canon(m.invoke(self, args));
                    } catch (Throwable e) {
                        r = e instanceof Unmodeled u ? "UNMODELED:" + u.getMessage() : "THREW:" + e.getClass().getName();
                    }
                    out.append(stateKey(s)).append(prim < 0 ? "" : "/" + pv).append('\t').append(r).append('\n');
                }
            }
        }
        return out.toString();
    }

    /**
     * 받는 쪽 블록에 새 상태 정의 짓는 이를 주고 멤버(createBlockStateDefinition 꼴)를 부른 뒤 짓는 이에 든 속성을 지도 순서대로 적는다.
     * 같은 짓는 이에 한 번 더 불러 그 결과(중복 속성 예외의 종류·문구)도 적는다. 줄마다 "열쇠\t값". 멤버는 가상 호출이 아니라 그 선언 그대로
     * 부른다(하위 클래스가 덮어쓰고 super 로만 부르는 선언도 그 선언의 몸통을 잰다).
     */
    public static String define(String owner, String name, String desc, String receiver) throws Exception {
        Found m = find(Class.forName(owner, false, LOADER), name, desc);
        if (m == null) return "NOMEMBER";
        java.lang.invoke.MethodHandle h = java.lang.invoke.MethodHandles.privateLookupIn(m.decl(), java.lang.invoke.MethodHandles.lookup())
                .findSpecial(m.decl(), name, m.type(), m.decl());
        Block b = block(receiver);
        StateDefinition.Builder<Block, BlockState> builder = new StateDefinition.Builder<>(b);
        StringBuilder out = new StringBuilder();
        out.append("first\t").append(invokeOnce(h, b, builder)).append('\n');
        out.append(describe(builder));
        out.append("again\t").append(invokeOnce(h, b, builder)).append('\n');
        return out.toString();
    }

    /** 짓는 이에 든 속성(지도 순서): 줄마다 "propI\t열쇠 속성클래스 이름 값클래스 값|값…". */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static String describe(StateDefinition.Builder<Block, BlockState> builder) throws Exception {
        StringBuilder out = new StringBuilder();
        java.lang.reflect.Field f = StateDefinition.Builder.class.getDeclaredField("properties");
        f.setAccessible(true);
        int i = 0;
        for (Map.Entry<String, Property<?>> e : ((Map<String, Property<?>>) f.get(builder)).entrySet()) {
            Property p = e.getValue();
            StringBuilder vs = new StringBuilder();
            for (Object v : p.getPossibleValues()) vs.append(vs.length() == 0 ? "" : "|").append(p.getName((Comparable) v));
            out.append("prop").append(i++).append('\t').append(e.getKey()).append(' ').append(p.getClass().getName()).append(' ').append(p.getName())
                    .append(' ').append(p.getValueClass().getName()).append(' ').append(vs).append('\n');
        }
        return out.toString();
    }

    static String invokeOnce(java.lang.invoke.MethodHandle h, Object self, Object arg) {
        try {
            return canon(h.invoke(self, arg));
        } catch (Throwable e) {
            return "THREW:" + e.getClass().getName() + ":" + e.getMessage();
        }
    }

    /** 소유 클래스의 인스턴스인 블록(등록 이름, 등록 순) — 선언에 가상 호출로는 닿지 않고 하위 클래스의 super 로만 닿을 때 쓴다. */
    public static String instances(String owner) throws Exception {
        Class<?> want = Class.forName(owner, false, LOADER);
        StringBuilder sb = new StringBuilder();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (!want.isInstance(b)) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(BuiltInRegistries.BLOCK.getKey(b));
        }
        return sb.toString();
    }

    static final BlockPos HERE = new BlockPos(0, 64, 0);

    /**
     * 상태가 아닌 참조 인자: 블록 위치는 HERE, net.minecraft 인터페이스(BlockGetter 류·CollisionContext 등)는 중립 지도를 보는 Proxy, 그 밖은 null.
     * Proxy 는 지도 모형에 있는 것(위치 하나의 블록 상태·유체 상태)만 답하고, 기본 메서드는 그 인터페이스의 몸통 그대로, 나머지는 곧바로 던진다(Unmodeled).
     */
    static Object neutral(Class<?> t, BlockState here) {
        if (t == BlockPos.class) return HERE;
        if (!t.isInterface() || !t.getName().startsWith("net.minecraft.")) return null;
        return java.lang.reflect.Proxy.newProxyInstance(t.getClassLoader(), new Class<?>[] {t}, (proxy, m, a) -> {
            String n = m.getName();
            if (m.getDeclaringClass() == Object.class) {
                return switch (n) {
                    case "equals" -> proxy == a[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "neutral " + t.getSimpleName();
                };
            }
            if (a != null && a.length == 1 && a[0] instanceof BlockPos p) {
                if (n.equals("getBlockState") && m.getReturnType() == BlockState.class) return stateAt(p, here);
                if (n.equals("getFluidState") && m.getReturnType() == FluidState.class) return stateAt(p, here).getFluidState();
            }
            if (m.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, m, a);
            throw new Unmodeled(t.getSimpleName() + "." + n);
        });
    }

    /** 중립 지도 Proxy 되짚기: BlockGetter 로 만든 Proxy 의 답(지도 세 자리·유체·지도 밖 메서드). 두 쪽이 같고 정답기가 아는 글이어야 한다. */
    public static String neutralCheck() throws Exception {
        Class<?> g = Class.forName("net.minecraft.world.level.BlockGetter", false, LOADER);
        Object p = neutral(g, block("minecraft:oak_log").defaultBlockState());
        StringBuilder out = new StringBuilder();
        for (BlockPos at : new BlockPos[] {HERE, HERE.below(), HERE.above()}) out.append(canon(g.getMethod("getBlockState", BlockPos.class).invoke(p, at))).append(';');
        Object fluid = g.getMethod("getFluidState", BlockPos.class).invoke(p, HERE);
        out.append(fluid.getClass().getMethod("isEmpty").invoke(fluid)).append(';');
        try {
            out.append(g.getMethod("getBlockEntity", BlockPos.class).invoke(p, HERE));
        } catch (java.lang.reflect.InvocationTargetException e) {
            out.append(e.getCause() instanceof Unmodeled u ? "UNMODELED:" + u.getMessage() : "THREW:" + e.getCause().getClass().getName());
        }
        return out.toString();
    }

    /** 빈 모양·꽉 찬 블록 상수의 상자 좌표(두 쪽을 한 번 견준다 — 정준 글이 shape:EMPTY/BLOCK 로 객체만 보므로 값도 같은지). */
    public static String constantBoxes() {
        return boxes(Shapes.empty()) + "|" + boxes(Shapes.block());
    }

    /** 중립 지도: HERE 는 받은 상태, 바로 아래는 돌, 나머지는 공기. */
    static BlockState stateAt(BlockPos p, BlockState here) {
        if (p.equals(HERE)) return here;
        if (p.equals(HERE.below())) return block("minecraft:stone").defaultBlockState();
        return block("minecraft:air").defaultBlockState();
    }

    /** 지도 모형에 없는 메서드가 불림 — 이 던짐이 나온 입력이 있으면 그 멤버는 증명 없음. */
    public static final class Unmodeled extends RuntimeException {
        Unmodeled(String what) {
            super(what);
        }
    }

    static Block block(String key) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
        if (b == null || !BuiltInRegistries.BLOCK.getKey(b).toString().equals(key)) throw new IllegalArgumentException("no block " + key);
        return b;
    }

    static java.util.List<?> states(Block b) throws Exception {
        Object def = b.getStateDefinition();
        return (java.util.List<?>) def.getClass().getMethod("getPossibleStates").invoke(def);
    }

    /** 상태 표기: 블록 이름 + 속성 이름순 "이름=값". */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static String stateKey(BlockState s) {
        java.util.TreeMap<String, String> props = new java.util.TreeMap<>();
        for (Map.Entry<Property<?>, Comparable<?>> e : s.getValues().entrySet()) {
            Property p = e.getKey();
            props.put(p.getName(), p.getName((Comparable) e.getValue()));
        }
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()) + props.toString();
    }

    static String canon(Object v) {
        if (v == null) return "null";
        if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte) return v.toString();
        if (v instanceof Float f) return "f" + Float.floatToIntBits(f);
        if (v instanceof Double d) return "d" + Double.doubleToLongBits(d);
        if (v instanceof String s) return "\"" + s + "\"";
        if (v instanceof Enum<?> e) return e.getDeclaringClass().getName() + "." + e.name();
        if (v instanceof BlockState s) return "state:" + stateKey(s);
        if (v instanceof Block b) return "block:" + BuiltInRegistries.BLOCK.getKey(b);
        if (v instanceof VoxelShape vs) return vs == Shapes.empty() ? "shape:EMPTY" : vs == Shapes.block() ? "shape:BLOCK" : "shape:" + boxes(vs);
        return OPAQUE;
    }

    /** 찾은 메서드: 핸들(가상 호출 — 정적이면 정적), 선언 클래스, 정적인가, 형식. */
    record Found(java.lang.invoke.MethodHandle h, Class<?> decl, boolean isStatic, java.lang.invoke.MethodType type) {
        Class<?>[] params() { return type.parameterArray(); }

        Object invoke(Object self, Object[] args) throws Throwable {
            if (isStatic) return h.invokeWithArguments(args);
            Object[] all = new Object[args.length + 1];
            all[0] = self;
            System.arraycopy(args, 0, all, 1, args.length);
            return h.invokeWithArguments(all);
        }
    }

    /**
     * 이름·서술자가 같은 메서드 — c 에서 가상 호출이 닿는 선언(정적이면 위로 처음 선언한 클래스). 메서드 핸들로 그 멤버 하나만 찾는다:
     * 리플렉션 목록(getDeclaredMethods)은 shim 클래스에 합친 Paper 멤버의 형식(없는 라이브러리)까지 풀다 실패한다.
     * findVirtual 은 클래스 사슬에 선언이 없으면 인터페이스 default 메서드도 찾는다 — 그때 decl 은 그 인터페이스다(받는 쪽 판정에서 소유 클래스와 다르게 나온다).
     */
    static Found find(Class<?> c, String name, String desc) {
        java.lang.invoke.MethodType t;
        try {
            t = java.lang.invoke.MethodType.fromMethodDescriptorString(desc, LOADER);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                java.lang.invoke.MethodHandles.Lookup lk = java.lang.invoke.MethodHandles.privateLookupIn(k, java.lang.invoke.MethodHandles.lookup());
                try {
                    java.lang.invoke.MethodHandle h = lk.findStatic(k, name, t);
                    return new Found(h, lk.revealDirect(h).getDeclaringClass(), true, t);
                } catch (NoSuchMethodException | IllegalAccessException e) {   // 정적이 아니면 findStatic 은 IllegalAccessException
                    java.lang.invoke.MethodHandle h = lk.findVirtual(k, name, t);
                    return new Found(h, lk.revealDirect(h).getDeclaringClass(), false, t);
                }
            } catch (NoSuchMethodException | IllegalAccessException e) {
                // 이 클래스에서 안 보임(위의 private 등) — 위로
            }
        }
        return null;
    }
}
