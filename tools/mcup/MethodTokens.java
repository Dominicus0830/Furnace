import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * jar 의 메서드마다 명령 토큰 한 줄을 적는다(mcup.py 의 입력): 클래스 \t 메서드 \t 서술자 \t 토큰… \t 촘촘한 토큰… \t 몸통이 부르는 람다 이름(쉼표).
 * 패키지 경로·지역 변수 번호·줄 번호·점프 거리는 빼서, 클래스가 다른 패키지로 옮겨졌을 뿐인 메서드는 같은 토큰이 된다.
 * 촘촘한 토큰은 이식 장부의 지문용이다: 어느 인자·지역 변수인지(나온 순서 번호), 점프가 어디로 가는지, 정적 호출·정적 필드·메서드 참조의 클래스,
 * 예외 구간까지 담는다. 뺄셈의 앞뒤가 바뀌거나 갈림길의 목적지만 바뀐 것도 다른 토큰이 된다.
 * 글자 상수는 해시로만 남긴다. 결과는 바닐라 이름이 들어 있으므로 캐시에만 두고 커밋하지 않는다.
 *
 * java -cp asm.jar MethodTokens.java <jar> <출력.gz> <클래스 접두(예: net/minecraft/)>
 */
public final class MethodTokens {
    public static void main(String[] args) throws IOException {
        try (ZipFile zip = new ZipFile(args[0]);
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                     new GZIPOutputStream(Files.newOutputStream(Path.of(args[1]))), StandardCharsets.UTF_8))) {
            for (var entry : zip.stream().filter(e -> e.getName().startsWith(args[2]) && e.getName().endsWith(".class")).toList()) {
                try (var in = zip.getInputStream(entry)) {
                    ClassReader reader = new ClassReader(in);
                    reader.accept(new Dumper(reader.getClassName(), out), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                }
            }
        }
    }

    private static final class Dumper extends ClassVisitor {
        private final String owner;
        private final BufferedWriter out;

        Dumper(String owner, BufferedWriter out) {
            super(Opcodes.ASM9);
            this.owner = owner;
            this.out = out;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            StringBuilder b = new StringBuilder(), f = new StringBuilder();
            List<String> lambdas = new ArrayList<>();
            Map<Integer, String> slots = new HashMap<>();
            Map<Label, Integer> labels = new HashMap<>();
            int at = 0;
            if ((access & Opcodes.ACC_STATIC) == 0) slots.put(at++, "this");
            for (Type t : Type.getArgumentTypes(desc)) {
                slots.put(at, "p" + at);
                at += t.getSize();
            }
            int args = slots.size();
            return new MethodVisitor(Opcodes.ASM9) {
                private void add(String token) { add(token, token); }
                private void add(String token, String fine) { b.append(' ').append(token); f.append(' ').append(fine); }
                private String slot(int n) { return slots.computeIfAbsent(n, x -> "x" + (slots.size() - args)); }
                private String at(Label l) { return "L" + labels.computeIfAbsent(l, x -> labels.size()); }
                private String at(Label d, Label[] l) {
                    StringBuilder t = new StringBuilder(at(d));
                    for (Label x : l) t.append(',').append(at(x));
                    return t.toString();
                }

                @Override public void visitInsn(int op) { add("i" + op); }
                @Override public void visitIntInsn(int op, int v) { add("n" + v); }
                @Override public void visitVarInsn(int op, int slot) { add("v" + op, "v" + op + ":" + slot(slot)); }
                @Override public void visitTypeInsn(int op, String type) { add("t" + op + ":" + shortName(type)); }
                @Override public void visitFieldInsn(int op, String o, String n, String d) { add("f" + op + ":" + n, "f" + op + ":" + (op == Opcodes.GETSTATIC || op == Opcodes.PUTSTATIC ? shortName(o) + "." : "") + n); }
                @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) { add("m:" + n, "m" + op + ":" + (op == Opcodes.INVOKESTATIC ? shortName(o) + "." : "") + n); }
                @Override public void visitJumpInsn(int op, Label l) { add("j" + op, "j" + op + ":" + at(l)); }
                @Override public void visitLabel(Label l) { f.append(' ').append(at(l)); }
                @Override public void visitTryCatchBlock(Label s, Label e, Label h, String type) {
                    f.append(" try:").append(at(s)).append(',').append(at(e)).append(',').append(at(h)).append(':').append(type == null ? "-" : shortName(type));
                }
                @Override public void visitMultiANewArrayInsn(String d, int dims) { f.append(" ma").append(dims).append(':').append(plain(d)); }
                @Override public void visitIincInsn(int slot, int by) { add("n+" + by, "n+" + by + ":" + slot(slot)); }
                @Override public void visitTableSwitchInsn(int min, int max, Label d, Label... l) { add("sw" + l.length, "sw" + min + ":" + at(d, l)); }
                @Override public void visitLookupSwitchInsn(Label d, int[] keys, Label[] l) { add("ls" + Arrays.hashCode(keys), "ls" + Arrays.hashCode(keys) + ":" + at(d, l)); }

                @Override public void visitLdcInsn(Object v) {
                    String text = v instanceof Type t ? shortName(t.getInternalName()) : hash(v);
                    add("c:" + text, "c:" + (v instanceof Type ? "" : v.getClass().getSimpleName().charAt(0)) + text);
                }

                @Override public void visitInvokeDynamicInsn(String n, String d, Handle h, Object... bootstrap) {
                    StringBuilder t = new StringBuilder("d:" + n), u = new StringBuilder("d:" + n);
                    for (Object o : bootstrap) {
                        if (o instanceof Handle x) {
                            boolean lambda = x.getName().startsWith("lambda$");
                            t.append(':').append(lambda ? "lambda" : x.getName());
                            u.append(':').append(lambda ? "lambda" : shortName(x.getOwner()) + "." + x.getName());
                            if (lambda) lambdas.add(x.getName());
                        } else if (o instanceof String s) {
                            t.append(':').append(hash(s));
                            u.append(':').append(hash(s));
                        }
                    }
                    add(t.toString(), u.toString());
                }

                @Override public void visitEnd() {
                    if (b.isEmpty()) return;   // 추상 메서드
                    try {
                        out.write(owner + "\t" + name + "\t" + desc + "\t" + b.substring(1) + "\t" + f.substring(1) + "\t" + String.join(",", lambdas) + "\n");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            };
        }
    }

    private static String shortName(String internal) { return internal.substring(internal.lastIndexOf('/') + 1); }

    /** 서술자에서 패키지를 뗀다. */
    private static String plain(String desc) { return desc.replaceAll("L[^;]*/", "L"); }

    private static String hash(Object constant) { return Integer.toHexString(String.valueOf(constant).hashCode()); }
}
