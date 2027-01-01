package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 꾸러미를 통째로 옮기기(2026-12-23). 몸통 복사({@link BodyCopies})는 메서드와 정적 필드를 하나씩 고르는데, 옛 저장 꼴 변환기처럼 <b>정적 초기화가
 * 순서대로 표를 채우는</b> 꾸러미는 조각이 하나라도 빠지면 예외 없이 "아무것도 안 바꾸는" 변환기가 된다. 그래서 서버에 닿지 않고 스스로 닫힌 꾸러미만
 * 클래스 파일 그대로 옮긴다. 생성기에게는 처음부터 있던 클래스로 보인다({@link FullShells.Existing}).
 */
final class WholeClasses {
    private WholeClasses() {}

    /** 통째로 옮기는 꾸러미(이름 앞부분). 손으로 쓴 클래스가 있으면 그쪽이 먼저다. 여기 더할 때는 NMS 상태를 읽지 않는지(값·NBT·글자 계산뿐인지) 확인한다. */
    static final List<String> PACKAGES = List.of(
            // 옛 저장 꼴(NBT·JSON)을 지금 판 꼴로 바꾸는 변환기: 표는 자기 초기화 안에서만 찬다
            "ca/spottedleaf/dataconverter/",
            // 서버에 닿지 않는 동시성 모음·잠금·작업 줄(2026-12-27, 1.20.1): 플러그인이 만들어 쓰는 자료 구조뿐이고, 스레드는 만든 쪽이 시작한다
            "ca/spottedleaf/concurrentutil/",
            // 값 묶음·거리 퍼뜨리기 같은 자료 구조(만든 쪽만 쓴다)
            "com/destroystokyo/paper/util/PooledHashSets", "com/destroystokyo/paper/util/concurrent/", "com/destroystokyo/paper/util/map/",
            "com/destroystokyo/paper/util/maplist/", "io/papermc/paper/util/IntervalledCounter",
            "io/papermc/paper/util/misc/", "io/papermc/paper/util/table/", "io/papermc/paper/chunk/SingleThreadChunkRegionManager",
            "com/destroystokyo/paper/antixray/BitStorage",
            // 로그 한 줄에 클래스 정보를 덧붙인 것, 플러그인 의존 고리 찾기(그래프 계산)
            "io/papermc/paper/logging/DelegateLogEvent", "io/papermc/paper/logging/ExtraClassInfoLogEvent",
            "io/papermc/paper/plugin/entrypoint/strategy/JohnsonSimpleCycles", "io/papermc/paper/plugin/entrypoint/strategy/PluginGraphCycleException",
            // /paper 명령(2026-12-27, 1.20.1): 하위 명령 표와 이벤트 이름 손잡이가 정적 초기화에서만 찬다. 서버는 이 명령을 스스로 등록하지 않는다
            "io/papermc/paper/command/PaperCommand", "io/papermc/paper/command/subcommands/DumpListenersCommand",
            // Paper 설정 파일의 값 형식(글자 ↔ 값)
            "io/papermc/paper/configuration/type/Duration", "io/papermc/paper/configuration/type/fallback/FallbackValueSerializer",
            // 예외의 줄 이름을 Mojang 이름으로 되돌리는 로그 정책(되돌리개는 StacktraceDeobfuscator)
            "io/papermc/paper/logging/StacktraceDeobfuscatingRewritePolicy");

    static boolean whole(String n) {
        for (String p : PACKAGES) if (n.startsWith(p)) return true;
        return false;
    }

    /** Paper 서버 jar 에서 꾸러미의 클래스들(이름 → 바이트). jar 가 없으면 빈 묶음(몸통 복사도 돌지 않는 빌드). */
    static Map<String, byte[]> read(String paperJar) throws IOException {
        Map<String, byte[]> out = new TreeMap<>();
        if (paperJar.isEmpty() || !Files.isRegularFile(Path.of(paperJar))) return out;
        try (ZipFile z = new ZipFile(paperJar)) {
            for (var en = z.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                if (!e.getName().endsWith(".class") || !whole(e.getName())) continue;
                try (InputStream in = z.getInputStream(e)) {
                    out.put(e.getName().substring(0, e.getName().length() - 6), plainLoggers(in.readAllBytes()));
                }
            }
        }
        return out;
    }

    /** Paper 가 라이브러리에 더한 {@code LogUtils.getClassLogger()} 부름만 같은 뜻의 slf4j 부름으로 바꾼다({@link BodyCopies#isClassLogger}). */
    private static byte[] plainLoggers(byte[] b) {
        ClassReader r = new ClassReader(b);
        ClassWriter w = new ClassWriter(r, 0);
        boolean[] hit = {false};
        r.accept(new ClassVisitor(Opcodes.ASM9, w) {
            @Override
            public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(acc, name, desc, sig, ex)) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String n, String d, boolean itf) {
                        if (!BodyCopies.isClassLogger(owner, n)) {
                            super.visitMethodInsn(op, owner, n, d, itf);
                            return;
                        }
                        hit[0] = true;
                        super.visitLdcInsn(BodyCopies.loggerName(r.getClassName()));
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "org/slf4j/LoggerFactory", "getLogger", "(Ljava/lang/String;)Lorg/slf4j/Logger;", false);
                    }
                };
            }
        }, 0);
        return hit[0] ? w.toByteArray() : b;
    }

    /** 옮긴 클래스가 부르거나 읽는 NMS 멤버 가운데 shim 세계에 없는 것(있으면 실행 때 NoSuchMethodError 가 난다). bytes: 클래스 바이트(없으면 null). */
    static List<String> missing(Map<String, byte[]> whole, Function<String, byte[]> bytes) {
        Set<String> out = new TreeSet<>();
        Map<String, Set<String>> members = new TreeMap<>();
        for (var e : whole.entrySet()) {
            new ClassReader(e.getValue()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int op, String owner, String n, String d, boolean itf) { use(owner, n + d); }

                        @Override
                        public void visitFieldInsn(int op, String owner, String n, String d) { use(owner, n + ":" + d); }
                    };
                }

                private void use(String owner, String member) {
                    if (owner.startsWith("net/minecraft/") && !has(owner, member, bytes, members)) out.add(owner + "#" + member + " <- " + e.getKey());
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return List.copyOf(out);
    }

    private static boolean has(String owner, String member, Function<String, byte[]> bytes, Map<String, Set<String>> members) {
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(owner));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String c = todo.poll();
            if (!seen.add(c)) continue;
            byte[] b = bytes.apply(c);
            if (b == null) {
                // JDK 의 상위(Object·AbstractList …)에 있는 이름은 여기서 가리지 않는다
                if (c.startsWith("java/") && seen.size() > 1 && jdkHas(c, member)) return true;
                continue;
            }
            ClassReader r = new ClassReader(b);
            if (members.computeIfAbsent(c, x -> declared(r)).contains(member)) return true;
            if (r.getSuperName() != null) todo.add(r.getSuperName());
            todo.addAll(List.of(r.getInterfaces()));
        }
        return false;
    }

    private static boolean jdkHas(String c, String member) {
        try {
            int p = member.indexOf('(');
            if (p < 0) return false;
            for (Class<?> k = Class.forName(c.replace('/', '.'), false, null); k != null; k = k.getSuperclass()) {
                for (var m : k.getDeclaredMethods()) {
                    if (m.getName().equals(member.substring(0, p)) && org.objectweb.asm.Type.getMethodDescriptor(m).equals(member.substring(p))) return true;
                }
            }
            return false;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static Set<String> declared(ClassReader r) {
        Set<String> s = new HashSet<>();
        r.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) { s.add(name + desc); return null; }

            @Override
            public org.objectweb.asm.FieldVisitor visitField(int acc, String name, String desc, String sig, Object v) { s.add(name + ":" + desc); return null; }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return s;
    }
}
