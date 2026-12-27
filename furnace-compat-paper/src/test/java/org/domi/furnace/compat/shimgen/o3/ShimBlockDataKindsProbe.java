package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.domi.furnace.test.FurnaceTestServer;

/** 모든 블록 상태에서 종류별 클래스의 읽기, 블록마다 쓰기를 서버가 주는 BlockData 와 견준다(껍데기 로더 안). */
public final class ShimBlockDataKindsProbe {
    private ShimBlockDataKindsProbe() {}

    private static Object ask(Method m, Object on, Object... args) {
        try {
            Object v = m.invoke(on, args);
            return v instanceof BlockData d ? d.getAsString() : v;
        } catch (InvocationTargetException e) {
            return "threw " + (e.getCause() instanceof org.domi.furnace.compat.nms.UnsupportedNmsCall ? e.getCause().toString() : "");
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 종류별 인터페이스의 메서드. */
    private static List<Method> methods(Class<?> kind) {
        List<Method> out = new ArrayList<>();
        Set<Class<?>> seen = new LinkedHashSet<>();
        for (Class<?> c = kind; c != null; c = c.getSuperclass()) collect(c, seen);
        for (Class<?> i : seen) for (Method m : i.getDeclaredMethods()) if (!m.isSynthetic() && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) out.add(m);
        return out;
    }

    private static void collect(Class<?> c, Set<Class<?>> out) {
        for (Class<?> i : c.getInterfaces()) if (i.getName().startsWith("org.bukkit.block.data.") && i != BlockData.class && out.add(i)) collect(i, out);
    }

    private static List<Object> samples(Class<?> type) {
        if (type == boolean.class) return List.of(true, false);
        if (type == int.class) return List.of(0, 1, 2, 3, 7, 15, 99);
        if (type.isEnum()) return Arrays.asList(type.getEnumConstants());
        if (type == org.bukkit.Note.class) return List.of(new org.bukkit.Note(0), new org.bukkit.Note(13), new org.bukkit.Note(24));
        return List.of();
    }

    /** kinds: NMS 블록 클래스 → CraftBukkit 클래스. 틀린 점 목록(비면 통과). */
    public static List<String> run(Map<String, String> kinds) throws Exception {
        Set<String> out = new LinkedHashSet<>();
        Set<String> used = new LinkedHashSet<>();
        long asked = 0;
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            Set<Block> written = new LinkedHashSet<>();
            for (int id = 0; ; id++) {
                BlockState state = Block.stateById(id);
                if (id > 0 && state == Block.stateById(0)) break;
                String name = kinds.get(state.getBlock().getClass().getName());
                if (name == null) continue;
                Class<?> kind;
                CraftBlockData mine;
                try {
                    kind = Class.forName(name);
                    var ctor = kind.getConstructor(BlockState.class);
                    mine = (CraftBlockData) ctor.newInstance(state);
                } catch (InvocationTargetException | LinkageError e) {
                    out.add(name + " cannot be made: " + (e.getCause() != null ? e.getCause() : e));
                    continue;
                }
                used.add(name);
                CraftBlockData served = CraftBlockData.fromData(state);
                if (!mine.equals(served) || !served.equals(mine) || mine.hashCode() != served.hashCode()) out.add(name + " differs from the served data");
                if (mine.getState() != state) out.add(name + " lost its state");
                boolean write = written.add(state.getBlock());
                for (Method m : methods(kind)) {
                    if (!m.getDeclaringClass().isInstance(served)) {
                        out.add(name + ": the served data is not a " + m.getDeclaringClass().getName());
                        continue;
                    }
                    if (m.getParameterCount() == 0) {
                        asked++;
                        Object a = ask(m, mine), b = ask(m, served);
                        if (!Objects.equals(a, b)) out.add(kind.getSimpleName() + "#" + m.getName() + ": " + a + " / " + b);
                    } else if (write) {
                        List<List<Object>> calls = new ArrayList<>();
                        for (Object x : samples(m.getParameterTypes()[0])) {
                            if (m.getParameterCount() == 1) calls.add(List.of(x));
                            else for (Object y : samples(m.getParameterTypes()[1])) calls.add(List.of(x, y));
                        }
                        if (calls.isEmpty()) out.add("no sample for " + m);
                        for (List<Object> args : calls) {
                            CraftBlockData p = mine.clone(), q = served.clone();
                            if (p.getClass() != kind) out.add(name + " clone is " + p.getClass());
                            asked++;
                            Object a = ask(m, p, args.toArray()), b = ask(m, q, args.toArray());
                            if (!Objects.equals(a, b) || !p.equals(q)) {
                                out.add(kind.getSimpleName() + "#" + m.getName() + args + " on " + served.getMaterial() + ": " + a + " " + p.getAsString() + " / " + b + " " + q.getAsString());
                            }
                        }
                    }
                }
            }
        }
        if (used.size() < 100 || asked < 50_000) out.add("too little compared: " + used.size() + " kinds, " + asked + " calls");
        System.out.println("block data kinds: " + used.size() + ", calls " + asked);
        List<String> list = new ArrayList<>(out);
        return list.size() > 60 ? list.subList(0, 60) : list;
    }
}
