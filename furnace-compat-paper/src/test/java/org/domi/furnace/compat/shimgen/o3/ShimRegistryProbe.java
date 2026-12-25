package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.nms.NmsBootstrapRegistry;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 레지스트리 정답기의 shim 쪽(12-05 레지스트리 연결). 따로 된 로더(전체 껍데기 jar 가 앞)에 올라가 시험 서버를 띄우고,
 * Paper 정적 초기화 조각이 만든 내장 레지스트리(NmsBootstrapRegistry)를 바닐라 쪽 VanillaRegistryProbe 와 같은 꼴로 적는다.
 */
public final class ShimRegistryProbe {
    static FurnaceTestServer server;

    private ShimRegistryProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    /** BuiltInRegistries 의 정적 필드 가운데 Paper 조각이 만든 레지스트리(이름 목록). 값이 비었으면(조각이 던짐) "!필드" 로 적는다. */
    public static String bootstrapRegistries() throws Exception {
        List<String> out = new ArrayList<>();
        for (Field f : BuiltInRegistries.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || !Registry.class.isAssignableFrom(f.getType())) continue;
            f.setAccessible(true);
            Object v = f.get(null);
            if (v == null) out.add("!" + f.getName());
            else if (v instanceof NmsBootstrapRegistry<?> r) out.add(r.key().location().toString());
        }
        return String.join(",", out);
    }

    /** 번호 순서로 "번호 이름 값클래스" 줄 — 빈 번호도 적는다(바닐라와 다르면 드러나게). */
    public static String dump(String registry) throws Exception {
        NmsBootstrapRegistry<?> r = find(registry);
        return r == null ? "-" : lines(r);
    }

    static <T> String lines(NmsBootstrapRegistry<T> r) {
        StringBuilder sb = new StringBuilder();
        int max = -1;
        for (T v : r) max = Math.max(max, r.getId(v));
        for (int i = 0; i <= max; i++) {
            T v = r.byId(i);
            sb.append(i).append(' ').append(v == null ? "null" : r.getKey(v)).append(' ').append(v == null ? "null" : v.getClass().getName()).append('\n');
        }
        return sb.toString();
    }

    /** 바닐라 목록 이름 가운데 아직 등록되지 않은 것. */
    public static String missing(String registry) throws Exception {
        NmsBootstrapRegistry<?> r = find(registry);
        return r == null ? "-" : r.missing().toString();
    }

    /** 플러그인 자리(클래스 초기화 밖)의 등록은 바닐라처럼 얼린 레지스트리 오류다. 오류 문구(없으면 "no error"). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String pluginRegister(String registry) throws Exception {
        NmsBootstrapRegistry r = find(registry);
        java.util.Iterator<?> it = r.iterator();
        Object any = it.hasNext() ? it.next() : null;
        try {
            Registry.register((Registry) r, ResourceLocation.parse("furnace:probe"), any);
            return "no error";
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
    }

    /**
     * 아이템 기본 컴포넌트 값 하나를 Paper 몸통이 만든 종류의 코덱으로 쓴 저장 꼴 SNBT(서버 값 → 코덱 읽기 → 코덱 쓰기). 그 종류가 Paper 몸통이
     * 만든 것이 아니면 "-", 스택에 값이 없으면 "absent", 던지면 "!" + 예외 클래스.
     */
    public static String component(String itemId, String componentId) {
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(ResourceLocation.parse(componentId));
        if (!(type instanceof net.minecraft.core.component.DataComponents.Type<?, ?> t) || !t.furnacePaperBuilt()) return "-";
        try {
            var stack = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.parse(itemId)));
            return encode(t, stack);
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable e) {
            return "!" + e.getClass().getName() + ": " + e.getMessage();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> String encode(net.minecraft.core.component.DataComponents.Type<?, T> t, net.minecraft.world.item.ItemStack stack) {
        T v = stack.get((net.minecraft.core.component.DataComponentType<T>) t);
        return v == null ? "absent" : org.domi.furnace.compat.nms.NmsComponentCodecs.encode(t.codec(), t.furnaceKey(), v);
    }

    /** 바닐라 VanillaRegistryProbe.stacks 와 같은 스택을 Paper 몸통 ItemStack.saveOptional(CODEC) 로. */
    public static String stacks() throws Exception {
        var provider = net.minecraft.core.RegistryAccess.SERVER;
        StringBuilder sb = new StringBuilder();
        var stone = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.parse("stone")), 32);
        var sword = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.parse("diamond_sword")));
        sword.set(net.minecraft.core.component.DataComponents.DAMAGE, 5);
        sword.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 3);
        var pick = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.parse("iron_pickaxe")));
        pick.remove(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE);
        for (var s : List.of(stone, sword, pick, net.minecraft.world.item.ItemStack.EMPTY)) sb.append(shellCall(s, "saveOptional", provider)).append('\n');
        return sb.toString();
    }

    /** 껍데기에만 있는 멤버(복사 몸통): 이름으로 찾아 부른다(컴파일 때 손 shim 에는 없다). */
    private static Object shellCall(Object target, String name, Object... args) throws Exception {
        Class<?> c = target instanceof Class<?> k ? k : target.getClass();
        for (java.lang.reflect.Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(target instanceof Class<?> ? null : target, args);
        }
        throw new NoSuchMethodException(c.getName() + "." + name);
    }

    /** SNBT 줄마다 Paper 몸통 ItemStack.parseOptional → saveOptional. */
    public static String reparse(String lines) throws Exception {
        var provider = net.minecraft.core.RegistryAccess.SERVER;
        StringBuilder sb = new StringBuilder();
        for (String l : lines.split("\n")) {
            if (l.isBlank()) continue;
            Object tag = shellCall(Class.forName("net.minecraft.nbt.TagParser"), "parseTag", l);
            Object stack = shellCall(net.minecraft.world.item.ItemStack.class, "parseOptional", provider, tag);
            sb.append(shellCall(stack, "saveOptional", provider)).append('\n');
        }
        return sb.toString();
    }

    private static NmsBootstrapRegistry<?> find(String registry) throws Exception {
        for (Field f : BuiltInRegistries.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || !Registry.class.isAssignableFrom(f.getType())) continue;
            f.setAccessible(true);
            if (f.get(null) instanceof NmsBootstrapRegistry<?> r && r.key().location().toString().equals(registry)) return r;
        }
        return null;
    }
}
