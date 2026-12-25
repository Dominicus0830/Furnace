package org.domi.furnace.compat.nms;

import java.util.Map;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 예전엔 클래스였다가 인터페이스가 된 Bukkit 형을 부르는 옛 플러그인 바이트코드를 고친다(Paper 1.21.3 CraftBukkit {@code Commodore} 의
 * {@code CLASS_TO_INTERFACE} 와 같은 표·같은 규칙, api-version 과 상관없이 모든 플러그인).
 * <ul>
 *   <li>{@code INVOKEVIRTUAL} → {@code INVOKEINTERFACE}(그 밖의 호출도 인터페이스 표시) — 안 바꾸면 그 줄에서
 *       {@code IncompatibleClassChangeError: Found interface ..., but class was expected}.</li>
 *   <li>{@code INVOKESPECIAL}(상위 호출·상위 생성자)·상위 클래스 → 대신할 추상 클래스(InventoryView 는 {@code CraftAbstractInventoryView}).
 *       예전 열거형이던 형(표의 {@link #NOP})은 상속할 수 없으니 대신할 클래스가 없다.</li>
 *   <li>메서드 핸들 상수(람다·메서드 참조)도 같은 규칙: {@code H_INVOKEVIRTUAL} → {@code H_INVOKEINTERFACE}, {@code H_INVOKESPECIAL} → 대신할 클래스.</li>
 * </ul>
 * 새 API 로 컴파일한 플러그인은 이미 인터페이스 호출이라 바뀌는 것이 없다.
 */
final class ApiInterfaces extends ClassVisitor {

    /** 대신할 클래스가 없다(Paper 표의 "NOP" — 예전 열거형). */
    static final String NOP = "NOP";

    /** 옛 클래스 이름 → 상위 호출·상속을 대신 받을 클래스(Paper 1.21.3 표). */
    static final Map<String, String> CLASS_TO_INTERFACE = Map.ofEntries(
            Map.entry("org/bukkit/inventory/InventoryView", "org/bukkit/craftbukkit/inventory/CraftAbstractInventoryView"),
            Map.entry("org/bukkit/entity/Villager$Type", NOP),
            Map.entry("org/bukkit/entity/Villager$Profession", NOP),
            Map.entry("org/bukkit/entity/Frog$Variant", NOP),
            Map.entry("org/bukkit/entity/Cat$Type", NOP),
            Map.entry("org/bukkit/map/MapCursor$Type", NOP),
            Map.entry("org/bukkit/block/banner/PatternType", NOP),
            Map.entry("org/bukkit/Sound", NOP),
            Map.entry("org/bukkit/Art", NOP),
            Map.entry("org/bukkit/Fluid", NOP),
            Map.entry("org/bukkit/attribute/Attribute", NOP),
            Map.entry("org/bukkit/block/Biome", NOP));

    /** 변환기가 클래스를 열어 볼지 고르는 이름(상수 풀에 있어야 바꿀 것이 있다). */
    static final String[] OWNERS = CLASS_TO_INTERFACE.keySet().stream().sorted().toArray(String[]::new);

    private final boolean[] changed;

    /** @param changed 바꿨으면 {@code changed[1]} 을 켠다(변환기의 "호출을 바꿨다" 칸) */
    ApiInterfaces(ClassVisitor next, boolean[] changed) {
        super(Opcodes.ASM9, next);
        this.changed = changed;
    }

    private static String replacement(String owner) {
        String r = CLASS_TO_INTERFACE.get(owner);
        return r == null || r.equals(NOP) ? null : r;
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        String r = superName == null ? null : replacement(superName);
        if (r != null) {
            superName = r;
            changed[1] = true;
        }
        super.visit(version, access, name, signature, superName, interfaces);
    }

    /** 핸들 하나를 표대로 고친다(해당 없으면 그대로). */
    Object handle(Object o) {
        if (!(o instanceof Handle h) || !CLASS_TO_INTERFACE.containsKey(h.getOwner())) return o;
        int tag = h.getTag();
        Handle out;
        if (tag == Opcodes.H_INVOKESPECIAL) {
            String r = replacement(h.getOwner());
            if (r == null) return o;
            out = new Handle(tag, r, h.getName(), h.getDesc(), h.isInterface());
        } else if (tag == Opcodes.H_INVOKEVIRTUAL || tag == Opcodes.H_INVOKESTATIC) {
            out = new Handle(tag == Opcodes.H_INVOKEVIRTUAL ? Opcodes.H_INVOKEINTERFACE : tag, h.getOwner(), h.getName(), h.getDesc(), true);
        } else {
            return o;   // 필드·생성자 핸들은 해당 없음
        }
        changed[1] = true;
        return out;
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
        return mv == null ? null : new MethodVisitor(Opcodes.ASM9, mv) {
            @Override
            public void visitMethodInsn(int opcode, String owner, String mname, String desc, boolean itf) {
                if (!itf && CLASS_TO_INTERFACE.containsKey(owner)) {
                    if (opcode == Opcodes.INVOKESPECIAL) {
                        String r = replacement(owner);
                        if (r != null) {
                            owner = r;
                            changed[1] = true;
                        }
                    } else {
                        if (opcode == Opcodes.INVOKEVIRTUAL) opcode = Opcodes.INVOKEINTERFACE;
                        itf = true;
                        changed[1] = true;
                    }
                }
                super.visitMethodInsn(opcode, owner, mname, desc, itf);
            }

            @Override
            public void visitInvokeDynamicInsn(String iname, String desc, Handle bsm, Object... args) {
                Object[] out = args;
                for (int i = 0; i < args.length; i++) {
                    Object a = handle(args[i]);
                    if (a != args[i]) {
                        if (out == args) out = args.clone();
                        out[i] = a;
                    }
                }
                super.visitInvokeDynamicInsn(iname, desc, bsm, out);
            }

            @Override
            public void visitLdcInsn(Object value) { super.visitLdcInsn(handle(value)); }
        };
    }
}
