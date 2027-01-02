// authlib 7.0.61 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib;

public interface ProfileLookupCallback {
    void onProfileLookupSucceeded(String profileName, java.util.UUID profileId);

    void onProfileLookupFailed(String profileName, Exception exception);
}
