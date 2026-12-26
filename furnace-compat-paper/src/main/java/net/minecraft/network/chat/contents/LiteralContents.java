package net.minecraft.network.chat.contents;

import java.util.Optional;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** 글자 그대로의 내용(Mojang 이름 shim, 바닐라 레코드와 같은 모양). */
public record LiteralContents(String text) implements ComponentContents {

    @Override
    public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) { return consumer.accept(text); }

    @Override
    public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) { return consumer.accept(style, text); }

    @Override
    public String toString() { return "literal{" + text + "}"; }
}
