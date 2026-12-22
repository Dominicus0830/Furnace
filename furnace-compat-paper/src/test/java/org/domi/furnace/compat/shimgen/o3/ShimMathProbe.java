package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Mojang 수학(com.mojang.math.Transformation, 2026-12-22) — 전체 껍데기 쪽. {@link MathShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 클래스 초기화가 막히지 않고 Paper 몸통(분해·합성·역·보간)이 그대로 도는지 본다. 얇은 껍데기로 컴파일하므로 반사로 부른다.
 */
public final class ShimMathProbe {
    private ShimMathProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        Class<?> t = Class.forName("com.mojang.math.Transformation");
        var ctor = t.getConstructor(Vector3f.class, Quaternionf.class, Vector3f.class, Quaternionf.class);
        Object a = ctor.newInstance(new Vector3f(1, 2, 3), new Quaternionf(), new Vector3f(2, 2, 2), new Quaternionf());
        check(out, "translation", new Vector3f(1, 2, 3), t.getMethod("getTranslation").invoke(a));
        check(out, "scale", new Vector3f(2, 2, 2), t.getMethod("getScale").invoke(a));
        Matrix4f m = (Matrix4f) t.getMethod("getMatrix").invoke(a);
        check(out, "matrix translation", new Vector3f(1, 2, 3), m.getTranslation(new Vector3f()));
        Object identity = t.getMethod("identity").invoke(null);
        check(out, "identity matrix", new Matrix4f(), t.getMethod("getMatrix").invoke(identity));
        Object inv = t.getMethod("inverse").invoke(a);
        Object both = t.getMethod("compose", t).invoke(a, inv);
        check(out, "a * a^-1 translation", new Vector3f(0, 0, 0), t.getMethod("getTranslation").invoke(both));
        Object half = t.getMethod("slerp", t, float.class).invoke(identity, a, 0.5f);
        check(out, "slerp scale", new Vector3f(1.5f, 1.5f, 1.5f), t.getMethod("getScale").invoke(half));
        check(out, "equals", true, a.equals(ctor.newInstance(new Vector3f(1, 2, 3), new Quaternionf(), new Vector3f(2, 2, 2), new Quaternionf())));
        return out;
    }
}
