// 바닐라 1.20.1 SlotArgument(minecraft:item_slot): 슬롯 이름 → 슬롯 번호. 속성 없음.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.SlotArgument")
public final class SlotArgument implements ArgumentType<Integer> {

    private static final List<String> EXAMPLES = List.of("container.5", "12", "weapon");
    public static final DynamicCommandExceptionType ERROR_UNKNOWN_SLOT = new DynamicCommandExceptionType(n -> Text.translatable("slot.unknown", n));

    public static SlotArgument slot() { return new SlotArgument(); }

    public static int getSlot(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, Integer.class); }

    /** 바닐라 1.20.1 SlotArgument.SLOTS. */
    private static final Map<String, Integer> SLOTS = slots();

    private static Map<String, Integer> slots() {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < 54; i++) m.put("container." + i, i);
        for (int i = 0; i < 9; i++) m.put("hotbar." + i, i);
        for (int i = 0; i < 27; i++) m.put("inventory." + i, 9 + i);
        for (int i = 0; i < 27; i++) m.put("enderchest." + i, 200 + i);
        for (int i = 0; i < 8; i++) m.put("villager." + i, 300 + i);
        for (int i = 0; i < 15; i++) m.put("horse." + i, 500 + i);
        m.put("weapon", 98);
        m.put("weapon.mainhand", 98);
        m.put("weapon.offhand", 99);
        m.put("armor.head", 103);
        m.put("armor.chest", 102);
        m.put("armor.legs", 101);
        m.put("armor.feet", 100);
        m.put("horse.saddle", 400);
        m.put("horse.armor", 401);
        m.put("horse.chest", 499);
        return Map.copyOf(m);
    }

    @Override
    public Integer parse(StringReader reader) throws CommandSyntaxException {
        String name = reader.readUnquotedString();
        Integer slot = SLOTS.get(name);
        if (slot == null) throw ERROR_UNKNOWN_SLOT.create(name);
        return slot;
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:item_slot"; }
}
