// authlib 6.0.55 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib.minecraft;

import com.mojang.authlib.SignatureState;

public record MinecraftProfileTextures(MinecraftProfileTexture skin, MinecraftProfileTexture cape, MinecraftProfileTexture elytra, SignatureState signatureState) {
    public static final MinecraftProfileTextures EMPTY = new MinecraftProfileTextures(null, null, null, SignatureState.SIGNED);
}
