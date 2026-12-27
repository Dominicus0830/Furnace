package net.minecraft.network.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.papermc.paper.adventure.AdventureComponent;
import org.junit.jupiter.api.Test;

/** 점수판 플러그인이 팀 패킷에 넣는 Paper 감싸개 글이 Furnace 글로 옮겨진다. */
class AdventureWrapperTest {

    @Test
    void paperAdventureWrapperConverts() {
        AdventureComponent wrapped = new AdventureComponent(net.kyori.adventure.text.Component.text("hello"));
        assertEquals("hello", Component.furnace(wrapped).plainText());
    }
}
