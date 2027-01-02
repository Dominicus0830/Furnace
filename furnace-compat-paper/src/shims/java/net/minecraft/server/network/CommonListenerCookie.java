package net.minecraft.server.network;

/** 접속을 다음 단계 처리자로 넘기는 값 shim(Mojang 이름, 바닐라·Paper). 플러그인은 {@code PlayerList#placeNewPlayer} 에 넘기려고 만든다. */
record CommonListenerCookie {

    /** 바닐라: 처음 접속의 값(지연 0, 기본 클라이언트 설정). */
    public static CommonListenerCookie createInitial(com.mojang.authlib.GameProfile gameProfile, boolean transferred) {
        return new CommonListenerCookie(gameProfile, 0, net.minecraft.server.level.ClientInformation.createDefault(), transferred, null,
                new java.util.HashSet<>(), new io.papermc.paper.util.KeepAlive());
    }
}
