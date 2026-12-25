// 호환 모듈(furnace-compat-paper)이 서버 jar 에 싣는 패키지들. Furnace 네이티브 플러그인의 클래스로더는 이 이름들을 서버 jar(부모)에서 찾지 않는다 —
// 네이티브 플러그인이 쓰는 것은 Furnace API 뿐이어야 한다. (net.md_5 는 호환 플러그인용 라이브러리 로더에만 있어 서버 jar 에는 없다.)
package org.domi.furnace.server.plugin;

import java.util.List;

public final class CompatPackages {

    private CompatPackages() {}

    /** 이름 접두(점 표기). */
    static final List<String> PREFIXES = List.of(
            "org.bukkit.", "io.papermc.", "com.destroystokyo.",
            "com.velocitypowered.natives.",
            "org.domi.furnace.compat.",
            "org.objectweb.asm.",
            "net.minecraft.");   // 호환 jar 의 getHandle NMS shim(H6). 서버 본체 클래스는 다른 이름이다

    /**
     * Paper Brigadier 명령 API 패키지(내부 이름). 이것만 쓰는 플러그인 jar(BasicCommand 등)에도 Brigadier 묶음을 붙인다(ServerLibraries 표지).
     * 호환 패키지 이름이라 이 "이름 목록" 클래스에 둔다 — 상수로 두면 부르는 쪽 상수 풀에 그대로 들어가므로 메서드로 준다.
     */
    public static String paperBrigadierPackage() { return "io/papermc/paper/command/brigadier/"; }

    /** Paper 가 고쳐 싣는 Mojang 라이브러리 클래스에 거는 고침({@code UnaryOperator<byte[]>})의 이름, 없으면 null. {@code SharedLibraryLoader} 가 이름으로 부른다. */
    public static String libraryPatchClass(String className) {
        return switch (className) {
            case "com.mojang.brigadier.tree.CommandNode" -> "org.domi.furnace.compat.command.BrigadierPatch";
            case "com.mojang.logging.LogUtils" -> "org.domi.furnace.compat.log.LogUtilsPatch";
            default -> null;
        };
    }

    static boolean isCompat(String className) {
        for (String p : PREFIXES) if (className.startsWith(p)) return true;
        return false;
    }
}
