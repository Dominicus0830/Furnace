import java.lang.reflect.*;
import java.util.*;

/** 두 쪽 뇌의 "주인 없는 난수"(ShufflingList)와 감지기 첫 시각을 같은 값으로 맞춘다. 객체 그래프를 이름으로만 훑어 양쪽에 똑같이 쓴다. */
public class Seeds {
    static Field find(Class<?> c, String n) {
        for (; c != null; c = c.getSuperclass())
            try {
                Field f = c.getDeclaredField(n);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
            }
        return null;
    }

    static boolean named(Class<?> c, String n) {
        for (; c != null; c = c.getSuperclass()) if (c.getSimpleName().equals(n)) return true;
        return false;
    }

    public static int[] fix(Object brain) throws Exception {
        int lists = 0, sensors = 0;
        if (brain == null) return new int[2];
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object> q = new ArrayDeque<>();
        q.add(brain);
        seen.add(brain);
        while (!q.isEmpty()) {
            Object o = q.poll();
            Class<?> c = o.getClass();
            String pn = c.getName();
            if (named(c, "ShufflingList")) {
                Object r = find(c, "random").get(o);
                for (Method m : r.getClass().getMethods())
                    if (m.getName().equals("setSeed")) {
                        m.setAccessible(true);
                        m.invoke(r, 4242L);
                        break;
                    }
                lists++;
            }
            if (named(c, "Sensor")) {
                find(c, "timeToTick").setLong(o, 1L);
                sensors++;
            }
            Collection<Object> next = new ArrayList<>();
            if (o instanceof Map<?, ?> m) {
                next.addAll(m.keySet());
                next.addAll(m.values());
            } else if (o instanceof Iterable<?> it && pn.startsWith("java.")
                    || o instanceof Collection<?>) {
                for (Object x : (Iterable<?>) o) next.add(x);
            } else if (o instanceof Optional<?> op) op.ifPresent(next::add);
            else if (c.isArray()) {
                if (!c.getComponentType().isPrimitive()) next.addAll(Arrays.asList((Object[]) o));
            } else if (!(pn.contains(".brain.")
                    || pn.contains(".behavior.")
                    || pn.contains("Brain")
                    || pn.contains("Ai")
                    || pn.contains("Goal")
                    || pn.contains("Sensor")
                    || pn.contains("mojang.datafixers"))) continue;
            else
                for (Class<?> k = c;
                        k != null && !k.getName().startsWith("java.");
                        k = k.getSuperclass())
                    for (Field f : k.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive())
                            continue;
                        f.setAccessible(true);
                        next.add(f.get(o));
                    }
            for (Object x : next) if (x != null && seen.add(x)) q.add(x);
        }
        return new int[] {lists, sensors};
    }

    /** 생성자가 뽑은(씨앗을 맞추기 전) 값들을 같은 값으로. 이름이 같은 필드만. */
    static final Object[][] SETS = {
        {"tentacleSpeed", 0.15F},
        {"eggTime", 7000},
        {"remainingCooldownBeforeLocatingNewHive", 30},
        {"remainingCooldownBeforeLocatingNewFlower", 40}
    };

    static void put(Object o, String n, Object v) throws Exception {
        Field f = find(o.getClass(), n);
        if (f == null) return;
        if (f.getType() == float.class) f.setFloat(o, ((Number) v).floatValue());
        else if (f.getType() == int.class) f.setInt(o, ((Number) v).intValue());
    }

    public static void entity(Object e, Collection<?> goals) throws Exception {
        for (Object[] s : SETS) put(e, (String) s[0], s[1]);
        Field mc = find(e.getClass(), "moveControl");
        if (mc != null && named(mc.get(e).getClass(), "SlimeMoveControl"))
            put(mc.get(e), "yRot", 0F);
        for (Object g : goals) {
            String n = g.getClass().getSimpleName();
            if (n.equals("FollowFlockLeaderGoal")) put(g, "nextStartTick", 21);
            if (n.equals("SleepGoal") || n.equals("FoxSleepGoal")) put(g, "countdown", 50);
        }
    }
}
