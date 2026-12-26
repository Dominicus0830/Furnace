package net.minecraft.network.chat;

import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.entity.Entity;

/**
 * 글 내용(Mojang 이름 shim). 바닐라처럼 방문 기본값은 빈 결과, 해석(resolve) 기본값은 자기 자신을 내용으로 하는 글이다.
 */
public interface ComponentContents {

    ComponentContents EMPTY = new ComponentContents() {
        @Override
        public String toString() { return "empty"; }
    };

    default <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) { return Optional.empty(); }

    default <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) { return Optional.empty(); }

    default MutableComponent resolve(CommandSourceStack source, Entity entity, int recursionDepth) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return MutableComponent.create(this);
    }
}
