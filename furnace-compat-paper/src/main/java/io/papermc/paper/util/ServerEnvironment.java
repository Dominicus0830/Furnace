package io.papermc.paper.util;

import java.util.Set;

/** Paper ServerEnvironment: 서버를 root(유닉스) 또는 관리자(Windows 높은 무결성 수준)로 돌리는지. */
public class ServerEnvironment {

    private static final String WINDOWS_HIGH_INTEGRITY_LEVEL = "S-1-16-12288";
    private static final boolean RUNNING_AS_ROOT_OR_ADMIN = detect();

    private static boolean detect() {
        try {
            if (System.getProperty("os.name", "").startsWith("Windows")) {
                return Set.of(new com.sun.security.auth.module.NTSystem().getGroupIDs()).contains(WINDOWS_HIGH_INTEGRITY_LEVEL);
            }
            return new com.sun.security.auth.module.UnixSystem().getUid() == 0;
        } catch (RuntimeException | LinkageError unknown) {
            return false;   // jdk.security.auth 모듈이 없는 런타임
        }
    }

    public static boolean userIsRootOrAdmin() { return RUNNING_AS_ROOT_OR_ADMIN; }

    /** AWT 를 쓸 수 있으면 null, 없으면 까닭 글. */
    public static String awtDependencyCheck() {
        try {
            new java.awt.Color(0);
        } catch (UnsatisfiedLinkError missing) {
            return missing.getClass().getName() + ": " + missing.getMessage();
        }
        return null;
    }
}
