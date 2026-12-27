package org.domi.furnace.api.internal;

/**
 * <b>호환 어댑터 전용</b>: 통로에 플러그인이 끼어든 접속 하나의 단계와 받기 제한({@link Internals#wire}). 플레이어가 생기기 전(핸드셰이크)부터 쓴다. 불안정.
 * {@link #stage} 말고는 그 접속의 네트워크 스레드에서만 부른다.
 */
public interface WireInternals {

    /** 접속 단계. 패킷 번호의 뜻이 단계마다 다르다. */
    enum Stage { HANDSHAKE, STATUS, LOGIN, PLAY }

    /** 지금 단계 — 다음에 받을 패킷과 지금 쓰는 패킷의 단계다. */
    Stage stage();

    /**
     * 클라이언트가 보낸 패킷 하나를 받아도 되는가. 서버의 속도 제한을 여기서 센다 — 플러그인 처리기가 일을 하기 전에 막는다. 한 번이라도 부른 접속은
     * 서버가 따로 세지 않으므로 받은 패킷마다 한 번씩 불러야 한다. 거짓이면 끊는 중이니 버린다.
     */
    boolean admit();

    /**
     * 앞에 받은 패킷을 아직 처리하는 중(다른 스레드에 맡긴 일)이면 그것이 끝난 뒤에 task 를 돌리고 참 — 그 처리가 단계를 바꿀 수 있어, 지금 물은
     * {@link #stage} 로 이 패킷을 읽으면 안 된다. 아니면 아무것도 하지 않고 거짓.
     */
    boolean defer(Runnable task);

    /**
     * 플러그인이 로그인 인사를 가로채 자기 프로필로 로그인을 잇는다(NMS {@code startClientVerification} — Floodgate 등): 사전 로그인 이벤트부터
     * 서버가 이어 간다. 인사를 서버가 이미 받았거나 로그인 단계가 아니면 아무것도 하지 않는다.
     *
     * @param properties 프로필 속성 — {이름, 값, 서명(없으면 null)}
     * @param address    플러그인이 알려 준 클라이언트 주소(없으면 null)
     */
    void verify(java.util.UUID id, String name, java.util.List<String[]> properties, java.net.SocketAddress address);

    /** 이 접속의 바이트가 암호로 오가는가. */
    boolean encrypted();

    /** 이 접속의 암호를 켠다(AES/CFB8 — NMS {@code Connection#setupEncryption}). 이미 켜져 있으면 아무것도 하지 않는다. */
    void encrypt(javax.crypto.SecretKey secret) throws java.security.GeneralSecurityException;

    /** 서버가 지금 쓰고 있는 패킷을 플러그인이 버렸다. */
    void dropped();
}
