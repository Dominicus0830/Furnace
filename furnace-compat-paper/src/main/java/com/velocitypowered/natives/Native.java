package com.velocitypowered.natives;

import com.velocitypowered.natives.util.BufferPreference;

/** Paper 가 싣는 velocity-native 라이브러리와 같은 이름(연결 압축·암호 처리기가 쓴다). 여기에는 순수 자바 구현만 있다. */
public interface Native {
    BufferPreference preferredBufferType();
}
