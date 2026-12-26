package furnacetools;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.EntityDataSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 글자(Component) JSON 정답표: {@code Component.Serializer.toJson} 결과를 한 줄에 하나씩(키 순서 포함) 쓴다.
 * 사례 순서는 furnace-api 의 {@code TextEncodingTest#cases()} 와 같다. 1.20.1 은 네트워크에서도 JSON 문자열이라 NBT 열이 없다. 인자: 결과 파일.
 */
public final class ExportTextGolden {
    private ExportTextGolden() {}

    public static void main(String[] args) throws Exception {
        Vanilla.boot();
        CompoundTag sword = new CompoundTag();
        sword.putInt("Damage", 5);
        CompoundTag display = new CompoundTag();
        display.putString("Name", "a");
        sword.put("display", display);
        ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
        stack.setTag(sword);

        List<Component> cases = List.of(
                Component.literal("hello"),
                Component.literal(""),
                Component.literal("red").withStyle(ChatFormatting.RED),
                Component.literal("hex").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x123456)).withBold(true).withItalic(true)),
                Component.translatable("multiplayer.player.joined", Component.literal("Steve")).withStyle(ChatFormatting.YELLOW),
                Component.translatable("commands.list.players", 1, 20, Component.literal("Steve")),
                Component.translatable("k", 1.5, true, 7L, "s", Component.literal("x").withStyle(ChatFormatting.RED)),
                Component.translatableWithFallback("my.key", "Fallback %s", new Object[] {"a"}),
                Component.empty().append(Component.literal("a")).append(Component.literal("b").withStyle(ChatFormatting.GREEN)),
                Component.literal("a").append(Component.literal("b")).append(Component.literal("c")),
                Component.literal("click").withStyle(Style.EMPTY
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/say hi"))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("tip").withStyle(ChatFormatting.GRAY)))
                        .withInsertion("ins")),
                Component.literal("e").withStyle(Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ENTITY,
                        new HoverEvent.EntityTooltipInfo(EntityType.PIG, new UUID(0x0123456789abcdefL, 0xfedcba9876543210L), Component.literal("Pig"))))),
                Component.literal("f").withStyle(Style.EMPTY.withFont(new ResourceLocation("minecraft:uniform"))
                        .withUnderlined(false).withStrikethrough(true).withObfuscated(true)),
                Component.keybind("key.jump"),
                Component.score("@p", "obj"),
                Component.selector("@a", Optional.of(Component.literal(", "))),
                Component.nbt("Pos", true, Optional.empty(), new EntityDataSource("@s")),
                Component.literal("esc \" \\ \n \t \u0001 <>&='\u2028 한글"),
                Component.translatable("chat.type.admin", Component.literal("Server"), Component.translatable("commands.time.set", 1000))
                        .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true)),
                // 모든 스타일 칸의 키 순서
                Component.translatableWithFallback("k", "f", new Object[] {"a"}).withStyle(Style.EMPTY.withColor(ChatFormatting.RED)
                        .withBold(true).withItalic(true).withUnderlined(true).withStrikethrough(true).withObfuscated(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/x"))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("h")))
                        .withInsertion("i").withFont(new ResourceLocation("minecraft:default"))).append(Component.literal("e")),
                // 아이템 띄움말의 tag
                Component.literal("x").withStyle(Style.EMPTY.withHoverEvent(
                        new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(stack)))));

        StringBuilder out = new StringBuilder();
        for (Component c : cases) out.append(Component.Serializer.toJson(c)).append('\n');
        Files.writeString(Path.of(args[0]), out.toString(), StandardCharsets.UTF_8);
    }
}
