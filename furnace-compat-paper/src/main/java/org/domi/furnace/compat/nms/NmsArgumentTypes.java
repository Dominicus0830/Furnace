package org.domi.furnace.compat.nms;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code command_argument_type} 레지스트리 부트스트랩(Paper {@code ArgumentTypeInfos.bootstrap} 의 옮김). 인자 형식 54종을 Paper 와 같은 순서·같은
 * 정보 객체({@code SingletonArgumentInfo.contextFree/contextAware}·각 {@code *Info} 클래스)로 등록하고 {@link ArgumentTypeInfos} 표에도 넣는다.
 * 목록은 자원 {@code command-argument-types.tsv}(Paper 바이트코드의 등록 순서) — 인자 클래스·정보 클래스는 전체 껍데기(Paper 클래스)에만 있으므로 이름으로 푼다.
 * 껍데기가 없는 축소 빌드에서는 클래스를 못 찾아 그 줄을 건너뛴다(레지스트리는 비고 번호는 바닐라 번호로 남는다).
 */
public final class NmsArgumentTypes {

    private static final String RESOURCE = "/furnace-compat-nms/command-argument-types.tsv";

    private NmsArgumentTypes() {}

    /** 한 줄: 레지스트리 이름, 인자 클래스, 정보를 만드는 법. */
    public record Entry(String id, String argumentClass, String how) {}

    public static List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        try (InputStream in = NmsArgumentTypes.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("missing resource " + RESOURCE);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\t");
                out.add(new Entry(p[0], p[1], p[2]));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /** 레지스트리 부트스트랩(바닐라 {@code ArgumentTypeInfos.bootstrap(Registry)}). */
    public static Object bootstrap(Registry<Object> registry) {
        Object last = null;
        ClassLoader loader = NmsArgumentTypes.class.getClassLoader();
        for (Entry e : entries()) {
            try {
                Class<?> argument = Class.forName(e.argumentClass(), false, loader);
                Object info = info(e.how(), loader);
                Registry.register(registry, ResourceLocation.parse(e.id()), info);
                ArgumentTypeInfos.furnaceRegister(argument, info);
                last = info;
            } catch (ClassNotFoundException | NoClassDefFoundError missing) {
                // 껍데기 없는 축소 빌드 — 그 형식은 등록하지 않는다
            } catch (RuntimeException | LinkageError | ReflectiveOperationException failed) {
                NmsShell.staticValueFailed(NmsArgumentTypes.class, failed);
            }
        }
        return last;
    }

    private static Object info(String how, ClassLoader loader) throws ReflectiveOperationException {
        int colon = how.indexOf(':');
        String kind = how.substring(0, colon), target = how.substring(colon + 1);
        switch (kind) {
            case "new": {
                Constructor<?> c = Class.forName(target, false, loader).getDeclaredConstructor();
                c.setAccessible(true);
                return c.newInstance();
            }
            case "free": {
                Method factory = factory(target, loader, 0);
                Supplier<Object> supplier = () -> call(factory);
                return singleton("contextFree", Supplier.class, supplier, loader);
            }
            case "aware": {
                Method factory = factory(target, loader, 1);
                Function<Object, Object> function = ctx -> call(factory, ctx);
                return singleton("contextAware", Function.class, function, loader);
            }
            default:
                throw new IllegalArgumentException(how);
        }
    }

    private static Method factory(String target, ClassLoader loader, int parameters) throws ReflectiveOperationException {
        int dot = target.lastIndexOf('.');
        Class<?> owner = Class.forName(target.substring(0, dot), false, loader);
        String name = target.substring(dot + 1);
        for (Method m : owner.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == parameters && java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(target);
    }

    private static Object call(Method m, Object... args) {
        try {
            return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException re) throw re;
            if (c instanceof Error err) throw err;
            throw new IllegalStateException(c);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object singleton(String method, Class<?> parameter, Object argument, ClassLoader loader) throws ReflectiveOperationException {
        Class<?> singleton = Class.forName("net.minecraft.commands.synchronization.SingletonArgumentInfo", false, loader);
        return singleton.getMethod(method, parameter).invoke(null, argument);
    }
}
