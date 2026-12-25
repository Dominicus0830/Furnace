package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.Remapper;

/**
 * Spigot 이름 플러그인 바이트코드의 NMS 참조를 Mojang 이름으로 바꾸는 ASM {@link Remapper}(H7d). 변환기는 이것을 CraftBukkit 접미사 풀기와
 * 한 번에 건다: 클래스 이름은 먼저 Spigot → Mojang, 그 다음 접미사 풀기. 멤버 이름은 ASM 이 원래(Spigot) 소유자·서술자로 묻는다.
 *
 * <p>상속된 멤버를 찾는 위 클래스 사슬은 이 서버의 shim 클래스 파일({@link NmsSymbols}, Mojang 이름)에서 얻는다 — shim 이 없는 클래스의
 * 멤버는 어차피 덫에 걸리므로 그 사슬이면 충분하다. 플러그인 자기 클래스({@code own})는 바꾸지 않는다.
 */
final class SpigotRemapper extends Remapper {

    private final SpigotMappings mappings;
    private final NmsSymbols symbols;
    private final Set<String> own;
    /** 플러그인 클래스의 원래(Spigot) 이름 머리 — 위 클래스·인터페이스와 선언한 필드("이름 서술자"). null 이면 모름(물려받은 멤버를 바꾸지 않는다). */
    private final java.util.function.Function<String, NmsSymbols.ClassHead> ownHeads;

    SpigotRemapper(SpigotMappings mappings, NmsSymbols symbols, Set<String> own) { this(mappings, symbols, own, null); }

    SpigotRemapper(SpigotMappings mappings, NmsSymbols symbols, Set<String> own, java.util.function.Function<String, NmsSymbols.ClassHead> ownHeads) {
        this.mappings = mappings;
        this.symbols = symbols;
        this.own = own;
        this.ownHeads = ownHeads;
    }

    @Override
    public String map(String internalName) {
        if (own.contains(internalName) || !internalName.startsWith("net/minecraft/") && !internalName.startsWith("com/mojang/")) return internalName;
        String m = mappings.mapClass(internalName);
        return m != null ? m : internalName;
    }

    @Override
    public String mapMethodName(String owner, String name, String descriptor) {
        if (own.contains(owner)) return inheritedMethod(owner, name, descriptor);
        if (skip(owner)) return name;
        return mappings.mapMethod(owner, name, descriptor, this::supers);
    }

    @Override
    public String mapFieldName(String owner, String name, String descriptor) {
        if (own.contains(owner)) return inheritedField(owner, name, descriptor);
        if (skip(owner)) return name;
        return mappings.mapField(owner, name, descriptor, this::supers);
    }

    /** 람다·메서드 참조가 NMS 함수형 인터페이스를 구현하면 그 인터페이스 메서드 이름도 바꾼다(ASM 9.7 은 SAM 서술자를 주지 않아 이름만으로). */
    @Override
    public String mapInvokeDynamicMethodName(String name, String descriptor) {
        Type itf = Type.getReturnType(descriptor);
        if (itf.getSort() == Type.OBJECT && !skip(itf.getInternalName())) {
            return mappings.mapMethodAnyDesc(itf.getInternalName(), name, this::supers);
        }
        return name;
    }

    /**
     * 플러그인 클래스의 메서드(선언과 그 클래스를 소유로 부른 것): 플러그인 클래스 사슬 위의 NMS 조상이 같은 이름·서술자를 가지면 그 Mojang 이름.
     * Spigot 서버에서는 같은 이름·서술자면 덮어쓰기라(예: ChunkGenerator 하위 클래스의 a(Blender,…) = fillFromNoise) 이름을 함께 바꿔야
     * 서버가 부르는 메서드가 플러그인 몸통으로 간다. 선언과 호출이 같은 소유·이름·서술자로 물으므로 같은 이름으로 풀린다.
     */
    private String inheritedMethod(String owner, String name, String descriptor) {
        if (ownHeads == null || name.startsWith("<")) return name;
        for (String a : nmsAncestors(owner, null)) {
            String r = mappings.mapMethodInherited(a, name, descriptor, this::supers);
            if (r != null) return r;
        }
        return name;
    }

    /** 플러그인 클래스 필드: 플러그인 사슬에서 먼저 선언한 것이 있으면 그대로, 없으면 NMS 조상의 Mojang 이름. */
    private String inheritedField(String owner, String name, String descriptor) {
        if (ownHeads == null) return name;
        for (String a : nmsAncestors(owner, name + ' ' + descriptor)) {
            String r = mappings.mapFieldInherited(a, name, descriptor, this::supers);
            if (r != null) return r;
        }
        return name;
    }

    /** 플러그인 클래스 사슬을 따라 처음 만나는 NMS 조상(Spigot 이름). {@code field} 를 플러그인 클래스가 선언하면 거기서 멈춘다(빈 목록). */
    private List<String> nmsAncestors(String owner, String field) {
        List<String> out = new ArrayList<>();
        java.util.ArrayDeque<String> q = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        q.add(owner);
        while (!q.isEmpty()) {
            String c = q.poll();
            if (!seen.add(c)) continue;
            if (!own.contains(c)) {
                if (!skip(c)) out.add(c);
                continue;
            }
            NmsSymbols.ClassHead h = ownHeads.apply(c);
            if (h == null || h == NmsSymbols.UNREADABLE) continue;
            if (field != null && h.fields().contains(field)) return List.of();
            if (h.superName() != null) q.add(h.superName());
            q.addAll(h.interfaces());
        }
        return out;
    }

    private boolean skip(String owner) {
        String e = NmsSymbols.element(owner);
        return e == null || own.contains(e) || !e.startsWith("net/minecraft/") && !e.startsWith("com/mojang/");
    }

    /** 난독화 클래스의 바로 위 클래스·인터페이스(난독화 이름) — shim(Mojang 이름) 사슬을 거꾸로 옮긴다. */
    private List<String> supers(String obf) {
        String mojang = mappings.mojangOf(obf);
        if (mojang == null) return List.of();
        List<String> out = new ArrayList<>();
        String sup = symbols.superOf(mojang);
        if (sup != null) add(out, sup);
        for (String i : symbols.interfacesOf(mojang)) add(out, i);
        return out;
    }

    private void add(List<String> out, String mojang) {
        String o = mappings.obfOfMojang(mojang);
        if (o != null) out.add(o);
    }

    /** 이 이름이 이 표가 바꿀 수 있는 Spigot NMS 클래스인가(보고용). */
    boolean isSpigotClass(String internalName) { return mappings.mapClass(internalName) != null; }

}
