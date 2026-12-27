package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.i18n.CompatLang;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * shim 에 없는 NMS·CraftBukkit 심볼을 가리키는 명령을 그 자리의 {@link NmsTrap#call} 로 바꾼다(설계 H5 5.1, H7a).
 * 덫은 JVM 이 냈을 링크 오류 종류({@link UnsupportedNmsLink})를 던진다. 없는 클래스로의 {@code checkcast}·{@code instanceof} 는
 * JVM 처럼 값이 null 이면 통과한다({@link NmsTrap#castNull}·{@link NmsTrap#instanceOfNull} — 분기가 없어 프레임은 그대로다).
 *
 * <p>바꾸는 법: 원래 명령이 스택에서 꺼낼 값(인자·받는 객체)을 pop 으로 비우고, 덫을 부른 뒤, 원래 명령이 남길 값 자리에 기본값
 * (null·0)을 넣는다. 그래서 그 지점 뒤의 스택 모양이 원래와 같고 스택 맵 프레임을 다시 계산할 필요가 없다(덫이 늘 던지므로 기본값은
 * 실행되지 않는다). 없는 생성자({@code new X; dup; …; invokespecial X.<init>})는 {@code new} 를 {@code aconst_null} 로 바꾸고
 * 그 미초기화 값을 가리키던 프레임 칸을 null 로 고친다.
 *
 * <p>클래스 정의를 막는 경우(설계 5.4): 상위 클래스가 {@code net.minecraft.*} 이거나(shim 은 상속을 지원하지 않는다 — 등급 C),
 * 없는 CraftBukkit 클래스·없는 NMS 인터페이스를 상속하면 정의할 때 {@link UnsupportedNmsCall} 을 던진다.
 * CraftBukkit 상위 클래스는 있는데 생성자가 부르는 그 상위 생성자가 없으면(껍데기 멤버도 "없음" — T-264) 클래스가 없을 때처럼 껍데기로 만든다:
 * Craft 클래스가 Paper 이름으로 하나씩 생겨도 그 클래스를 상속한 플러그인 클래스는 같은 덫·계측으로 실패한다.
 */
final class NmsLinker extends ClassVisitor {

    private final NmsSymbols symbols;
    private final String plugin;
    private final Set<String> own;
    private final boolean[] changed;
    private final int changedIndex;
    private String self;
    private final String missingCraftConstructor;
    /** 플러그인 jar 클래스 머리(필드 리다이렉트 해석 — 플러그인 상속 클래스의 상위를 jar 안에서 따라간다). */
    private final NmsSymbols.Heads heads;

    /**
     * @param own     이 플러그인 jar 에 들어 있는 클래스(내부 이름) — NMS 이름이어도 플러그인 것이므로 판정하지 않는다
     * @param changed 바꾼 것이 있으면 {@code changed[changedIndex] = true}
     */
    NmsLinker(ClassVisitor next, NmsSymbols symbols, String plugin, Set<String> own, boolean[] changed, int changedIndex) {
        this(next, symbols, plugin, own, changed, changedIndex, null);
    }

    /** @param missingCraftConstructor 상위 CraftBukkit 클래스에 없는, 이 클래스 생성자가 부르는 상위 생성자({@link #missingCraftSuperConstructor}) — 있으면 껍데기 */
    NmsLinker(ClassVisitor next, NmsSymbols symbols, String plugin, Set<String> own, boolean[] changed, int changedIndex, String missingCraftConstructor) {
        this(next, symbols, plugin, own, changed, changedIndex, missingCraftConstructor, c -> null);
    }

    /** @param heads 플러그인 jar 클래스 머리(모르면 null 을 주는 것 — 그 클래스는 이 색인의 로더로 찾고, 없으면 필드 리다이렉트 해석 불가) */
    NmsLinker(ClassVisitor next, NmsSymbols symbols, String plugin, Set<String> own, boolean[] changed, int changedIndex, String missingCraftConstructor,
              NmsSymbols.Heads heads) {
        super(Opcodes.ASM9, next);
        this.heads = heads;
        this.missingCraftConstructor = missingCraftConstructor;
        this.symbols = symbols;
        this.plugin = plugin;
        this.own = own;
        this.changed = changed;
        this.changedIndex = changedIndex;
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        self = name;
        boolean isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
        if (missingCraftConstructor != null && superName != null && !own.contains(superName)) {
            String why = CompatLang.t("nms.no-craftbukkit-constructor", missingCraftConstructor);
            if (isInterface) throw refusal(name, superName, why);
            husk = refusal(name, superName, why, true);
            huskClass = dots(name);
            huskParent = dots(superName);
            huskWhy = why;
            if (symbols.isFinal(superName)) superName = "java/lang/Object";
        } else if (superName != null && !own.contains(superName) && inheritable(symbols, superName)) {
            inherit = superName;   // 상속해도 되는 shim(T-204 V5) — 그대로 정의하고 shim 에 없는 상위 생성자를 부르는 생성자만 덫
        } else if (superName != null && !own.contains(superName) && NmsSymbols.isNms(superName)
                && (superName.startsWith("net/minecraft/") || !symbols.hasClass(superName))) {
            String why = superName.startsWith("net/minecraft/") && symbols.hasClass(superName)
                    ? CompatLang.t("nms.grade-c", CompatLang.t("nms.grade-c.inherit"))
                    : NmsGrades.reason(superName);
            if (isInterface) throw refusal(name, superName, why);
            husk = refusal(name, superName, why, true);
            huskClass = dots(name);
            huskParent = dots(superName);
            huskWhy = why;
            // 상위 shim 이 없거나 final 이면(shim 에는 바닐라와 달리 final 인 클래스가 있다 — 상속하면 IncompatibleClassChangeError) Object 위에 껍데기를 세운다
            if (!symbols.hasClass(superName) || symbols.isFinal(superName)) superName = "java/lang/Object";
        }
        if (interfaces != null) {
            List<String> kept = new ArrayList<>(interfaces.length);
            for (String itf : interfaces) {
                if (!own.contains(itf) && NmsSymbols.isNms(itf) && !symbols.hasClass(itf)) {
                    if (isInterface) throw refusal(name, itf, NmsGrades.reason(itf));
                    if (husk == null) {
                        husk = refusal(name, itf, NmsGrades.reason(itf), true);
                        huskClass = dots(name);
                        huskParent = dots(itf);
                        huskWhy = NmsGrades.reason(itf);
                    }
                } else {
                    kept.add(itf);
                }
            }
            interfaces = kept.toArray(String[]::new);
        }
        if (husk != null) changed[changedIndex] = true;
        super.visit(version, access, name, signature, superName, interfaces);
    }

    /**
     * 껍데기 정의(N2b-6): NMS 클래스를 상속하거나 없는 NMS 인터페이스를 구현한 플러그인 클래스. 예전에는 정의를 거부했지만, 그러면 그 클래스를 가리키기만
     * 하는 코드(람다·메서드 참조·instanceof·정적 메서드)까지 실패한다 — FAWE 어댑터는 생성자의 필드 초기화에서 가짜 플레이어 클래스의 생성자 참조를 만든다.
     * 그래서 클래스는 정의하되(상위 shim 이 있으면 그 위에, 없으면 Object 위에, 없는 NMS 인터페이스는 뺀다) 생성자는 모두 거부 때와 같은 문구의
     * UnsupportedNmsCall 을 던지게 바꾸고, 인스턴스 메서드는 지운다(인스턴스가 생길 수 없으니 불릴 일이 없고, shim 의 final 메서드와 겹쳐 정의가 깨지는
     * 것을 막는다). 정적 멤버는 그대로다. 인터페이스는 지금처럼 정의를 거부한다.
     */
    private UnsupportedNmsCall husk;
    /** 상속해도 되는 shim 상위 클래스({@link NmsInheritable}) — 이 클래스가 그것을 바로 상속하면 그 내부 이름. */
    private String inherit;
    private String huskClass;
    private String huskParent;
    private String huskWhy;

    private static final java.util.Set<String> REFUSAL_WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private UnsupportedNmsCall refusal(String cls, String parent, String why) { return refusal(cls, parent, why, false); }

    private UnsupportedNmsCall refusal(String cls, String parent, String why, boolean asHusk) {
        String target = "extends " + dots(cls) + " -> " + dots(parent);
        // 정의 거부는 LinkageError 가 아니라 JVM 이 실패를 기억하지 않는다 — 다시 가리킬 때마다 오므로 WARN 은 (플러그인, 클래스)당 한 번
        var log = org.slf4j.LoggerFactory.getLogger("Furnace");
        if (NmsCompatReport.otherVersion(cls)) {
            // 다른 버전용 모듈(예: FAWE 의 v1_21_4·v26_1 어댑터)은 1.21.1 에서 쓰이지 않는다 — 버전 고르기가 차례로 찔러 보는 것이라 경고하지 않는다
            // (Paper 1.21.1 에서도 그 클래스는 링크에 실패한다). 시작 보고서도 이 클래스들을 "다른 버전"으로 빼고 센다.
            log.debug("Plugin {}: other-version module class {} definition refused - extends {}", plugin, dots(cls), dots(parent));
        } else if (asHusk) {
            // 껍데기는 정의할 때 알릴 일이 없다(실패한 것이 없고 가리키기만 하는 코드는 돈다) — 실제로 만들려 할 때 처음 한 번 WARN(NmsTrap.husk)
            log.debug("Plugin {}: class {} is defined as a husk (extends {})", plugin, dots(cls), dots(parent));
        } else if (REFUSAL_WARNED.add(plugin + '\0' + cls)) {
            log.warn(CompatLang.t("compat.nms-class-inherits", plugin, dots(cls), dots(parent), why));
        } else {
            log.debug("Plugin {}: class {} definition refused (again)", plugin, dots(cls));
        }
        return new UnsupportedNmsCall(target, why + " (plugin=" + plugin + ")");
    }

    /** 플러그인이 상속해도 되는 NMS shim 인가(있고 {@link NmsInheritable} 표시) — 시작 보고서도 같은 판정으로 등급 C 에서 뺀다. */
    static boolean inheritable(NmsSymbols symbols, String superName) {
        return superName.startsWith("net/minecraft/") && symbols.hasClass(superName) && symbols.isInheritable(superName);
    }

    /** 시험용. */
    static void resetRefusalWarnings() { REFUSAL_WARNED.clear(); }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        if (husk != null) {
            if (name.equals("<init>")) {
                MethodVisitor out = super.visitMethod(access, name, descriptor, null, null);
                if (out == null) return null;
                String message = husk.getMessage();
                String hClass = huskClass, hParent = huskParent, hWhy = huskWhy;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitEnd() {
                        out.visitCode();
                        out.visitLdcInsn(plugin);
                        out.visitLdcInsn(hClass);
                        out.visitLdcInsn(hParent);
                        out.visitLdcInsn(hWhy);
                        out.visitLdcInsn(message);
                        out.visitMethodInsn(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsTrap", "husk",
                                "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
                        out.visitInsn(Opcodes.ATHROW);
                        out.visitMaxs(5, Type.getArgumentsAndReturnSizes(descriptor) >> 2);
                        out.visitEnd();
                    }
                };
            }
            if ((access & Opcodes.ACC_STATIC) == 0) return null;   // 인스턴스 메서드는 지운다
        }
        MethodVisitor next = super.visitMethod(access, name, descriptor, signature, exceptions);
        if (next == null) return null;
        return new MethodNode(Opcodes.ASM9, access, name, descriptor, signature, exceptions) {
            @Override
            public void visitEnd() {
                String missingSuper = inherit != null && name.equals("<init>") ? missingSuperConstructor(this) : null;
                if (missingSuper != null) {
                    // 상속한 shim 에 없는 상위 생성자(바닐라 생성자 서술자) — 이 생성자는 JVM 처럼 그 자리에서 링크 오류. 상위 생성자를 못 부르니 몸 전체를 덫으로
                    changed[changedIndex] = true;
                    next.visitCode();
                    InsnList body = new InsnList();
                    emitTrap(body, dots(self) + "#<init>", missingSuper, NmsGrades.reason(inherit), UnsupportedNmsLink.METHOD);
                    body.add(new InsnNode(Opcodes.ACONST_NULL));
                    body.add(new InsnNode(Opcodes.ATHROW));
                    body.accept(next);
                    next.visitMaxs(5, Type.getArgumentsAndReturnSizes(descriptor) >> 2);
                    next.visitEnd();
                    return;
                }
                if (link(this)) changed[changedIndex] = true;
                accept(next);
            }
        };
    }

    /**
     * 상위가 있는 CraftBukkit 클래스({@code craftSuper})일 때, 이 클래스의 생성자가 부르는 상위 생성자({@code invokespecial} — 앞선 {@code new} 없는 것) 중
     * 호환 계층에 없는 것(껍데기 멤버 포함 — {@link NmsSymbols#hasMethod})의 이름, 다 있으면 null. 이름을 다시 붙인 뒤의 클래스를 본다.
     */
    static String missingCraftSuperConstructor(org.objectweb.asm.tree.ClassNode cls, String craftSuper, NmsSymbols symbols) {
        for (MethodNode mn : cls.methods) {
            if (!mn.name.equals("<init>")) continue;
            int pendingNews = 0;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() == Opcodes.NEW) pendingNews++;
                if (!(insn instanceof MethodInsnNode m) || m.getOpcode() != Opcodes.INVOKESPECIAL || !m.name.equals("<init>")) continue;
                if (pendingNews > 0) {
                    pendingNews--;
                    continue;
                }
                if (m.owner.equals(craftSuper) && !symbols.hasMethod(craftSuper, "<init>", m.desc)) {
                    StringJoiner args = new StringJoiner(", ", "(", ")");
                    for (Type t : Type.getArgumentTypes(m.desc)) args.add(simple(t.getClassName()));
                    return dots(craftSuper) + "#<init>" + args;
                }
                break;   // 이 생성자의 상위·this(...) 호출은 하나다
            }
        }
        return null;
    }

    /** 생성자가 부르는 상속한 shim 의 상위 생성자({@code invokespecial} — 앞선 {@code new} 없는 것)가 shim 에 없으면 그 이름, 아니면 null. */
    private String missingSuperConstructor(MethodNode mn) {
        int pendingNews = 0;
        for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.NEW) pendingNews++;
            if (!(insn instanceof MethodInsnNode m) || m.getOpcode() != Opcodes.INVOKESPECIAL || !m.name.equals("<init>")) continue;
            if (pendingNews > 0) {
                pendingNews--;
                continue;
            }
            if (!m.owner.equals(inherit)) return null;   // this(...) 위임 — 그 생성자가 따로 판정된다
            if (symbols.declaresMethod(inherit, "<init>", m.desc)) {
                // 바닐라 목표의 손 생성자는 서버 목표를 만든다 — 하위 클래스는 쌍둥이(Paper 몸통)가 살아 있을 때만 부를 수 있다
                String twin = ownGoalTwin(m.desc);
                if (!symbols.declaresMethod(inherit, "<init>", twin) || symbols.hasMethod(inherit, "<init>", twin)) return null;
            }
            StringJoiner args = new StringJoiner(", ", "(", ")");
            for (Type t : Type.getArgumentTypes(m.desc)) args.add(simple(t.getClassName()));
            return dots(inherit) + "#<init>" + args;
        }
        return null;
    }

    /** 목표 생성자 서술자 → 쌍둥이 생성자 서술자({@link NmsOwnGoal}). */
    private static String ownGoalTwin(String desc) { return desc.substring(0, desc.length() - 2) + "L" + NmsOwnGoal.class.getName().replace('.', '/') + ";)V"; }

    // ------------------------------------------------------------------ 한 메서드

    /** 이 클래스를 쓰는 플러그인이 있으면 접속자 찾기가 저장 파일의 자리를 잡는다({@link NmsPlayerFiles}). */
    private static final String PLAYER_FILES = "net/minecraft/world/level/storage/PlayerDataStorage", PLAYER_FILES_DESC = "L" + PLAYER_FILES + ";";

    /** 바꾼 것이 있으면 true. */
    private boolean link(MethodNode mn) {
        InsnList code = mn.instructions;
        if (code.size() == 0) return false;
        boolean any = false;
        int line = -1;
        Deque<TypeInsnNode> pendingNew = new ArrayDeque<>();
        Map<TypeInsnNode, Boolean> nullNews = new IdentityHashMap<>();   // aconst_null 로 바꿀 new (값: 덫을 거기서 부르는가)
        List<Runnable> edits = new ArrayList<>();
        for (AbstractInsnNode insn = code.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LineNumberNode ln) {
                line = ln.line;
                continue;
            }
            String site = dots(self) + "#" + mn.name + (line >= 0 ? ":" + line : "");
            final AbstractInsnNode at = insn;
            switch (insn) {
                case TypeInsnNode t when t.getOpcode() == Opcodes.NEW -> {
                    pendingNew.push(t);
                    if (missingClass(t.desc)) nullNews.put(t, Boolean.TRUE);
                }
                case TypeInsnNode t -> {
                    if (!missingClass(t.desc)) break;
                    String target = dots(NmsSymbols.element(t.desc));
                    String why = NmsGrades.reason(t.desc);
                    switch (t.getOpcode()) {
                        case Opcodes.CHECKCAST -> edits.add(() -> nullPass(code, at, site, target, why, false));
                        case Opcodes.INSTANCEOF -> edits.add(() -> nullPass(code, at, site, target, why, true));
                        default -> edits.add(() -> replace(code, at, List.of(Type.INT_TYPE), site, target, why, CLASS,
                                Type.getObjectType("java/lang/Object")));   // ANEWARRAY: 개수 하나
                    }
                    any = true;
                }
                case MethodInsnNode m -> {
                    if (m.owner.equals(PLAYER_FILES)) NmsPlayerFiles.arm(plugin);
                    TypeInsnNode matched = null;
                    if (m.getOpcode() == Opcodes.INVOKESPECIAL && m.name.equals("<init>")) {
                        for (TypeInsnNode n : pendingNew) {
                            if (n.desc.equals(m.owner)) { matched = n; break; }
                        }
                        if (matched != null) pendingNew.removeFirstOccurrence(matched);
                    }
                    if (matched == null && inherit != null && m.owner.equals(inherit) && m.getOpcode() == Opcodes.INVOKESPECIAL && m.name.equals("<init>")
                            && symbols.hasMethod(m.owner, "<init>", ownGoalTwin(m.desc))) {
                        // 바닐라 목표를 상속한 플러그인 목표(2026-12-22): 상위 생성자를 Paper 몸통 쌍둥이로 — 재정의한 메서드를 서버가 부른다
                        edits.add(() -> {
                            code.insertBefore(m, new InsnNode(Opcodes.ACONST_NULL));
                            m.desc = ownGoalTwin(m.desc);
                            mn.maxStack++;
                        });
                        any = true;
                        break;
                    }
                    Miss target = missingMethod(m.owner, m.name, m.desc);
                    if (target == null) break;
                    if (m.getOpcode() == Opcodes.INVOKESPECIAL && m.name.equals("<init>")) {
                        if (matched == null) break;   // 상위 생성자 호출 — NMS 상속은 visit 에서 이미 막았다
                        nullNews.putIfAbsent(matched, Boolean.FALSE);
                    }
                    List<Type> pops = new ArrayList<>(List.of(Type.getArgumentTypes(m.desc)));
                    if (m.getOpcode() != Opcodes.INVOKESTATIC) pops.addFirst(Type.getObjectType("java/lang/Object"));
                    Type ret = m.name.equals("<init>") ? Type.VOID_TYPE : Type.getReturnType(m.desc);
                    String why = NmsGrades.reason(m.owner);
                    edits.add(() -> replace(code, at, pops, site, target.target(), why, target.kind(), ret));
                    any = true;
                }
                case FieldInsnNode f -> {
                    if (f.desc.equals(PLAYER_FILES_DESC)) NmsPlayerFiles.arm(plugin);
                    if ((f.getOpcode() == Opcodes.GETFIELD || f.getOpcode() == Opcodes.PUTFIELD) && symbols.mayRedirect(f.name, f.desc)) {
                        boolean put = f.getOpcode() == Opcodes.PUTFIELD;
                        Redirected rd = redirected(f.owner, f.name, f.desc, put, false);
                        if (rd != null) {
                            if (rd.to() != null) {
                                // GETFIELD O.f:T → INVOKESTATIC get(LDecl;)T, PUTFIELD → set(LDecl;T)V — 스택 모양이 같고 O 는 Decl 의 하위라 프레임은 그대로
                                NmsSymbols.FieldRedirect to = rd.to();
                                edits.add(() -> code.set(at, new MethodInsnNode(Opcodes.INVOKESTATIC, to.accessor(), put ? to.setter() : to.getter(),
                                        put ? to.setterDesc() : to.getterDesc(), false)));
                            } else {
                                Type ft = Type.getType(f.desc);
                                List<Type> pops = put ? List.of(Type.getObjectType("java/lang/Object"), ft) : List.of(Type.getObjectType("java/lang/Object"));
                                Type r = put ? Type.VOID_TYPE : ft;
                                edits.add(() -> replace(code, at, pops, site, rd.target(), rd.why(), rd.kind(), r));
                            }
                            any = true;
                            break;
                        }
                    }
                    Miss target = missingField(f.owner, f.name, f.desc);
                    if (target == null) break;
                    Type ft = Type.getType(f.desc);
                    List<Type> pops = new ArrayList<>();
                    Type ret = Type.VOID_TYPE;
                    switch (f.getOpcode()) {
                        case Opcodes.GETFIELD -> { pops.add(Type.getObjectType("java/lang/Object")); ret = ft; }
                        case Opcodes.PUTFIELD -> { pops.add(Type.getObjectType("java/lang/Object")); pops.add(ft); }
                        case Opcodes.GETSTATIC -> ret = ft;
                        default -> pops.add(ft);
                    }
                    String why = NmsGrades.reason(f.owner);
                    Type r = ret;
                    edits.add(() -> replace(code, at, pops, site, target.target(), why, target.kind(), r));
                    any = true;
                }
                case LdcInsnNode l when l.cst instanceof Type ty && (ty.getSort() == Type.OBJECT || ty.getSort() == Type.ARRAY) -> {
                    if (!missingClass(ty.getInternalName())) break;
                    String target = dots(NmsSymbols.element(ty.getInternalName()));
                    String why = NmsGrades.reason(ty.getInternalName());
                    edits.add(() -> replace(code, at, List.of(), site, target, why, CLASS, Type.getObjectType("java/lang/Class")));
                    any = true;
                }
                case LdcInsnNode l when l.cst instanceof Type ty && ty.getSort() == Type.METHOD -> {
                    Miss miss = missingInMethodType(ty.getDescriptor());
                    if (miss == null) break;
                    edits.add(() -> replace(code, at, List.of(), site, miss.target(), NmsGrades.reason(miss.owner()), CLASS,
                            Type.getObjectType("java/lang/invoke/MethodType")));
                    any = true;
                }
                case LdcInsnNode l when l.cst instanceof Handle h && fieldHandle(h) -> {
                    Redirected rd = redirected(h);
                    if (rd == null) break;
                    if (rd.to() != null) {
                        Handle to = accessorHandle(h, rd.to());
                        edits.add(() -> l.cst = to);
                    } else {
                        edits.add(() -> replace(code, at, List.of(), site, rd.target(), rd.why(), rd.kind(), Type.getObjectType("java/lang/invoke/MethodHandle")));
                    }
                    any = true;
                }
                case LdcInsnNode l when l.cst instanceof Handle h -> {
                    Miss miss = missingInHandle(h);
                    if (miss == null) break;
                    edits.add(() -> replace(code, at, List.of(), site, miss.target(), NmsGrades.reason(miss.owner()), miss.kind(),
                            Type.getObjectType("java/lang/invoke/MethodHandle")));
                    any = true;
                }
                case MultiANewArrayInsnNode a -> {
                    if (!missingClass(a.desc)) break;
                    List<Type> pops = new ArrayList<>();
                    for (int i = 0; i < a.dims; i++) pops.add(Type.INT_TYPE);
                    String target = dots(NmsSymbols.element(a.desc));
                    String why = NmsGrades.reason(a.desc);
                    edits.add(() -> replace(code, at, pops, site, target, why, CLASS, Type.getObjectType("java/lang/Object")));
                    any = true;
                }
                case InvokeDynamicInsnNode d -> {
                    // 호출 자리 서술자·부트스트랩 인자(메서드 핸들·MethodType)가 가리키는 없는 클래스·멤버 — JVM 은 링크 때 그것들을 해석한다
                    Miss miss = missingInMethodType(d.desc);
                    for (int ai = 0; ai < d.bsmArgs.length; ai++) {
                        Object arg = d.bsmArgs[ai];
                        if (miss != null) break;
                        if (arg instanceof Handle h && fieldHandle(h)) {
                            Redirected rd = redirected(h);
                            if (rd == null) continue;
                            if (rd.to() != null) {
                                int idx = ai;
                                Handle to = accessorHandle(h, rd.to());
                                edits.add(() -> d.bsmArgs[idx] = to);
                                any = true;
                            } else {
                                miss = new Miss(rd.target(), rd.kind(), h.getOwner(), rd.why());
                            }
                        }
                        else if (arg instanceof Handle h) miss = missingInHandle(h);
                        else if (arg instanceof Type ty && ty.getSort() == Type.METHOD) miss = missingInMethodType(ty.getDescriptor());
                        else if (arg instanceof Type ty && (ty.getSort() == Type.OBJECT || ty.getSort() == Type.ARRAY) && missingClass(ty.getInternalName())) {
                            miss = new Miss(dots(NmsSymbols.element(ty.getInternalName())), CLASS, ty.getInternalName());
                        }
                    }
                    if (miss == null) break;
                    List<Type> pops = List.of(Type.getArgumentTypes(d.desc));
                    Type ret = Type.getReturnType(d.desc);
                    Miss m = miss;
                    edits.add(() -> replace(code, at, pops, site, m.target(), m.why() != null ? m.why() : NmsGrades.reason(m.owner()), m.kind(), ret));
                    any = true;
                }
                default -> { }
            }
        }
        if (!any) return false;
        // new 바꾸기는 다른 편집보다 먼저(같은 목록을 고친다 — 순서와 상관없이 노드 단위라 안전)
        Set<LabelNode> nulled = new HashSet<>();
        String siteOfNew = dots(self) + "#" + mn.name;
        for (Map.Entry<TypeInsnNode, Boolean> e : nullNews.entrySet()) {
            TypeInsnNode n = e.getKey();
            for (AbstractInsnNode p = n.getPrevious(); p != null && p.getOpcode() < 0; p = p.getPrevious()) {
                if (p instanceof LabelNode l) nulled.add(l);
            }
            InsnList rep = new InsnList();
            if (e.getValue()) emitTrap(rep, siteOfNew + lineOf(n), dots(n.desc), NmsGrades.reason(n.desc), CLASS);
            rep.add(new InsnNode(Opcodes.ACONST_NULL));
            code.insertBefore(n, rep);
            code.remove(n);
        }
        for (Runnable r : edits) r.run();
        if (!nulled.isEmpty()) {
            for (AbstractInsnNode p = code.getFirst(); p != null; p = p.getNext()) {
                if (p instanceof FrameNode f) {
                    replaceUninit(f.local, nulled);
                    replaceUninit(f.stack, nulled);
                }
            }
        }
        return true;
    }

    private static String lineOf(AbstractInsnNode n) {
        for (AbstractInsnNode p = n.getPrevious(); p != null; p = p.getPrevious()) {
            if (p instanceof LineNumberNode ln) return ":" + ln.line;
        }
        return "";
    }

    private static void replaceUninit(List<Object> types, Set<LabelNode> nulled) {
        if (types == null) return;
        for (int i = 0; i < types.size(); i++) {
            if (types.get(i) instanceof LabelNode l && nulled.contains(l)) types.set(i, Opcodes.NULL);
        }
    }

    private static final int CLASS = UnsupportedNmsLink.CLASS;

    /** 없는 클래스 판정 결과: 대상 이름, 덫 종류({@link UnsupportedNmsLink}), 이유를 고를 소유 클래스(why 가 있으면 그 이유). */
    private record Miss(String target, int kind, String owner, String why) {
        Miss(String target, int kind, String owner) { this(target, kind, owner, null); }
    }

    /**
     * checkcast·instanceof 를 [값 그대로 두고 문자열 4개, 정적 호출] 로 바꾼다. checkcast 는 뒤에 aconst_null(결과 자리), instanceof 는
     * 호출이 int 를 돌려준다. 분기가 없어 스택 맵 프레임을 고칠 필요가 없다.
     */
    private void nullPass(InsnList code, AbstractInsnNode at, String site, String target, String why, boolean instanceOf) {
        InsnList rep = new InsnList();
        rep.add(new LdcInsnNode(plugin));
        rep.add(new LdcInsnNode(site));
        rep.add(new LdcInsnNode(target));
        rep.add(new LdcInsnNode(why));
        String d = "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)" + (instanceOf ? "I" : "V");
        rep.add(new MethodInsnNode(Opcodes.INVOKESTATIC, Type.getInternalName(NmsTrap.class), instanceOf ? "instanceOfNull" : "castNull", d, false));
        if (!instanceOf) rep.add(new InsnNode(Opcodes.ACONST_NULL));
        code.insertBefore(at, rep);
        code.remove(at);
    }

    /** at 을 [pops 비우기, 덫, 기본값 넣기] 로 바꾼다. pops 는 스택 아래→위 순서. */
    private void replace(InsnList code, AbstractInsnNode at, List<Type> pops, String site, String target, String why, int kind, Type push) {
        InsnList rep = new InsnList();
        for (int i = pops.size() - 1; i >= 0; i--) rep.add(new InsnNode(pops.get(i).getSize() == 2 ? Opcodes.POP2 : Opcodes.POP));
        emitTrap(rep, site, target, why, kind);
        switch (push.getSort()) {
            case Type.VOID -> { }
            case Type.BOOLEAN, Type.CHAR, Type.BYTE, Type.SHORT, Type.INT -> rep.add(new InsnNode(Opcodes.ICONST_0));
            case Type.LONG -> rep.add(new InsnNode(Opcodes.LCONST_0));
            case Type.FLOAT -> rep.add(new InsnNode(Opcodes.FCONST_0));
            case Type.DOUBLE -> rep.add(new InsnNode(Opcodes.DCONST_0));
            default -> rep.add(new InsnNode(Opcodes.ACONST_NULL));
        }
        code.insertBefore(at, rep);
        code.remove(at);
    }

    private void emitTrap(InsnList rep, String site, String target, String why, int kind) {
        rep.add(new LdcInsnNode(plugin));
        rep.add(new LdcInsnNode(site));
        rep.add(new LdcInsnNode(target));
        rep.add(new LdcInsnNode(why));
        rep.add(new InsnNode(Opcodes.ICONST_0 + kind));
        rep.add(new MethodInsnNode(Opcodes.INVOKESTATIC, Type.getInternalName(NmsTrap.class), "call",
                "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;I)V", false));
    }

    // ------------------------------------------------------------------ 필드 리다이렉트(설계 shell-refs-and-field-redirect-2026-11-27 4.3)

    /** 리다이렉트 판정: to 가 있으면 그 접근자로 바꾸고, 없으면 덫(target·why·kind). */
    private record Redirected(NmsSymbols.FieldRedirect to, String target, String why, int kind) {}

    private static boolean fieldHandle(Handle h) { return h.getTag() == Opcodes.H_GETFIELD || h.getTag() == Opcodes.H_PUTFIELD; }

    /** 필드 핸들 상수. 리다이렉트 대상이 아니면 기존 판정(없으면 덫, 있으면 그대로)을 같은 꼴로 돌려준다. */
    private Redirected redirected(Handle h) {
        if (symbols.mayRedirect(h.getName(), h.getDesc())) {
            Redirected rd = redirected(h.getOwner(), h.getName(), h.getDesc(), h.getTag() == Opcodes.H_PUTFIELD, true);
            if (rd != null) return rd;
        }
        Miss m = missingInHandle(h);
        return m == null ? null : new Redirected(null, m.target(), NmsGrades.reason(m.owner()), m.kind());
    }

    /** 필드 핸들 → 접근자 정적 메서드 핸들(소유가 선언 클래스와 같을 때만 불린다 — 형식 (Decl)T·(Decl,T)V 가 같다). */
    private Handle accessorHandle(Handle h, NmsSymbols.FieldRedirect to) {
        boolean put = h.getTag() == Opcodes.H_PUTFIELD;
        NmsFieldLinks.linked(plugin, fieldTarget(to.decl(), to.name(), to.desc()));
        return new Handle(Opcodes.H_INVOKESTATIC, to.accessor(), put ? to.setter() : to.getter(), put ? to.setterDesc() : to.getterDesc(), false);
    }

    /**
     * 인스턴스 필드 접근 하나를 리다이렉트 색인으로 푼다. null 이면 리다이렉트와 상관없음(플러그인·라이브러리 클래스가 선언했거나 어디에도 없음 — 기존 판정).
     * 소유가 플러그인 클래스·비 NMS 여도 끝까지 푼다(검토 3): 못 풀면 덫, 읽기 전용에 쓰기면 덫, Paper 에서 못 닿는 접근이면 접근 덫.
     */
    private Redirected redirected(String owner, String name, String desc, boolean put, boolean handle) {
        NmsSymbols.FieldResolution r = symbols.resolveField(owner, name, desc, heads);
        String target = fieldTarget(NmsSymbols.element(owner), name, desc);
        switch (r.outcome()) {
            case UNRESOLVABLE -> {
                return new Redirected(null, target, CompatLang.t("nms.field-redirect-unresolved", dots(r.at())), UnsupportedNmsLink.FIELD);
            }
            case REDIRECT -> {
                NmsSymbols.FieldRedirect to = r.redirect();
                String denied = accessDenied(to, NmsSymbols.element(owner), handle);
                if (denied != null) return new Redirected(null, target, CompatLang.t("nms.field-redirect-access", denied, dots(self)), UnsupportedNmsLink.ACCESS);
                if (put && to.setter() == null) return new Redirected(null, target, CompatLang.t("nms.field-redirect-read-only"), UnsupportedNmsLink.FIELD);
                if (handle && !NmsSymbols.element(owner).equals(to.decl())) {
                    return new Redirected(null, target, CompatLang.t("nms.field-redirect-handle", dots(to.decl())), UnsupportedNmsLink.FIELD);
                }
                if (!handle) NmsFieldLinks.linked(plugin, fieldTarget(to.decl(), name, desc));
                return new Redirected(to, null, null, 0);
            }
            default -> { return null; }
        }
    }

    /**
     * JVM 접근 검사(JVMS 5.4.4)와 protected 받는 쪽 검사(검증기 4.10.1.8)를 Paper 플래그로 한다. 되면 null, 안 되면 Paper 의 접근 종류.
     * 플러그인 클래스는 NMS 와 다른 로더라 같은 실행 패키지일 수 없다 — package·private 는 늘 막힌다.
     */
    private String accessDenied(NmsSymbols.FieldRedirect to, String owner, boolean handle) {
        int a = to.access();
        if ((a & Opcodes.ACC_PUBLIC) != 0) return null;
        if ((a & Opcodes.ACC_PRIVATE) != 0) return "private";
        if ((a & Opcodes.ACC_PROTECTED) == 0) return "package-private";
        // protected: 부르는 클래스가 선언 클래스의 하위이고, 받는 객체의 정적 형식이 부르는 클래스(또는 그 하위)여야 한다.
        // 핸들은 형식이 (부르는 클래스)T 로 좁혀져 접근자 형식 (Decl)T 와 달라지므로 바꾸지 않는다
        if (handle) return "protected";
        if (Boolean.TRUE.equals(symbols.isSubclass(self, to.decl(), heads)) && Boolean.TRUE.equals(symbols.isSubclass(owner, self, heads))) return null;
        return "protected";
    }

    // ------------------------------------------------------------------ 판정

    private boolean judged(String owner) {
        String e = NmsSymbols.element(owner);
        return e != null && !own.contains(e) && symbols.linkJudged(e);
    }

    private boolean missingClass(String internalName) {
        return judged(internalName) && !symbols.hasClass(internalName);
    }

    /** 없으면 판정 결과, 있으면(또는 판정 대상 아님) null. 소유 클래스가 없으면 JVM 처럼 클래스 없음 종류. */
    private Miss missingMethod(String owner, String name, String desc) {
        if (!judged(owner)) return null;
        if (!symbols.hasClass(owner)) return new Miss(dots(NmsSymbols.element(owner)), CLASS, owner);
        if (symbols.hasMethod(owner, name, desc)) return null;
        return new Miss(methodTarget(owner, name, desc), UnsupportedNmsLink.METHOD, owner);
    }

    private Miss missingField(String owner, String name, String desc) {
        if (!judged(owner)) return null;
        if (!symbols.hasClass(owner)) return new Miss(dots(NmsSymbols.element(owner)), CLASS, owner);
        if (symbols.hasField(owner, name, desc)) return null;
        return new Miss(fieldTarget(owner, name, desc), UnsupportedNmsLink.FIELD, owner);
    }

    /** 메서드 서술자의 인자·반환형 중 없는 클래스. */
    private Miss missingInMethodType(String methodDesc) {
        Type mt = Type.getMethodType(methodDesc);
        List<Type> types = new ArrayList<>(List.of(mt.getArgumentTypes()));
        types.add(mt.getReturnType());
        for (Type t : types) {
            if ((t.getSort() == Type.OBJECT || t.getSort() == Type.ARRAY) && missingClass(t.getInternalName())) {
                return new Miss(dots(NmsSymbols.element(t.getInternalName())), CLASS, t.getInternalName());
            }
        }
        return null;
    }

    /** 메서드 핸들 상수: 멤버가 없거나, 그 서술자에 없는 클래스가 있으면. */
    private Miss missingInHandle(Handle h) {
        Miss m = h.getTag() <= Opcodes.H_PUTSTATIC ? missingField(h.getOwner(), h.getName(), h.getDesc())
                : missingMethod(h.getOwner(), h.getName(), h.getDesc());
        if (m != null) return m;
        if (h.getTag() <= Opcodes.H_PUTSTATIC) {
            Type ft = Type.getType(h.getDesc());
            if ((ft.getSort() == Type.OBJECT || ft.getSort() == Type.ARRAY) && missingClass(ft.getInternalName())) {
                return new Miss(dots(NmsSymbols.element(ft.getInternalName())), CLASS, ft.getInternalName());
            }
            return null;
        }
        return missingInMethodType(h.getDesc());
    }

    /** 없는 메서드의 이름표. 덫이 던질 때와 로드 때 보고(compat gaps)가 같은 함수로 만들어 한 심볼이 한 줄이 된다. */
    static String methodTarget(String owner, String name, String desc) {
        StringJoiner args = new StringJoiner(", ", "(", ")");
        for (Type t : Type.getArgumentTypes(desc)) args.add(simple(t.getClassName()));
        return dots(owner) + "#" + name + args;
    }

    /** 없는 필드의 이름표(위와 같은 이유로 한 곳에서 만든다). */
    static String fieldTarget(String owner, String name, String desc) {
        return dots(owner) + "#" + name + " : " + simple(Type.getType(desc).getClassName());
    }

    private static String simple(String className) {
        int d = className.lastIndexOf('.');
        return d < 0 ? className : className.substring(d + 1);
    }

    static String dots(String internalName) { return internalName == null ? "?" : internalName.replace('/', '.'); }
}
