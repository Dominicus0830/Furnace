// 이식 다리 value:v2 받는 쪽(설계 4.2 V2): 서버 값 객체를 비추는 shim 이 짝 열쇠를 낸다.
package org.domi.furnace.compat.nms.port;

/** 서버 값 객체에 묶인 shim. 열쇠는 서버 객체 자신(거울) 또는 그 객체를 가진 api 월드(월드 경계)다. 묶이지 않았으면 null. */
public interface PortPeer {

    /** 짝 열쇠(중립 형식 — 서버 형식을 이름으로 쓰지 않는다). */
    Object furnacePortKey();
}
