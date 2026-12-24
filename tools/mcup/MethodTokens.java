import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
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
 * jar 의 메서드마다 명령 토큰 한 줄을 적는다(mcup.py 의 입력): 클래스 \t 메서드 \t 서술자 \t 토큰….
 * 패키지 경로·지역 변수 번호·줄 번호·점프 거리는 빼서, 클래스가 다른 패키지로 옮겨졌을 뿐인 메서드는 같은 토큰이 된다.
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
            StringBuilder b = new StringBuilder();
            return new MethodVisitor(Opcodes.ASM9) {
                private void add(String token) { b.append(' ').append(token); }

                @Override public void visitInsn(int op) { add("i" + op); }
                @Override public void visitIntInsn(int op, int v) { add("n" + v); }
                @Override public void visitVarInsn(int op, int slot) { add("v" + op); }
                @Override public void visitTypeInsn(int op, String type) { add("t" + op + ":" + shortName(type)); }
                @Override public void visitFieldInsn(int op, String o, String n, String d) { add("f" + op + ":" + n); }
                @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) { add("m:" + n); }
                @Override public void visitJumpInsn(int op, Label l) { add("j" + op); }
                @Override public void visitIincInsn(int slot, int by) { add("n+" + by); }
                @Override public void visitTableSwitchInsn(int min, int max, Label d, Label... l) { add("sw" + l.length); }
                @Override public void visitLookupSwitchInsn(Label d, int[] keys, Label[] l) { add("ls" + Arrays.hashCode(keys)); }

                @Override public void visitLdcInsn(Object v) {
                    add("c:" + (v instanceof Type t ? shortName(t.getInternalName()) : hash(v)));
                }

                @Override public void visitInvokeDynamicInsn(String n, String d, Handle h, Object... bootstrap) {
                    StringBuilder t = new StringBuilder("d:" + n);
                    for (Object o : bootstrap) {
                        if (o instanceof Handle x) t.append(':').append(x.getName().startsWith("lambda$") ? "lambda" : x.getName());
                        else if (o instanceof String s) t.append(':').append(hash(s));
                    }
                    add(t.toString());
                }

                @Override public void visitEnd() {
                    if (b.isEmpty()) return;   // 추상 메서드
                    try {
                        out.write(owner + "\t" + name + "\t" + desc + "\t" + b.substring(1) + "\n");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            };
        }
    }

    private static String shortName(String internal) { return internal.substring(internal.lastIndexOf('/') + 1); }

    private static String hash(Object constant) { return Integer.toHexString(String.valueOf(constant).hashCode()); }
}
