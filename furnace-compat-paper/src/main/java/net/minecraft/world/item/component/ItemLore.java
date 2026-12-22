package net.minecraft.world.item.component;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** 설명 줄(Mojang 이름 shim, 일부). 바닐라 레코드와 같이 (lines, styledLines) 이고 styledLines 는 설명 서식(진보라·기울임)을 덧입힌 줄이다. 256 줄까지. */
public record ItemLore(List<Component> lines, List<Component> styledLines) {
    public static final int MAX_LINES = 256;
    private static final Style LORE_STYLE = Style.EMPTY.withColor(ChatFormatting.DARK_PURPLE).withItalic(true);
    public static final ItemLore EMPTY = new ItemLore(List.of());

    public ItemLore {
        if (lines.size() > MAX_LINES) throw new IllegalArgumentException("Got " + lines.size() + " lines, but maximum is " + MAX_LINES);
    }

    public ItemLore(List<Component> lines) {
        this(List.copyOf(lines), lines.stream().map(ItemLore::styled).toList());
    }

    /** 바닐라 ComponentUtils.mergeStyles: 줄 자신의 서식이 우선하고 빈 항목만 설명 서식으로 채운다. */
    private static Component styled(Component line) {
        var copy = line.copy();
        return copy.setStyle(copy.getStyle().applyTo(LORE_STYLE));
    }

    public ItemLore withLineAdded(Component line) {
        java.util.ArrayList<Component> l = new java.util.ArrayList<>(lines);
        l.add(line);
        return new ItemLore(l);
    }
}
