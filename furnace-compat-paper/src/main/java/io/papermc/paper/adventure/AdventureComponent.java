package io.papermc.paper.adventure;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.util.FormattedCharSequence;

/**
 * Paper AdventureComponent(바이트코드 그대로): 어드벤처 글을 NMS 글처럼 보이게 하는 감싸개. NMS 모양이 필요할 때({@link #deepConverted})만
 * {@link PaperAdventure#WRAPPER_AWARE_SERIALIZER} 로 한 번 옮겨 쥔다.
 */
public final class AdventureComponent implements net.minecraft.network.chat.Component {
    final Component adventure;
    private net.minecraft.network.chat.Component vanilla;

    public AdventureComponent(final Component adventure) {
        this.adventure = adventure;
    }

    public net.minecraft.network.chat.Component deepConverted() {
        net.minecraft.network.chat.Component vanilla = this.vanilla;
        if (vanilla == null) {
            vanilla = PaperAdventure.WRAPPER_AWARE_SERIALIZER.serialize(this.adventure);
            this.vanilla = vanilla;
        }
        return vanilla;
    }

    public net.minecraft.network.chat.Component deepConvertedIfPresent() {
        return this.vanilla;
    }

    @Override
    public Style getStyle() {
        return this.deepConverted().getStyle();
    }

    @Override
    public ComponentContents getContents() {
        if (this.adventure instanceof TextComponent) {
            return new LiteralContents(((TextComponent) this.adventure).content());
        }
        return this.deepConverted().getContents();
    }

    @Override
    public String getString() {
        return PlainTextComponentSerializer.plainText().serialize(this.adventure);
    }

    @Override
    public List<net.minecraft.network.chat.Component> getSiblings() {
        return this.deepConverted().getSiblings();
    }

    @Override
    public MutableComponent plainCopy() {
        return this.deepConverted().plainCopy();
    }

    @Override
    public MutableComponent copy() {
        return this.deepConverted().copy();
    }

    @Override
    public FormattedCharSequence getVisualOrderText() {
        return this.deepConverted().getVisualOrderText();
    }

    public Component adventure$component() {
        return this.adventure;
    }

    @Override
    public int hashCode() {
        return this.deepConverted().hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        return this.deepConverted().equals(obj);
    }

    /** Paper: 감싼 어드벤처 글을 옮기지 않고 그대로 JSON 으로 쓰는 직렬기. */
    public static class Serializer implements com.google.gson.JsonSerializer<AdventureComponent> {
        @Override
        public com.google.gson.JsonElement serialize(final AdventureComponent src, final java.lang.reflect.Type type, final com.google.gson.JsonSerializationContext context) {
            return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serializer().toJsonTree(src.adventure, net.kyori.adventure.text.Component.class);
        }
    }
}
