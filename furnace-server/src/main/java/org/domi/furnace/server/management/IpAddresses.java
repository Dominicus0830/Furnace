// 글자로 적은 IP 주소인지(Guava InetAddresses.isInetAddress 와 같은 판정, DNS 조회 없음).
package org.domi.furnace.server.management;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

final class IpAddresses {

    /** 네 조각의 10진수, 0 으로 시작하는 두 자리 이상은 안 된다. */
    private static final Pattern IPV4 = Pattern.compile("((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)");
    private static final Pattern IPV6 = Pattern.compile("[0-9a-fA-F:.]+(%.+)?");

    private IpAddresses() {}

    static boolean isValid(String s) {
        if (IPV4.matcher(s).matches()) return true;
        if (s.indexOf(':') < 0 || !IPV6.matcher(s).matches()) return false;
        try {
            InetAddress.getByName(s);   // ':' 가 든 글은 주소로만 해석한다 — 이름 조회가 아니다
            return true;
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
