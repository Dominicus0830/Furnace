import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 부르면 {@code UnsupportedNmsCall} 이 나는 서버 내부 메서드를 바이트코드에서 센다.
 * 출력: {@code 클래스#이름설명자<TAB>종류}. 종류는 {@code m}(늘 던짐)·{@code cond}(분기가 있어 경우에 따라)·{@code clinit}(클래스 준비 때)·{@code syn}(합성).
 * 인자는 jar 들. 같은 클래스가 여럿이면 앞의 것을 본다(껍데기 jar 가 먼저).
 */
public final class ThrowingMethods {
    private static final String[] SERVER = {"net/minecraft/", "com/mojang/math/", "org/bukkit/craftbukkit/", "io/papermc/", "com/destroystokyo/",
            "co/aikar/", "org/spigotmc/", "ca/spottedleaf/"};

    public static void main(String[] args) throws Exception {
        Map<String, byte[]> classes = new LinkedHashMap<>();
        for (String jar : args) {
            try (ZipFile zip = new ZipFile(Path.of(jar).toFile())) {
                for (var en = zip.entries(); en.hasMoreElements(); ) {
                    var e = en.nextElement();
                    if (e.getName().endsWith(".class") && server(e.getName())) classes.putIfAbsent(e.getName(), zip.getInputStream(e).readAllBytes());
                }
            }
        }
        long[] total = new long[1];
        for (byte[] b : classes.values()) {
            ClassReader reader = new ClassReader(b);
            String owner = reader.getClassName();
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) return null;
                    total[0]++;
                    return new Scan(owner + "#" + name + desc, name.equals("<clinit>") ? "clinit" : (access & Opcodes.ACC_SYNTHETIC) != 0 ? "syn" : "m");
                }
            }, 0);
        }
        System.err.println("methods=" + total[0]);
    }

    private static boolean server(String n) {
        for (String p : SERVER) if (n.startsWith(p)) return true;
        return false;
    }

    private static final class Scan extends MethodVisitor {
        private final String member;
        private final String kind;
        private boolean throwing;
        private boolean branches;

        Scan(String member, String kind) {
            super(Opcodes.ASM9);
            this.member = member;
            this.kind = kind;
        }

        @Override public void visitJumpInsn(int op, Label l) { branches = true; }
        @Override public void visitTableSwitchInsn(int min, int max, Label d, Label... l) { branches = true; }
        @Override public void visitLookupSwitchInsn(Label d, int[] k, Label[] l) { branches = true; }

        @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
            if (owner.equals("org/domi/furnace/compat/nms/NmsShell") && name.startsWith("unsupported")) throwing = true;
        }

        @Override public void visitEnd() {
            if (throwing) System.out.println(member + "\t" + (branches ? "cond" : kind));
        }
    }
}
