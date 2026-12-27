// authlib 4.0.43 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib;

public class Agent {
    public static final Agent MINECRAFT = new Agent("Minecraft", 1);
    public static final Agent SCROLLS = new Agent("Scrolls", 1);

    private final String name;
    private final int version;

    public Agent(String name, int version) {
        this.name = name;
        this.version = version;
    }

    public String getName() { return name; }

    public int getVersion() { return version; }
}
