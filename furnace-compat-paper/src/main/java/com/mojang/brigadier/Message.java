// Copyright (c) Microsoft Corporation. All rights reserved.
// Licensed under the MIT license.

package com.mojang.brigadier;

/**
 * Brigadier 1.3.10 의 {@code Message} 와 같은 인터페이스(메서드 하나, 같은 서술자). 호환 jar 에 늘 싣는다:
 * 바닐라처럼 {@code net.minecraft.network.chat.Component} 가 이것을 구현하는데, brigadier jar 는 쓰는 플러그인이 있을 때만 공유 로더에 붙는다.
 * 진짜 brigadier 가 붙으면 어느 쪽이 쓰이든 같은 모양이다.
 */
public interface Message {
    String getString();
}
