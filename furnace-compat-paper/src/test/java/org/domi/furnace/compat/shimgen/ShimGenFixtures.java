package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.List;

/** ShimGeneratorTest 의 생성 shim 이 부르는 대상(핵심 층 대역)과 소유 규칙 대역. */
public final class ShimGenFixtures {
    private ShimGenFixtures() {}

    public static volatile double x = 1.5;
    public static final List<String> calls = new ArrayList<>();
    /** 주인 스레드(대역). null 이면 아무 스레드나 주인이다. */
    public static volatile Thread owner;

    public static double x(Object self) { calls.add("x"); return x; }

    public static void setX(Object self, double v) { calls.add("setX"); x = v; }

    /** 넓은 필드 리다이렉트(PR F) 대상: x(self) 의 쓰기 짝. */
    public static void x(Object self, double v) { calls.add("x= " + v); x = v; }

    public static int peek(Object self) { calls.add("peek"); return 42; }

    public static int twice(int v) { return v * 2; }

    /** 필드 리다이렉트(=&gt;) 대상 한 쌍: 읽기 m(self), 쓰기 m(self, v). */
    public static volatile int hurt;

    public static int hurt(Object self) { calls.add("hurt"); return hurt; }

    public static void hurt(Object self, int v) { calls.add("setHurt " + v); hurt = v; }

    public static boolean marked(Object self) { calls.add("marked"); return true; }

    public static void marked(Object self, boolean v) { calls.add("setMarked " + v); }

    public static int seen(Object self) { calls.add("seen"); return 3; }

    /** 상위 공통 연결(@each) 대상: 받는 객체의 클래스 이름. */
    public static String name(Object self) { calls.add("name"); return "named:" + self.getClass().getSimpleName(); }

    /** 소유 규칙 대역: 읽기·쓰기 검사. 주인이 아닌 스레드면 던진다(다른 region 스레드에서 쓰기는 던진다). */
    public static final class Owner {
        private Owner() {}

        public static void read(Object self, String what) { check("read " + what); }

        public static void write(Object self, String what) { check("write " + what); }

        private static void check(String what) {
            Thread o = owner;
            if (o != null && o != Thread.currentThread()) throw new IllegalStateException("not the owner thread: " + what);
            calls.add(what);
        }
    }
}
