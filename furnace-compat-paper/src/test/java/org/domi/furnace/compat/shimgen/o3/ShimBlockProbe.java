package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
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
        boolean anyProxy = false;
        for (int i = 0; i < ps.length; i++) {
            if (ps[i] == int.class || ps[i] == boolean.class) prim = i;
            if (ps[i].isInterface() && ps[i].getName().startsWith("net.minecraft.")) anyProxy = true;
        }
        int worlds = anyProxy ? WORLDS.length : 1;   // 중립 지도를 받는 멤버만 지도 판마다
        StringBuilder out = new StringBuilder();
        for (String key : stateBlocks.split(",")) {
            // "이름^" 은 그 블록의 기본 상태만(태그 읽기 줄이 받는 쪽 밖의 블록 상태를 넣어 보는 입력)
            boolean defaultOnly = key.endsWith("^");
            Block kb = block(defaultOnly ? key.substring(0, key.length() - 1) : key);
            for (Object st : defaultOnly ? java.util.List.of(kb.defaultBlockState()) : states(kb)) {
                BlockState s = (BlockState) st;
                Object[] vals = prim < 0 ? new Object[] {null} : ps[prim] == int.class ? new Object[] {0, 1, 7, 15} : new Object[] {false, true};
                for (int w = 0; w < worlds; w++) {
                    for (Object pv : vals) {
                        Object[] args = new Object[ps.length];
                        for (int i = 0; i < ps.length; i++) args[i] = ps[i] == BlockState.class ? s : i == prim ? pv : neutral(ps[i], s, w);
                        String r;
                        try {
                            r = canon(m.invoke(self, args));
                        } catch (Throwable e) {
                            r = e instanceof Unmodeled u ? "UNMODELED:" + u.getMessage() : "THREW:" + e.getClass().getName();
                        }
                        out.append(stateKey(s)).append(anyProxy ? "@w" + w : "").append(prim < 0 ? "" : "/" + pv).append('\t').append(r).append('\n');
                    }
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
    static Object neutral(Class<?> t, BlockState here, int world) {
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
                if (n.equals("getBlockState") && m.getReturnType() == BlockState.class) return stateAt(p, here, world);
                if (n.equals("getFluidState") && m.getReturnType() == FluidState.class) return stateAt(p, here, world).getFluidState();
            }
            if (m.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, m, a);
            throw new Unmodeled(t.getSimpleName() + "." + n);
        });
    }

    /**
     * 중립 지도 Proxy 되짚기: 지도 판마다 BlockGetter Proxy 의 답(그 자리·아래·위·북·남·동·서·두 칸 위, 아래의 유체가 빈가)과 지도 밖 메서드 던짐.
     * 두 쪽이 같고 정답기가 아는 글이어야 한다(지도를 넓히면 이 글과 정답기의 기대 글을 함께 넓힌다). 판은 줄로 나눈다.
     */
    public static String neutralCheck() throws Exception {
        Class<?> g = Class.forName("net.minecraft.world.level.BlockGetter", false, LOADER);
        StringBuilder out = new StringBuilder();
        for (int w = 0; w < WORLDS.length; w++) {
            Object p = neutral(g, block("minecraft:oak_log").defaultBlockState(), w);
            for (BlockPos at : new BlockPos[] {HERE, HERE.below(), HERE.above(), HERE.north(), HERE.south(), HERE.east(), HERE.west(), HERE.above().above()}) {
                out.append(canon(g.getMethod("getBlockState", BlockPos.class).invoke(p, at))).append(';');
            }
            Object fluid = g.getMethod("getFluidState", BlockPos.class).invoke(p, HERE.below());
            out.append(fluid.getClass().getMethod("isEmpty").invoke(fluid)).append(';');
            try {
                out.append(g.getMethod("getBlockEntity", BlockPos.class).invoke(p, HERE));
            } catch (java.lang.reflect.InvocationTargetException e) {
                out.append(e.getCause() instanceof Unmodeled u ? "UNMODELED:" + u.getMessage() : "THREW:" + e.getCause().getClass().getName());
            }
            out.append('\n');
        }
        return out.toString();
    }

    /** 빈 모양·꽉 찬 블록 상수의 상자 좌표(두 쪽을 한 번 견준다 — 정준 글이 shape:EMPTY/BLOCK 로 객체만 보므로 값도 같은지). */
    public static String constantBoxes() {
        return boxes(Shapes.empty()) + "|" + boxes(Shapes.block());
    }

    /**
     * 블록 상태 캐시 값 되짚기(감싸개 필드, 2026-12-05): 모든 블록의 모든 상태(등록 순)마다 getCollisionShape(level, pos) 상자·isCollisionShapeFullBlock·
     * isFaceSturdy(지지 종류×방향 비트)·isRedstoneConductor·다른 세 칸의 충돌 모양을 중립 지도(판 0)에서 읽는다. 지도 밖을 읽으면 그 칸만 "UNMODELED:…". 줄마다 "상태\t값;값;값;값;값".
     */
    public static String cacheValues() throws Exception {
        Class<?> g = Class.forName("net.minecraft.world.level.BlockGetter", false, LOADER);
        StringBuilder out = new StringBuilder();
        for (String key : allBlocks().split(",")) {
            for (BlockState s : block(key).getStateDefinition().getPossibleStates()) {
                net.minecraft.world.level.BlockGetter level = (net.minecraft.world.level.BlockGetter) neutral(g, s, 0);
                out.append(canon(s)).append('\t')
                        .append(cell(() -> boxes(s.getCollisionShape(level, HERE)))).append(';')
                        .append(cell(() -> s.isCollisionShapeFullBlock(level, HERE))).append(';')
                        .append(cell(() -> {
                            int bits = 0;
                            for (net.minecraft.world.level.block.SupportType t : net.minecraft.world.level.block.SupportType.values()) {
                                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                                    if (s.isFaceSturdy(level, HERE, d, t)) bits |= 1 << (t.ordinal() * 6 + d.ordinal());
                                }
                            }
                            return bits;
                        })).append(';')
                        .append(cell(() -> s.isRedstoneConductor(level, HERE))).append(';')
                        .append(cell(() -> {   // 칸마다 다른 어긋남(대나무·뾰족한 점적석): 원점과 씨앗이 다른 세 칸의 충돌 모양
                            StringBuilder b = new StringBuilder();
                            for (BlockPos at : OFFSET_PROBES) b.append(boxes(s.getCollisionShape(level, at))).append('|');
                            return b.toString();
                        })).append('\n');
            }
        }
        return out.toString();
    }

    static final BlockPos[] OFFSET_PROBES = {new BlockPos(3, 64, 7), new BlockPos(-11, 70, 5), new BlockPos(29, 64, -17)};

    /**
     * 블록 정의 인자 필드 되짚기(2026-12-05): 블록마다(등록 순) 그 필드를 읽는 바닐라 접근자 type()·getType()·getAge() 가 있으면 값의 이름
     * (레코드 name()·StringRepresentable getSerializedName()). 접근자 없는 블록은 줄에 "-". 줄마다 "블록\t클래스\t값".
     */
    public static String typedFields() throws Exception {
        StringBuilder out = new StringBuilder();
        for (String key : allBlocks().split(",")) {
            Block b = block(key);
            java.lang.reflect.Method get = null;
            for (Class<?> c = b.getClass(); get == null && c != null && c != Block.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                    if (m.getParameterCount() == 0 && !java.lang.reflect.Modifier.isStatic(m.getModifiers()) && !m.isSynthetic()
                            && (m.getName().equals("type") || m.getName().equals("getType") || m.getName().equals("getAge"))) get = m;
                }
            }
            final java.lang.reflect.Method g = get;
            out.append(key).append('\t').append(b.getClass().getSimpleName()).append('\t').append(g == null ? "-" : cell(() -> {
                try {
                    g.setAccessible(true);
                    Object v = g.invoke(b);
                    for (String n : new String[] {"getSerializedName", "name"}) {
                        try {
                            java.lang.reflect.Method m = v.getClass().getMethod(n);
                            m.setAccessible(true);
                            return g.getName() + "=" + m.invoke(v);
                        } catch (NoSuchMethodException next) {
                            // 다음 이름
                        }
                    }
                    return g.getName() + "=" + v;
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    /**
     * 통계 되짚기(통계 계층, 2026-12-05): Stats 의 공개 정적 필드(이름 순)마다 — 이름 열쇠면 CUSTOM 통계의 이름·값·format(123456)·같음(다시 꺼낸 것과),
     * 통계 종류면 그 종류가 쓰는 레지스트리 이름. 컴파일 쪽에 Stats 가 없을 수 있어 모두 반사로. 줄마다 "필드\t값".
     */
    public static String stats() throws Exception {
        Class<?> stats = Class.forName("net.minecraft.stats.Stats", true, LOADER);
        Object custom = stats.getField("CUSTOM").get(null);
        java.lang.reflect.Method get = null;
        for (java.lang.reflect.Method m : custom.getClass().getMethods()) if (m.getName().equals("get") && m.getParameterCount() == 1) get = m;
        java.util.List<java.lang.reflect.Field> fields = new java.util.ArrayList<>();
        for (java.lang.reflect.Field f : stats.getFields()) if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) fields.add(f);
        fields.sort(java.util.Comparator.comparing(java.lang.reflect.Field::getName));
        StringBuilder out = new StringBuilder();
        for (java.lang.reflect.Field f : fields) {
            final java.lang.reflect.Method g = get;
            out.append(f.getName()).append('\t').append(cell(() -> {
                try {
                    Object v = f.get(null);
                    if (v instanceof net.minecraft.resources.ResourceLocation rl) {
                        Object stat = g.invoke(custom, rl);
                        Class<?> sc = stat.getClass();
                        return rl + " " + sc.getMethod("getName").invoke(stat) + " " + sc.getMethod("getValue").invoke(stat) + " "
                                + sc.getMethod("format", int.class).invoke(stat, 123456) + " " + stat.equals(g.invoke(custom, rl));
                    }
                    Object reg = v.getClass().getMethod("getRegistry").invoke(v);
                    Object key = reg.getClass().getMethod("key").invoke(reg);
                    return "type " + key.getClass().getMethod("location").invoke(key);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    /**
     * 블록 소리 종류 되짚기(BlockBehaviour.soundType, 2026-12-05): 블록마다(등록 순) 기본 상태의 getSoundType() 이 가리키는 SoundType 상수 이름
     * (신원으로 찾는다 — 바닐라 몸통이 == 로 견준다). 줄마다 "블록\t상수".
     */
    public static String soundTypes() throws Exception {
        Class<?> st = Class.forName("net.minecraft.world.level.block.SoundType", true, LOADER);
        java.util.Map<Object, String> names = new java.util.IdentityHashMap<>();
        for (java.lang.reflect.Field f : st.getFields()) if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == st) names.putIfAbsent(f.get(null), f.getName());
        StringBuilder out = new StringBuilder();
        for (String key : allBlocks().split(",")) {
            Block b = block(key);
            out.append(key).append('\t').append(cell(() -> {
                try {
                    java.lang.reflect.Method m = b.defaultBlockState().getClass().getMethod("getSoundType");
                    return names.getOrDefault(m.invoke(b.defaultBlockState()), "?");
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    /**
     * 갑옷 아이템(1.21.3): 갑옷은 입는 칸 컴포넌트가 정한다 — 아이템 레지스트리(등록 순)에서 equippable 이 있는 것마다 칸과 겉모습 이름.
     * 줄마다 "아이템\t칸 겉모습".
     */
    public static String armorItems() throws Exception {
        StringBuilder out = new StringBuilder();
        @SuppressWarnings("unchecked")
        var kind = (net.minecraft.core.component.DataComponentType<Object>) net.minecraft.core.component.DataComponents.class.getField("EQUIPPABLE").get(null);
        for (Object item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            Object worn = ((net.minecraft.world.item.Item) item).components().get(kind);
            if (worn == null) continue;
            out.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey((net.minecraft.world.item.Item) item)).append('\t')
                    .append(worn.getClass().getMethod("slot").invoke(worn)).append(' ').append(worn.getClass().getMethod("assetId").invoke(worn)).append('\n');
        }
        return out.toString();
    }

    /**
     * 블록 코덱 되짚기(12-05): 블록마다 codec()(가장 가까운 선언을 찾아 부른다 — protected) 의 필드 이름(MapCodec.keys, JsonOps, 정렬).
     * 하위 블록 생성자를 참조하는 정적 CODEC 값이 두 쪽 같은지 본다.
     */
    public static String codecKeys() throws Exception {
        Class<?> opsType = Class.forName("com.mojang.serialization.DynamicOps", true, LOADER);
        Object json = Class.forName("com.mojang.serialization.JsonOps", true, LOADER).getField("INSTANCE").get(null);
        java.lang.reflect.Method keys = Class.forName("com.mojang.serialization.MapCodec", true, LOADER).getMethod("keys", opsType);
        StringBuilder out = new StringBuilder();
        for (Object b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            out.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey((Block) b)).append('\t').append(cell(() -> {
                java.lang.reflect.Method codec = null;
                for (Class<?> c = b.getClass(); c != null && codec == null; c = c.getSuperclass()) {
                    for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                        if (m.getName().equals("codec") && m.getParameterCount() == 0 && !java.lang.reflect.Modifier.isAbstract(m.getModifiers()) && !m.isBridge()) codec = m;
                    }
                }
                if (codec == null) return "NO-CODEC";
                codec.setAccessible(true);
                try {
                    Object c = codec.invoke(b);
                    return ((java.util.stream.Stream<?>) keys.invoke(c, json)).map(String::valueOf).sorted().collect(java.util.stream.Collectors.joining(","));
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    /**
     * 블록 속성 묶음 되짚기(12-05): 블록마다 properties() 의 필드(이름 순, 반사) — 값 필드는 글로(소리 종류는 SoundType 상수 이름, 기능 집합은 바닐라 집합인가),
     * 함수 필드는 상태마다 적용한 값(지도 색 번호, 빛, 술어는 빈 세계 원점, 생성 가능은 몹 다섯, 어긋남은 탐침 위치 셋). 줄마다 "블록\t필드=값;…".
     */
    public static String blockProperties() throws Exception {
        Class<?> props = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$Properties", true, LOADER);
        Class<?> getterType = Class.forName("net.minecraft.world.level.BlockGetter", true, LOADER);
        Object empty = Class.forName("net.minecraft.world.level.EmptyBlockGetter", true, LOADER).getField("INSTANCE").get(null);
        Class<?> sound = Class.forName("net.minecraft.world.level.block.SoundType", true, LOADER);
        Class<?> entityType = Class.forName("net.minecraft.world.entity.EntityType", true, LOADER);
        Object vanillaSet = Class.forName("net.minecraft.world.flag.FeatureFlags", true, LOADER).getField("VANILLA_SET").get(null);
        java.util.List<Object> mobs = new java.util.ArrayList<>();
        for (String m : new String[] {"ZOMBIE", "OCELOT", "PARROT", "POLAR_BEAR", "BLAZE"}) mobs.add(entityType.getField(m).get(null));
        java.util.List<java.lang.reflect.Field> fields = new java.util.ArrayList<>();
        for (java.lang.reflect.Field f : props.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            fields.add(f);
        }
        fields.sort(java.util.Comparator.comparing(java.lang.reflect.Field::getName));
        java.lang.reflect.Method getProps = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour", true, LOADER).getMethod("properties");
        StringBuilder out = new StringBuilder();
        for (Object b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            out.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey((Block) b)).append('\t').append(cell(() -> {
                Object p;
                try {
                    p = getProps.invoke(b);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
                java.util.List<?> states = states((Block) b);
                StringBuilder line = new StringBuilder();
                for (java.lang.reflect.Field f : fields) {
                    Object v = f.get(p);
                    line.append(f.getName()).append('=').append(cell(() -> propertyValue(v, states, empty, getterType, sound, mobs, vanillaSet))).append(';');
                }
                return line;
            })).append('\n');
        }
        return out.toString();
    }

    static String propertyValue(Object v, java.util.List<?> states, Object empty, Class<?> getterType, Class<?> sound, java.util.List<Object> mobs, Object vanillaSet) throws Exception {
        if (v == null) return "null";
        if (v instanceof Enum<?> e) return e.name();
        if (v instanceof Number || v instanceof Boolean) return String.valueOf(v);
        if (sound.isInstance(v)) {
            for (java.lang.reflect.Field c : sound.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(c.getModifiers()) && c.get(null) == v) return c.getName();
            }
            return "SOUND?";
        }
        if (v.getClass().getName().equals("net.minecraft.world.flag.FeatureFlagSet")) return v.equals(vanillaSet) ? "VANILLA_SET" : "OTHER";
        if (v.getClass().getName().equals("net.minecraft.resources.ResourceKey")) return String.valueOf(v);
        Class<?> fn = null;
        for (Class<?> i : v.getClass().getInterfaces()) if (i.getName().startsWith("java.util.function.") || i.getName().startsWith("net.minecraft.")) fn = i;
        if (fn == null) return "?" + v.getClass().getName();
        java.lang.reflect.Method sam = null;
        for (java.lang.reflect.Method m : fn.getMethods()) if (java.lang.reflect.Modifier.isAbstract(m.getModifiers())) sam = m;
        sam.setAccessible(true);
        String fnName = fn.getName();   // 껍데기 중첩 클래스는 getSimpleName 이 바깥 이름을 달고 나온다 — 마지막 $ 뒤로 견준다
        StringBuilder s = new StringBuilder(fnName.substring(Math.max(fnName.lastIndexOf('.'), fnName.lastIndexOf('$')) + 1)).append(':');
        if (fnName.equals("net.minecraft.resources.DependantName")) {   // 블록 이름에서 나오는 값(번역 열쇠·전리품 표)
            Block block = (Block) states.get(0).getClass().getMethod("getBlock").invoke(states.get(0));
            return s.append(sam.invoke(v, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getResourceKey(block).orElseThrow())).toString();
        }
        for (Object st : states) {
            int n = sam.getParameterCount();
            if (n == 1) {
                Object r = sam.invoke(v, st);
                if (r != null && r.getClass().getName().equals("net.minecraft.world.level.material.MapColor")) r = r.getClass().getField("id").get(r);
                s.append(r);
            } else if (n == 3 && sam.getReturnType() == boolean.class) {
                Object r = sam.invoke(v, st, empty, BlockPos.ZERO);
                s.append(r instanceof Boolean x ? (x ? '1' : '0') : String.valueOf(r));
            } else if (n == 2) {   // 어긋남 함수(1.21.3 부터 세계 없이 자리만 받는다)
                for (BlockPos q : OFFSET_PROBES) s.append(sam.invoke(v, st, q)).append('/');
            } else {
                for (Object mob : mobs) s.append((Boolean) sam.invoke(v, st, empty, BlockPos.ZERO, mob) ? '1' : '0');
            }
            s.append(',');
        }
        return s.toString();
    }

    /** 상태 어긋남·블록 기능 집합 되짚기(12-05): 블록마다 기본 상태의 hasOffsetFunction·getOffset(빈 세계, 탐침 위치 셋)과 requiredFeatures 가 바닐라 집합인가. */
    public static String stateOffsets() throws Exception {
        Object vanillaSet = Class.forName("net.minecraft.world.flag.FeatureFlags", true, LOADER).getField("VANILLA_SET").get(null);
        Class<?> base = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase", true, LOADER);
        java.lang.reflect.Method has = base.getMethod("hasOffsetFunction");
        java.lang.reflect.Method off = base.getMethod("getOffset", BlockPos.class);
        java.lang.reflect.Method feats = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour", true, LOADER).getMethod("requiredFeatures");
        StringBuilder out = new StringBuilder();
        for (Object b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            Object st = ((Block) b).defaultBlockState();
            out.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey((Block) b)).append('\t').append(cell(() -> {
                try {
                    StringBuilder s = new StringBuilder().append(has.invoke(st)).append(' ');
                    for (BlockPos q : OFFSET_PROBES) s.append(off.invoke(st, q)).append('/');
                    return s.append(' ').append(feats.invoke(b).equals(vanillaSet) ? "VANILLA_SET" : "OTHER");
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    /**
     * 블록·아이템 생성자가 정하는 값(12-20, NmsBlockFields·NmsItemFields 리다이렉트와 정적 표): 꽃의 수상한 스튜 효과, 경험치 범위, 끈끈이 피스톤, 가마솥 날씨,
     * 화분 내용물 표, 감염 블록 숙주, 색별 염료. 공개 접근자가 있으면 그것으로, 없으면 {@link #ctorField} 로 읽는다. 줄마다 "이름\t값".
     */
    public static String ctorParamFields() throws Exception {
        StringBuilder out = new StringBuilder();
        Class<?> flower = Class.forName("net.minecraft.world.level.block.FlowerBlock", true, LOADER);
        Class<?> xp = Class.forName("net.minecraft.world.level.block.DropExperienceBlock", true, LOADER);
        Class<?> piston = Class.forName("net.minecraft.world.level.block.piston.PistonBaseBlock", true, LOADER);
        Class<?> cauldron = Class.forName("net.minecraft.world.level.block.LayeredCauldronBlock", true, LOADER);
        Class<?> pot = Class.forName("net.minecraft.world.level.block.FlowerPotBlock", true, LOADER);
        Class<?> infested = Class.forName("net.minecraft.world.level.block.InfestedBlock", true, LOADER);
        java.lang.reflect.Method stew = flower.getMethod("getSuspiciousEffects");
        java.lang.reflect.Method compatible = infested.getMethod("isCompatibleHostBlock", BlockState.class);
        java.lang.reflect.Method infestedOf = infested.getMethod("infestedStateByHost", BlockState.class);
        for (Object o : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            Block b = (Block) o;
            String key = String.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b));
            if (flower.isInstance(b)) out.append(key).append("\tstew=").append(cell(() -> {
                StringBuilder s = new StringBuilder();
                Object effects = stew.invoke(b);
                for (Object e : (java.util.List<?>) effects.getClass().getMethod("effects").invoke(effects)) {
                    Object holder = e.getClass().getMethod("effect").invoke(e);
                    s.append(holder.getClass().getMethod("unwrapKey").invoke(holder)).append('*').append(e.getClass().getMethod("duration").invoke(e)).append(' ');
                }
                return s;
            })).append('\n');
            if (xp.isInstance(b)) out.append(key).append("\txp=").append(cell(() -> {
                Object p = ctorField(b, xp, "xpRange", "xpRange");
                return p.getClass().getSimpleName() + "[" + p.getClass().getMethod("getMinValue").invoke(p) + ".." + p.getClass().getMethod("getMaxValue").invoke(p) + "]";
            })).append('\n');
            if (piston.isInstance(b)) out.append(key).append("\tsticky=").append(cell(() -> ctorField(b, piston, "isSticky", "pistonSticky"))).append('\n');
            if (cauldron.isInstance(b)) out.append(key).append("\tprecipitation=").append(cell(() -> ((Enum<?>) ctorField(b, cauldron, "precipitationType", "precipitation")).name())).append('\n');
            BlockState st = b.defaultBlockState();
            out.append(key).append("\tinfested=").append(cell(() -> {
                try {
                    return compatible.invoke(null, st) + " " + ((Boolean) compatible.invoke(null, st) ? infestedOf.invoke(null, st) : "-");
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        java.lang.reflect.Field potted = pot.getDeclaredField("POTTED_BY_CONTENT");
        potted.setAccessible(true);
        java.util.TreeSet<String> pots = new java.util.TreeSet<>();
        for (var e : ((java.util.Map<?, ?>) potted.get(null)).entrySet()) pots.add(e.getKey() + "->" + e.getValue());
        out.append("POTTED_BY_CONTENT\t").append(pots).append('\n');
        Class<?> dyeItem = Class.forName("net.minecraft.world.item.DyeItem", true, LOADER);
        Class<?> dyeColor = Class.forName("net.minecraft.world.item.DyeColor", true, LOADER);
        java.lang.reflect.Method byColor = dyeItem.getMethod("byColor", dyeColor);
        for (Object c : dyeColor.getEnumConstants()) out.append("dye ").append(((Enum<?>) c).name()).append('\t').append(cell(() -> byColor.invoke(null, c))).append('\n');
        Class<?> items = Class.forName("net.minecraft.world.item.Items", true, LOADER);
        Class<?> itemLike = Class.forName("net.minecraft.world.level.ItemLike", true, LOADER);
        Object like = java.lang.reflect.Array.newInstance(itemLike, 3);
        java.lang.reflect.Array.set(like, 0, items.getField("DIRT").get(null));
        java.lang.reflect.Array.set(like, 1, items.getField("STONE").get(null));
        java.lang.reflect.Array.set(like, 2, items.getField("OAK_PLANKS").get(null));
        Class<?> ingredient = Class.forName("net.minecraft.world.item.crafting.Ingredient", true, LOADER);
        Object ing = ingredient.getMethod("of", like.getClass()).invoke(null, like);
        out.append("stackingIds\t").append(cell(() -> {   // 1.21.3 부터 쌓기 번호 대신 아이템 손잡이 목록
            java.util.List<Object> names = new java.util.ArrayList<>();
            for (Object h : ((java.util.stream.Stream<?>) ingredient.getMethod("items").invoke(ing)).toList()) names.add(h.getClass().getMethod("getRegisteredName").invoke(h));
            return names;
        })).append('\n');
        return out.toString();
    }

    /** shim 쪽: 리다이렉트된 생성자 필드는 껍데기 필드가 비어 있어 그 리다이렉트 대상(NmsBlockFields)을 그대로 부른다. */
    static Object ctorField(Block b, Class<?> owner, String field, String target) throws Exception {
        for (java.lang.reflect.Method m : Class.forName("org.domi.furnace.compat.nms.NmsBlockFields", true, LOADER).getMethods())
            if (m.getName().equals(target) && m.getParameterCount() == 1) return m.invoke(null, b);
        throw new NoSuchMethodException(target);
    }

    /**
     * 블록 상태가 만들 때 잡아 두는 값(12-20, NmsBlockStateFields 리다이렉트): 상태마다 큰 충돌 모양·악기·부서짐 입자·질식·시야 막음·발광(빈 세계 원점).
     * 줄마다 "상태 번호\t값 …". 두 쪽 다 반사로 불러 같은 몸통을 쓴다.
     */
    public static String stateInitFields() throws Exception {
        Object empty = Class.forName("net.minecraft.world.level.EmptyBlockGetter", true, LOADER).getField("INSTANCE").get(null);
        Class<?> base = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase", true, LOADER);
        Class<?> getter = Class.forName("net.minecraft.world.level.BlockGetter", true, LOADER);
        java.lang.reflect.Method[] plain = {base.getMethod("hasLargeCollisionShape"), base.getMethod("instrument"), base.getMethod("shouldSpawnTerrainParticles")};
        java.lang.reflect.Method[] atOrigin = {base.getMethod("isSuffocating", getter, BlockPos.class), base.getMethod("isViewBlocking", getter, BlockPos.class),
            base.getMethod("emissiveRendering", getter, BlockPos.class)};
        StringBuilder out = new StringBuilder();
        for (Object b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            int i = 0;
            for (Object st : states((Block) b)) {
                out.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey((Block) b)).append('#').append(i++).append('\t').append(cell(() -> {
                    StringBuilder s = new StringBuilder();
                    try {
                        for (java.lang.reflect.Method m : plain) s.append(m.invoke(st)).append(' ');
                        for (java.lang.reflect.Method m : atOrigin) s.append(m.invoke(st, empty, BlockPos.ZERO)).append(' ');
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        return "THREW:" + e.getCause();
                    }
                    return s;
                })).append('\n');
            }
        }
        return out.toString();
    }

    /**
     * 엔티티 종류 고정 값(12-05, NmsEntityTypeFields 리다이렉트·손 설명 메서드): 종류마다 크기·붙는 점·추적·스폰 상자·위험 블록·설명·전리품 표·기능 집합.
     * 두 쪽 다 반사로 불러 같은 몸통을 쓴다.
     */
    public static String entityTypes() throws Exception {
        Class<?> type = Class.forName("net.minecraft.world.entity.EntityType", true, LOADER);
        Class<?> kindType = Class.forName("net.minecraft.world.entity.EntityAttachment", true, LOADER);
        Object vanillaSet = Class.forName("net.minecraft.world.flag.FeatureFlags", true, LOADER).getField("VANILLA_SET").get(null);
        String[] blocks = {"wither_rose", "powder_snow", "sweet_berry_bush", "cactus", "fire", "magma_block", "lava", "stone"};
        StringBuilder out = new StringBuilder();
        for (Object t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            out.append(type.getMethod("getKey", type).invoke(null, t)).append('\t').append(cell(() -> {
                try {
                    Object d = type.getMethod("getDimensions").invoke(t);
                    Class<?> dc = d.getClass();
                    StringBuilder s = new StringBuilder();
                    for (String m : new String[] {"width", "height", "eyeHeight", "fixed"}) s.append(dc.getMethod(m).invoke(d)).append(' ');
                    s.append(type.getMethod("getWidth").invoke(t)).append(' ').append(type.getMethod("getHeight").invoke(t)).append(" att");
                    Object att = dc.getMethod("attachments").invoke(d);
                    java.lang.reflect.Method get = att.getClass().getMethod("getNullable", kindType, int.class, float.class);
                    for (Object k : kindType.getEnumConstants()) {
                        for (int i = 0; i < 4; i++) s.append(' ').append(get.invoke(att, k, i, 0f)).append(get.invoke(att, k, i, 90f));
                    }
                    s.append(" track ").append(type.getMethod("clientTrackingRange").invoke(t)).append(' ').append(type.getMethod("updateInterval").invoke(t));
                    s.append(" spawn ").append(type.getMethod("getSpawnAABB", double.class, double.class, double.class).invoke(t, 1.5, 2.0, -3.25));
                    s.append(" danger");
                    java.lang.reflect.Method danger = type.getMethod("isBlockDangerous", BlockState.class);
                    for (String b : blocks) {
                        Object st = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(ResourceLocation.withDefaultNamespace(b)).defaultBlockState();
                        s.append(' ').append(cell(() -> danger.invoke(t, st)));
                    }
                    s.append(' ').append(type.getMethod("getDescriptionId").invoke(t)).append(' ').append(type.getMethod("toShortString").invoke(t));
                    Object desc = type.getMethod("getDescription").invoke(t);
                    Object contents = desc.getClass().getMethod("getContents").invoke(desc);
                    s.append(' ').append(contents.getClass().getMethod("getKey").invoke(contents));
                    Object loot = type.getMethod("getDefaultLootTable").invoke(t);
                    s.append(' ').append(loot instanceof java.util.Optional<?> o ? String.valueOf(o.orElse(null)) : "?");   // 전리품 표가 없는 종류도 있다
                    return s.append(' ').append(type.getMethod("requiredFeatures").invoke(t).equals(vanillaSet) ? "VANILLA_SET" : "OTHER");
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return "THREW:" + e.getCause();
                }
            })).append('\n');
        }
        return out.toString();
    }

    static String cell(java.util.concurrent.Callable<Object> c) {
        try {
            return String.valueOf(c.call());
        } catch (Unmodeled u) {
            return "UNMODELED:" + u.getMessage();
        } catch (Throwable t) {
            return "THREW:" + t.getClass().getName();
        }
    }

    /**
     * 블록 태그 되짚기: BlockTags 의 공개 태그마다(필드 이름 순 — 반사의 필드 순서는 정해져 있지 않다) 그 태그에 드는 블록(등록 순, 기본 상태의
     * is(태그)). 줄마다 "필드\t블록,…".
     * 바닐라 쪽은 바닐라 jar 의 데이터 팩 태그를 묶은 뒤, shim 쪽은 시험 서버의 태그 — 태그를 읽는 몸통을 견주기 전에 두 쪽 태그가 같은지 본다.
     */
    @SuppressWarnings("unchecked")
    public static String blockTags() throws Exception {
        Class<?> tags = Class.forName("net.minecraft.tags.BlockTags", true, LOADER);
        StringBuilder out = new StringBuilder();
        java.lang.reflect.Field[] fields = tags.getFields();
        java.util.Arrays.sort(fields, java.util.Comparator.comparing(java.lang.reflect.Field::getName));
        for (java.lang.reflect.Field f : fields) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType() != TagKey.class) continue;
            TagKey<Block> t = (TagKey<Block>) f.get(null);
            out.append(f.getName()).append('\t');
            boolean first = true;
            for (Block b : BuiltInRegistries.BLOCK) {
                if (!b.defaultBlockState().is(t)) continue;
                out.append(first ? "" : ",").append(BuiltInRegistries.BLOCK.getKey(b));
                first = false;
            }
            out.append('\n');
        }
        return out.toString();
    }

    /**
     * 중립 지도 판: {아래, 위, 북, 남, 동, 서} 블록(기본 상태). HERE 는 받은 상태, 나머지 자리는 공기. 판 0 은 첫판의 지도(아래 돌)다.
     * 고체·공기·유체·울타리·흙·모래가 위·아래·옆에 고루 오게 골랐다 — 이웃을 읽는 몸통의 답이 판마다 갈리게.
     * 판 5 는 옆 넷이 서로 달라(북만 돌) 방향 속성으로 옆을 고르는 몸통이 방향까지 맞게 읽는지 가른다.
     * 판 6·7 은 아래만·위만 받은 상태("*", 나머지 공기) — 이웃의 태그를 읽는 몸통이 입력 상태마다(모든 블록) 갈리게 하고(정해 둔 블록만으로는
     * 태그 대부분이 늘 거짓), 아래·위를 바꿔 읽는 몸통도 가른다.
     */
    static final String[][] WORLDS = {
        {"minecraft:stone", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air"},
        {"minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air"},
        {"minecraft:water", "minecraft:stone", "minecraft:glass", "minecraft:glass", "minecraft:glass", "minecraft:glass"},
        {"minecraft:dirt", "minecraft:water", "minecraft:oak_fence", "minecraft:oak_fence", "minecraft:oak_fence", "minecraft:oak_fence"},
        {"minecraft:sand", "minecraft:dirt", "minecraft:stone", "minecraft:stone", "minecraft:stone", "minecraft:stone"},
        {"minecraft:air", "minecraft:air", "minecraft:stone", "minecraft:air", "minecraft:air", "minecraft:air"},
        {"*", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air"},
        {"minecraft:air", "*", "minecraft:air", "minecraft:air", "minecraft:air", "minecraft:air"},
    };

    /** 판의 한 칸: "*" 이면 받은 상태, 아니면 그 블록의 기본 상태. */
    static BlockState at(String key, BlockState here) {
        return key.equals("*") ? here : block(key).defaultBlockState();
    }

    static BlockState stateAt(BlockPos p, BlockState here, int world) {
        if (p.equals(HERE)) return here;
        String[] w = WORLDS[world];
        if (p.equals(HERE.below())) return at(w[0], here);
        if (p.equals(HERE.above())) return at(w[1], here);
        if (p.equals(HERE.north())) return at(w[2], here);
        if (p.equals(HERE.south())) return at(w[3], here);
        if (p.equals(HERE.east())) return at(w[4], here);
        if (p.equals(HERE.west())) return at(w[5], here);
        return block("minecraft:air").defaultBlockState();
    }

    /** 지도 모형에 없는 메서드가 불림 — 이 던짐이 나온 입력이 있으면 그 멤버는 증명 없음. */
    public static final class Unmodeled extends RuntimeException {
        Unmodeled(String what) {
            super(what);
        }
    }

    static Block block(String key) {
        Block b = BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse(key));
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
