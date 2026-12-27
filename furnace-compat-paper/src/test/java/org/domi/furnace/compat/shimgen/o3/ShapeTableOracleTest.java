package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

/**
 * T-263 S5 모양 정적 표 정답기. 바닐라 jar 의 모양 정적 필드(서술자·제네릭 서명에 VoxelShape — 블록 클래스의 모양·모양 배열·모양 지도)
 * <b>전부</b>를, 바닐라(부트스트랩)와 shim(실행 때와 같은 로더 + 시험 서버)에서 클래스를 초기화해 읽고 견준다. 생성기·추출기 코드를 쓰지 않고
 * 따로 읽는다: 바닐라 모양은 {@code toAabbs()} 상자, shim 모양은 상자 목록, 배열은 칸마다, 지도는 구체 클래스 이름·돌기 순서·열쇠까지.
 * 객체 같음도 견준다 — 빈 모양·꽉 찬 블록 객체인지, 그리고 견주는 모든 값에 걸쳐 "같은 객체" 관계(필드·배열 칸·클래스 사이 별칭)가 같아야 한다.
 *
 * <p>shim 에 값이 있는 필드는 모두 같아야 하고(다르면 실패), 값이 없는 필드는 이유를 센다. 카나리: 채운 필드마다 바닐라의 다음 다른 값과
 * 견줘 "다름"으로 나와야 한다(비교가 무뎌지지 않았는지). CI 로그에는 숫자만, 이름은 빌드 보고서에만.
 */
@Tag("full-shells")
class ShapeTableOracleTest {
    static final String VS = "net/minecraft/world/phys/shapes/VoxelShape";

    record Fld(String owner, String name, String desc) {}

    @Test
    void everyShapeStaticFieldMatchesVanilla() throws Exception {
        List<URL> vanUrls = new ArrayList<>();
        Path vanillaJar = null;
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            Path p = Path.of(line.trim());
            vanUrls.add(p.toUri().toURL());
            if (vanillaJar == null) {
                try (ZipFile z = new ZipFile(p.toFile())) {
                    if (z.getEntry(VS + ".class") != null) vanillaJar = p;
                }
            }
        }
        assertTrue(vanillaJar != null, "no vanilla server jar in the classpath list");
        List<Fld> fields = shapeStatics(vanillaJar);
        List<URL> shimUrls = ShimLoaderUrls.urls();

        Map<String, Integer> notFilled = new TreeMap<>();
        List<String> failures = new ArrayList<>();
        int same = 0, canaryCaught = 0, canaryMissed = 0;
        StringBuilder table = new StringBuilder("# T-263 S5 shape table oracle (names - build output only)\n\n| field | result |\n|---|---|\n");
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", shimUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            java.io.PrintStream out = System.out, err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            try {
                Class.forName("net.minecraft.SharedConstants", true, van).getMethod("tryDetectVersion").invoke(null);
                Class.forName("net.minecraft.server.Bootstrap", true, van).getMethod("bootStrap").invoke(null);
            } finally {
                System.setOut(out);   // 바닐라 Bootstrap 이 표준 출력을 자기 로거로 바꾼다
                System.setErr(err);
            }
            Class<?> sp = Class.forName(ShimBlockProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                Side v = new Side(van, "toAabbs");
                Side s = new Side(shim, null);
                // 1) 값 읽기 — shim 에 값이 있는 필드만 견준다
                List<Fld> filled = new ArrayList<>();
                List<Object> vv = new ArrayList<>(), sv = new ArrayList<>();
                for (Fld f : fields) {
                    Thread.currentThread().setContextClassLoader(van);
                    Object a = v.read(f);
                    Thread.currentThread().setContextClassLoader(shim);
                    Object b;
                    try {
                        b = s.read(f);
                    } catch (NoSuchFieldException e) {
                        b = null;
                        notFilled.merge("field missing in the shim class", 1, Integer::sum);
                        table.append("| ").append(f.owner()).append('.').append(f.name()).append(" | missing |\n");
                        continue;
                    }
                    if (b == null) {
                        String why = a == null ? "null in vanilla too" : "no value in the shim";
                        notFilled.merge(why, 1, Integer::sum);
                        table.append("| ").append(f.owner()).append('.').append(f.name()).append(" | ").append(why).append(" |\n");
                        continue;
                    }
                    if (a != null && v.opaque(a) && s.opaque(b)) {
                        // 함수·캐시(예: Util.memoize 로 만든 모양 함수)는 값으로 견줄 수 없다 — 몸통 복사의 정적 조각이 채운 것. 같음으로 세지 않는다
                        notFilled.merge("function or cache value (not compared)", 1, Integer::sum);
                        table.append("| ").append(f.owner()).append('.').append(f.name()).append(" | not compared (function) |\n");
                        continue;
                    }
                    filled.add(f);
                    vv.add(a);
                    sv.add(b);
                }
                // 2) 정준 글(객체 번호는 견주는 값 전체에서 처음 본 순서) — 같은 순서로 돌므로 별칭 관계가 같으면 번호도 같다
                v.ids.clear();
                s.ids.clear();
                List<String> vc = new ArrayList<>(), sc = new ArrayList<>();
                for (int i = 0; i < filled.size(); i++) {
                    vc.add(v.canon(vv.get(i)));
                    sc.add(s.canon(sv.get(i)));
                }
                for (int i = 0; i < filled.size(); i++) {
                    Fld f = filled.get(i);
                    String label = f.owner() + "." + f.name();
                    if (vc.get(i).equals(sc.get(i))) {
                        same++;
                        table.append("| ").append(label).append(" | same |\n");
                    } else {
                        String va = vc.get(i), sa = sc.get(i);
                        int at = 0;
                        while (at < va.length() && at < sa.length() && va.charAt(at) == sa.charAt(at)) at++;
                        int from = Math.max(0, at - 160);   // 처음 갈린 곳 앞뒤만 보인다
                        failures.add(label + ": vanilla=" + cut(va.substring(from)) + " shim=" + cut(sa.substring(from)));
                        table.append("| ").append(label).append(" | DIFFERS |\n");
                    }
                    // 카나리: 바닐라의 다음 다른 값과 견주면 달라야 한다
                    for (int j = 1; j < filled.size(); j++) {
                        String other = vc.get((i + j) % filled.size());
                        if (other.equals(vc.get(i))) continue;
                        if (!other.equals(sc.get(i))) canaryCaught++;
                        else {
                            canaryMissed++;
                            failures.add("canary missed: " + label);
                        }
                        break;
                    }
                }
            } finally {
                Thread.currentThread().setContextClassLoader(shim);
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of(System.getProperty("furnace.s5.report", "build/reports/shape-table-oracle/report.md"));
        Files.createDirectories(report.getParent());
        Files.writeString(report, table.toString(), StandardCharsets.UTF_8);
        System.out.println("[shape-table-oracle] fields=" + fields.size() + " same=" + same + " notFilled=" + notFilled
                + " canary caught=" + canaryCaught + " missed=" + canaryMissed + " failures=" + failures.size());
        assertEquals(List.of(), failures.stream().limit(20).toList(), "shape static fields filled in the shim must equal vanilla");
        // 2026-11-27 측정: 모양 정적 필드 411 중 같음 404(생성기 채움 402 + 손 shim Shapes 의 빈·꽉 찬 모양 2). 값 없음 7: Paper 가 정적 초기화를
        // 바꾼 클래스(액체·맹그로브 번식체·벽 횃불·Shapes)의 4필드, 바닐라가 실행 중에 채우는 캐시·함수·상태 열쇠 지도 3.
        // 2026-12-05 모양 격자: 껍데기 세계 모양이 바닐라 격자가 되어 격자(클래스·축 좌표)와 연산(move·면·optimize·or·join)까지 견준다 —
        // 같음 408, 견줄 수 없는 함수 값 2(몸통 복사 정적 조각), 값 없음 1
        assertTrue(same >= 404, "shape static fields proved: " + same);
        assertEquals(0, canaryMissed);
        assertTrue(canaryCaught >= 400, "canaries told apart: " + canaryCaught);
    }

    private static String cut(String s) { return s.length() > 300 ? s.substring(0, 300) + "…" : s; }

    /** 바닐라 jar 의 모양 정적 필드(클래스 이름 순, 클래스 파일의 선언 순). */
    static List<Fld> shapeStatics(Path jar) throws Exception {
        List<Fld> out = new ArrayList<>();
        try (ZipFile z = new ZipFile(jar.toFile())) {
            List<String> names = new ArrayList<>();
            for (ZipEntry e : java.util.Collections.list(z.entries())) {
                if (e.getName().startsWith("net/minecraft/") && e.getName().endsWith(".class")) names.add(e.getName());
            }
            names.sort(null);
            for (String n : names) {
                ClassNode cn = new ClassNode();
                try (InputStream in = z.getInputStream(z.getEntry(n))) {
                    new ClassReader(in.readAllBytes()).accept(cn, ClassReader.SKIP_CODE);
                }
                for (FieldNode f : cn.fields) {
                    if ((f.access & Opcodes.ACC_STATIC) != 0 && (f.signature != null ? f.signature : f.desc).contains(VS)) {
                        out.add(new Fld(cn.name.replace('/', '.'), f.name, f.desc));
                    }
                }
            }
        }
        return out;
    }

    /** 한쪽(바닐라 또는 shim) 값 읽기·정준 글. toAabbs 가 null 이면 shim 상자 목록(furnaceBoxes). */
    static final class Side {
        final ClassLoader loader;
        final Class<?> voxelShape;
        final Object empty, block, plainBlock;
        final java.lang.invoke.MethodHandle boxes;
        /** 격자·연산 대조(모양 격자 2026-12-05): 두 쪽 모두 바닐라 몸통이라 같은 핸들로 부른다. */
        final java.lang.invoke.MethodHandle toAabbs, getCoords, move, faceShape, optimize, or, box, joinIsNotEmpty;
        final Object up, and, probe;
        final Object[] axes;
        final boolean vanilla;
        final IdentityHashMap<Object, Integer> ids = new IdentityHashMap<>();

        Side(ClassLoader loader, String toAabbs) throws Exception {
            this.loader = loader;
            // 리플렉션 목록(getMethod·getDeclaredField)은 쓰지 않는다 — shim 클래스에는 합친 Paper 멤버가 있어 그 형식(moonrise 등)을 못 찾는다.
            // 메서드 핸들은 그 멤버 하나만 잇는다.
            voxelShape = Class.forName(VS.replace('/', '.'), false, loader);
            Class<?> shapes = Class.forName("net.minecraft.world.phys.shapes.Shapes", true, loader);
            var lk = java.lang.invoke.MethodHandles.publicLookup();
            var vsType = java.lang.invoke.MethodType.methodType(voxelShape);
            try {
                empty = lk.findStatic(shapes, "empty", vsType).invoke();
                block = lk.findStatic(shapes, "block", vsType).invoke();
                java.lang.reflect.Field plain = shapes.getDeclaredField("BLOCK");   // Paper 는 block() 이 다른 객체(BLOCK_OPTIMISED)를 준다
                plain.setAccessible(true);
                plainBlock = plain.get(null);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
            Class<?> direction = Class.forName("net.minecraft.core.Direction", true, loader);
            Class<?> axis = Class.forName("net.minecraft.core.Direction$Axis", true, loader);
            Class<?> booleanOp = Class.forName("net.minecraft.world.phys.shapes.BooleanOp", true, loader);
            var pl = java.lang.invoke.MethodHandles.privateLookupIn(voxelShape, java.lang.invoke.MethodHandles.lookup());
            this.toAabbs = lk.findVirtual(voxelShape, "toAabbs", java.lang.invoke.MethodType.methodType(List.class));
            this.getCoords = pl.findVirtual(voxelShape, "getCoords", java.lang.invoke.MethodType.methodType(
                    Class.forName("it.unimi.dsi.fastutil.doubles.DoubleList", false, loader), axis));
            this.move = lk.findVirtual(voxelShape, "move", java.lang.invoke.MethodType.methodType(voxelShape, double.class, double.class, double.class));
            this.faceShape = lk.findVirtual(voxelShape, "getFaceShape", java.lang.invoke.MethodType.methodType(voxelShape, direction));
            this.optimize = lk.findVirtual(voxelShape, "optimize", vsType);
            this.or = lk.findStatic(shapes, "or", java.lang.invoke.MethodType.methodType(voxelShape, voxelShape, voxelShape));
            this.box = lk.findStatic(shapes, "box", java.lang.invoke.MethodType.methodType(voxelShape,
                    double.class, double.class, double.class, double.class, double.class, double.class));
            this.joinIsNotEmpty = lk.findStatic(shapes, "joinIsNotEmpty", java.lang.invoke.MethodType.methodType(boolean.class, voxelShape, voxelShape, booleanOp));
            try {
                up = lk.findStaticGetter(direction, "UP", direction).invoke();
                and = lk.findStaticGetter(booleanOp, "AND", booleanOp).invoke();
                probe = box.invoke(2.0, 3.0, 4.0, 10.0, 9.0, 12.0);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
            axes = axis.getEnumConstants();
            vanilla = toAabbs != null;
            boxes = vanilla ? lk.findVirtual(voxelShape, toAabbs, java.lang.invoke.MethodType.methodType(List.class))
                    : lk.findVirtual(voxelShape, "furnaceBoxes", java.lang.invoke.MethodType.methodType(double[].class));
        }

        Object read(Fld f) throws Exception {
            Class<?> c = Class.forName(f.owner(), true, loader);
            String d = f.desc();
            Class<?> type = Class.forName(d.startsWith("[") ? d.replace('/', '.') : org.objectweb.asm.Type.getType(d).getClassName(), false, loader);
            try {
                return java.lang.invoke.MethodHandles.privateLookupIn(c, java.lang.invoke.MethodHandles.lookup()).findStaticGetter(c, f.name(), type).invoke();
            } catch (NoSuchFieldException e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(f.owner() + "." + f.name(), t);
            }
        }

        /** 모양·배열·지도가 아닌 값(함수·캐시). */
        boolean opaque(Object v) {
            return !voxelShape.isInstance(v) && !v.getClass().isArray() && !(v instanceof Map<?, ?>);
        }

        private String id(Object o) {
            Integer i = ids.get(o);
            if (i == null) ids.put(o, i = ids.size());
            return "#" + i;
        }

        String canon(Object v) throws Exception {
            if (v == null) return "null";
            if (voxelShape.isInstance(v)) return shape(v);
            if (v.getClass().isArray()) {
                StringBuilder b = new StringBuilder(id(v)).append('[');
                for (int i = 0; i < Array.getLength(v); i++) b.append(i == 0 ? "" : " | ").append(canon(Array.get(v, i)));
                return b.append(']').toString();
            }
            if (v instanceof Map<?, ?> m) {
                StringBuilder b = new StringBuilder(id(v)).append(' ').append(v.getClass().getName()).append('{');
                boolean first = true;
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    Object k = e.getKey();
                    String ks = k instanceof Enum<?> en ? en.getDeclaringClass().getName() + "." + en.name() : k.getClass().getName() + ":" + k;
                    b.append(first ? "" : ", ").append(ks).append('=').append(canon(e.getValue()));
                    first = false;
                }
                return b.append('}').toString();
            }
            return "other:" + v.getClass().getName();   // 캐시·함수 — 견주지 않는 꼴(shim 에 값이 있으면 다르게 나와 실패한다)
        }

        private Object invoke(Object s) throws Exception {
            try {
                return boxes.invoke(s);
            } catch (Exception | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }

        private String shape(Object s) throws Exception {
            if (s == empty) return "EMPTY";
            if (s == block || s == plainBlock) return "BLOCK";
            StringBuilder b = new StringBuilder(id(s)).append('(');
            List<double[]> boxList = new ArrayList<>();
            if (vanilla) {
                for (Object box : (List<?>) invoke(s)) {
                    double[] d = new double[6];
                    for (int i = 0; i < 6; i++) d[i] = box.getClass().getField(BOUNDS[i]).getDouble(box);
                    boxList.add(d);
                }
            } else {
                double[] d = (double[]) invoke(s);
                for (int i = 0; i < d.length; i += 6) boxList.add(java.util.Arrays.copyOfRange(d, i, i + 6));
            }
            b.append(region(boxList)).append(')');
            return b.append(grid(s)).toString();
        }

        /**
         * 바닐라 연산 몇 가지의 결과가 차지하는 자리 — 옮긴 몸통이 바닐라와 같게 계산하는지. Paper 1.20.1 은 상자 하나짜리를 제 클래스
         * (AABBVoxelShape)로 만들어 클래스와 격자 좌표가 바닐라와 다르므로, 여기서는 차지하는 자리만 견준다({@link #region}).
         *
         * <p>위 끝이 1 보다 낮거나 아래 끝이 1 이상인 모양의 윗면은 따로 본다: 상자 하나면 Paper 는 빈 면을 주고(바닐라는 격자 밖 칸을 읽거나 예외) shim 은
         * Paper 를 따르므로 바닐라 쪽 값을 빈 면으로 적는다. 상자가 여럿이면 Paper 의 격자가 상자 끝에서 끝나(바닐라는 1/8 칸으로 1 까지 있다) 격자 밖 칸을
         * 읽으니 바닐라와 견줄 값이 아니다.
         */
        String grid(Object s) {
            try {
                StringBuilder b = new StringBuilder(" move=").append(aabbs(move.invoke(s, 0.125, -0.25, 0.5)));
                List<double[]> boxes = boxes(s);
                boolean outside = boxes.stream().mapToDouble(b0 -> b0[4]).max().orElse(0) < 1.0 - 1.0E-7 || boxes.stream().mapToDouble(b0 -> b0[1]).min().orElse(0) > 1.0 - 1.0E-7;
                boolean one = oneBox(region(boxes));
                b.append(" up=").append(outside && !one ? "outside the grid" : outside && vanilla ? region(List.of()) : aabbs(faceShape.invoke(s, up)));
                b.append(" opt=").append(aabbs(optimize.invoke(s)));
                b.append(" or=").append(aabbs(or.invoke(s, probe)));
                b.append(" and=").append((boolean) joinIsNotEmpty.invoke(s, probe, and));
                return b.toString();
            } catch (Throwable t) {
                throw new IllegalStateException("shape grid or operation threw", t);
            }
        }

        private String aabbs(Object s) throws Throwable { return region(boxes(s)); }

        private List<double[]> boxes(Object s) throws Throwable {
            List<double[]> out = new ArrayList<>();
            for (Object box : (List<?>) toAabbs.invoke(s)) {
                double[] d = new double[6];
                for (int i = 0; i < 6; i++) d[i] = box.getClass().getField(BOUNDS[i]).getDouble(box);
                out.add(d);
            }
            return out;
        }

        private static final String[] BOUNDS = {"minX", "minY", "minZ", "maxX", "maxY", "maxZ"};

        /** 상자들이 차지하는 자리의 하나뿐인 글: 상자를 어떻게 나눴든 같은 자리면 같다(양옆이 같은 경계는 지운 가장 작은 격자와 찬 칸 번호). */
        static String region(List<double[]> boxes) {
            List<List<Double>> cuts = new ArrayList<>();
            for (int axis = 0; axis < 3; axis++) {
                var c = new java.util.TreeSet<Double>();
                for (double[] b : boxes) {
                    c.add(b[axis]);
                    c.add(b[axis + 3]);
                }
                cuts.add(new ArrayList<>(c));
            }
            for (int axis = 0; axis < 3; axis++) {
                List<Double> c = cuts.get(axis), kept = new ArrayList<>();
                java.util.Set<List<Integer>> before = java.util.Set.of();
                for (int i = 0; i < c.size(); i++) {
                    var slab = i + 1 < c.size() ? slab(boxes, cuts, axis, middle(c.get(i), c.get(i + 1))) : java.util.Set.<List<Integer>>of();
                    if (!slab.equals(before)) kept.add(c.get(i));
                    before = slab;
                }
                cuts.set(axis, kept);
            }
            StringBuilder out = new StringBuilder("region").append(cuts).append('{');
            for (int i = 0; i + 1 < cuts.get(0).size(); i++) out.append(new java.util.TreeSet<>(slab(boxes, cuts, 0, middle(cuts.get(0).get(i), cuts.get(0).get(i + 1))).stream()
                    .map(l -> l.get(0) * 1000 + l.get(1)).toList()));
            return out.append('}').toString();
        }

        /** region 글이 상자 하나인가(축마다 경계 둘). */
        static boolean oneBox(String region) { return region.endsWith("]{[0]}") && region.chars().filter(c -> c == ',').count() == 5; }

        /** 두 경계 사이의 한 자리(끝이 무한이어도). */
        private static double middle(double a, double b) { return Math.max(a, -1.0E30) / 2 + Math.min(b, 1.0E30) / 2; }

        /** 한 축의 at 자리에서 자른 면의 찬 칸(나머지 두 축의 칸 번호). */
        private static java.util.Set<List<Integer>> slab(List<double[]> boxes, List<List<Double>> cuts, int axis, double at) {
            int u = axis == 0 ? 1 : 0, w = axis == 2 ? 1 : 2;
            var out = new java.util.HashSet<List<Integer>>();
            for (int i = 0; i + 1 < cuts.get(u).size(); i++) {
                double um = middle(cuts.get(u).get(i), cuts.get(u).get(i + 1));
                for (int j = 0; j + 1 < cuts.get(w).size(); j++) {
                    double wm = middle(cuts.get(w).get(j), cuts.get(w).get(j + 1));
                    for (double[] b : boxes) {
                        if (b[axis] < at && at < b[axis + 3] && b[u] < um && um < b[u + 3] && b[w] < wm && wm < b[w + 3]) {
                            out.add(List.of(i, j));
                            break;
                        }
                    }
                }
            }
            return out;
        }
    }
}
