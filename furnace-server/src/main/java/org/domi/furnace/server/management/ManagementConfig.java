// 관리 서버 설정 — server.properties 의 management-server-*.
package org.domi.furnace.server.management;

import java.util.regex.Pattern;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.jsonrpc.security.SecurityConfig")
public record ManagementConfig(String host, int port, String secret, boolean tls, String keystore, String keystorePassword) {

    private static final Pattern SECRET = Pattern.compile("^[a-zA-Z0-9]{40}$");
    private static final String SECRET_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    public static boolean isValidSecret(String secret) { return SECRET.matcher(secret).matches(); }

    /** 설정에 값이 없을 때 쓰는 40 글자 비밀 값. */
    public static String generateSecret() {
        var random = new java.security.SecureRandom();
        var s = new StringBuilder(40);
        for (int i = 0; i < 40; i++) s.append(SECRET_CHARS.charAt(random.nextInt(SECRET_CHARS.length())));
        return s.toString();
    }

    /** 비밀 값이 로그에 남지 않게. */
    @Override
    public String toString() { return "ManagementConfig[" + host + ":" + port + ", tls=" + tls + "]"; }
}
