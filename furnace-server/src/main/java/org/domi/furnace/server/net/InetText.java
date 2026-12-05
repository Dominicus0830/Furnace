// 바닐라 ServerPlayer.getIpAddress 가 쓰는 Guava InetAddresses.toAddrString 과 같은 글 — 서버 본체엔 Guava 가 없어 같은 규칙으로 옮겼다.
package org.domi.furnace.server.net;

import java.net.Inet4Address;
import java.net.InetAddress;

public final class InetText {
    private InetText() {}

    /** IPv4 는 점 표기, IPv6 는 16진 소문자·앞 0 없음·가장 긴(같으면 앞쪽) 0 두 칸 이상 묶음을 "::" 로(범위 id 없음). */
    public static String toAddrString(InetAddress ip) {
        if (ip instanceof Inet4Address) return ip.getHostAddress();
        byte[] b = ip.getAddress();
        int[] h = new int[8];
        for (int i = 0; i < 8; i++) h[i] = ((b[2 * i] & 0xFF) << 8) | (b[2 * i + 1] & 0xFF);
        int bestStart = -1, bestLen = -1, runStart = -1;
        for (int i = 0; i < 9; i++) {
            if (i < 8 && h[i] == 0) {
                if (runStart < 0) runStart = i;
            } else if (runStart >= 0) {
                int len = i - runStart;
                if (len > bestLen) { bestStart = runStart; bestLen = len; }
                runStart = -1;
            }
        }
        if (bestLen < 2) bestStart = -1;
        StringBuilder sb = new StringBuilder(39);
        boolean lastWasColon = false;
        for (int i = 0; i < 8; i++) {
            boolean inRun = bestStart >= 0 && i >= bestStart && i < bestStart + bestLen;
            if (inRun) {
                if (i == bestStart) { sb.append("::"); lastWasColon = true; }
            } else {
                if (!lastWasColon && i > 0) sb.append(':');
                sb.append(Integer.toHexString(h[i]));
                lastWasColon = false;
            }
        }
        return sb.toString();
    }
}
