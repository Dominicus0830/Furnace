package org.domi.furnace.compat.nms;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.VanillaArg;
import org.domi.furnace.compat.command.BrigadierCommands;
import org.domi.furnace.compat.paper.Compat;

/**
 * NMS 엔티티 선택자({@code EntityArgument}·{@code EntitySelector} 손 조각)의 몸통: 읽기는 서버 선택자 읽개, 고르기는 서버 선택자.
 * 고른 엔티티는 그 Bukkit 엔티티의 NMS 손잡이({@code getHandle()})로 돌려준다 — Paper 처럼 같은 엔티티면 같은 객체.
 */
public final class NmsSelectors {

    private NmsSelectors() {}

    /** 서버 바닐라 인자 읽개로 읽는다(커서는 읽은 끝으로). 서버 오류는 같은 문구·자리의 Brigadier 오류. */
    public static Object parseVanilla(VanillaArg kind, int option, StringReader reader) throws CommandSyntaxException {
        CommandBuilder.ArgReader r = new CommandBuilder.ArgReader() {
            public String input() { return reader.getString(); }
            public int cursor() { return reader.getCursor(); }
            public void cursor(int cursor) { reader.setCursor(cursor); }
        };
        try {
            return Furnace.server().commands().parseVanilla(new CommandBuilder.ArgType.Vanilla(kind, option), r);
        } catch (CommandParseException e) {
            throw BrigadierCommands.syntaxError(e);
        }
    }

    /**
     * EntityArgument.parse: 인자 판(하나·플레이어만)대로 서버가 읽어 검사하고(오류·커서가 바닐라와 같다), 고르기는 같은 글자를 여럿 고르는 판으로 다시 읽은
     * 서버 선택자가 한다 — 바닐라 findEntities 는 판과 상관없이 목록을 주고, 하나뿐인지는 findSingle* 이 본다.
     */
    public static net.minecraft.commands.arguments.selector.EntitySelector parse(StringReader reader, boolean single, boolean playersOnly, boolean allowSelectors,
                                                                                 boolean overridePermissions) throws CommandSyntaxException {
        int start = reader.getCursor();
        if (!allowSelectors && reader.canRead() && reader.peek() == '@') {
            throw error("ERROR_SELECTORS_NOT_ALLOWED").createWithContext(reader);
        }
        VanillaArg kind = single ? (playersOnly ? VanillaArg.PLAYER : VanillaArg.ENTITY) : (playersOnly ? VanillaArg.PLAYERS : VanillaArg.ENTITIES);
        parseVanilla(kind, 0, reader);
        String text = reader.getString().substring(start, reader.getCursor());
        VanillaArg.Selector all = (VanillaArg.Selector) parseVanilla(playersOnly ? VanillaArg.PLAYERS : VanillaArg.ENTITIES, 0, new StringReader(text));
        boolean usesSelector = text.startsWith("@");
        boolean checksPermission = usesSelector && !overridePermissions; // Paper parseSelector: usesSelectors = !overridePermissions
        char head = text.length() > 1 && usesSelector ? text.charAt(1) : 0;
        // 바닐라 EntitySelectorParser: @e·@s 와 UUID 는 엔티티를 포함, @p·@a·@r·이름은 플레이어만. 한도는 @p·@r·@s·이름·UUID 가 1, 그 밖은 limit 옵션(없으면 무한)
        boolean uuid = !usesSelector && isUuid(text);
        boolean includesEntities = head == 'e' || head == 's' || uuid;
        int max = !usesSelector || head == 'p' || head == 'r' || head == 's' ? 1 : limit(text);
        return net.minecraft.commands.arguments.selector.EntitySelector.furnaceOf(all, max, includesEntities, head == 's', checksPermission);
    }

    private static boolean isUuid(String s) {
        try {
            java.util.UUID.fromString(s);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static int limit(String text) {
        var m = java.util.regex.Pattern.compile("[\\[,]\\s*limit\\s*=\\s*(\\d+)").matcher(text);
        if (!m.find()) return Integer.MAX_VALUE;
        try {
            return Integer.parseInt(m.group(1));
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * Paper EntitySelectorParser.allowSelectors: 선택자 권한을 건너뛰는 출처, 권한 단계 2 이상이거나 minecraft.command.selector 권한이 있는 출처, 또는
     * 명령 출처가 아닌 것(예: 자동완성)이면 허락.
     */
    public static <S> boolean allowSelectors(S source) {
        if (!(source instanceof net.minecraft.commands.CommandSourceStack s)) return true;
        if (s.bypassSelectorPermissions) return true;
        return permissionLevel(s) >= 2 || s.getBukkitSender().hasPermission("minecraft.command.selector");
    }

    /** 출처의 권한 단계(보낸이 종류를 몰라 알 수 없으면 0). */
    public static int permissionLevel(net.minecraft.commands.CommandSourceStack s) {
        try {
            return NmsServerFields.stackPermissionLevel(s);
        } catch (UnsupportedNmsCall e) {
            return 0;
        }
    }

    /** 서버 선택자로 고른 엔티티 → NMS 엔티티(플레이어는 ServerPlayer). */
    public static List<net.minecraft.world.entity.Entity> entities(VanillaArg.Selector selector, net.minecraft.commands.CommandSourceStack source) throws CommandSyntaxException {
        List<net.minecraft.world.entity.Entity> out = new ArrayList<>();
        for (org.domi.furnace.api.entity.Entity e : resolve(selector, source)) out.add(handle(e));
        return out;
    }

    /** 바닐라 findPlayers: 고른 것 가운데 플레이어만(엔티티까지 고르는 선택자면 플레이어만 남긴다). */
    public static List<net.minecraft.server.level.ServerPlayer> players(VanillaArg.Selector selector, net.minecraft.commands.CommandSourceStack source) throws CommandSyntaxException {
        List<net.minecraft.server.level.ServerPlayer> out = new ArrayList<>();
        for (org.domi.furnace.api.entity.Entity e : resolve(selector, source)) {
            if (e instanceof org.domi.furnace.api.entity.Player p) out.add(((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(p)).getHandle());
        }
        return out;
    }

    private static List<org.domi.furnace.api.entity.Entity> resolve(VanillaArg.Selector selector, net.minecraft.commands.CommandSourceStack source) throws CommandSyntaxException {
        try {
            return selector.resolve(BrigadierCommands.selectorView((io.papermc.paper.command.brigadier.CommandSourceStack) (Object) source));
        } catch (CommandParseException e) {
            throw BrigadierCommands.syntaxError(e);
        }
    }

    private static net.minecraft.world.entity.Entity handle(org.domi.furnace.api.entity.Entity e) {
        if (e instanceof org.domi.furnace.api.entity.Player p) return ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(p)).getHandle();
        return ((org.bukkit.craftbukkit.entity.CraftEntity) Compat.entity(e)).getHandle();
    }

    /** EntitySelectorParser 의 바닐라 오류 상수(Paper 정적 필드, 이름으로 읽음). 껍데기 없는 빌드면 같은 번역 키. */
    public static SimpleCommandExceptionType parserError(String name) {
        try {
            Object v = Class.forName("net.minecraft.commands.arguments.selector.EntitySelectorParser").getField(name).get(null);
            if (v instanceof SimpleCommandExceptionType t) return t;
        } catch (ReflectiveOperationException | LinkageError e) {
            // 아래 바닐라 키
        }
        String key = switch (name) {
            case "ERROR_SELECTORS_NOT_ALLOWED" -> "argument.entity.selector.not_allowed";
            case "ERROR_MISSING_SELECTOR_TYPE" -> "argument.entity.selector.missing";
            default -> throw new IllegalArgumentException(name);
        };
        return new SimpleCommandExceptionType(net.minecraft.network.chat.Component.translatable(key));
    }

    /** EntitySelectorParser.ERROR_UNKNOWN_SELECTOR_TYPE(인자: "@x"). */
    public static com.mojang.brigadier.exceptions.DynamicCommandExceptionType unknownSelectorType() {
        try {
            Object v = Class.forName("net.minecraft.commands.arguments.selector.EntitySelectorParser").getField("ERROR_UNKNOWN_SELECTOR_TYPE").get(null);
            if (v instanceof com.mojang.brigadier.exceptions.DynamicCommandExceptionType t) return t;
        } catch (ReflectiveOperationException | LinkageError e) {
            // 아래 바닐라 키
        }
        return new com.mojang.brigadier.exceptions.DynamicCommandExceptionType(t -> net.minecraft.network.chat.Component.translatableEscape("argument.entity.selector.unknown", t));
    }

    /** EntityArgument 의 바닐라 오류 상수(Paper 몸통이 채운 정적 필드 — 손 조각 컴파일 때는 보이지 않아 이름으로 읽는다). 껍데기 없는 빌드면 같은 번역 키로 만든다. */
    public static SimpleCommandExceptionType error(String name) {
        try {
            Object v = Class.forName("net.minecraft.commands.arguments.EntityArgument").getField(name).get(null);
            if (v instanceof SimpleCommandExceptionType t) return t;
        } catch (ReflectiveOperationException | LinkageError e) {
            // 아래 바닐라 키
        }
        String key = switch (name) {
            case "NO_ENTITIES_FOUND" -> "argument.entity.notfound.entity";
            case "NO_PLAYERS_FOUND" -> "argument.entity.notfound.player";
            case "ERROR_NOT_SINGLE_ENTITY" -> "argument.entity.toomany";
            case "ERROR_NOT_SINGLE_PLAYER" -> "argument.player.toomany";
            case "ERROR_SELECTORS_NOT_ALLOWED" -> "argument.entity.selector.not_allowed";
            default -> throw new IllegalArgumentException(name);
        };
        return new SimpleCommandExceptionType(net.minecraft.network.chat.Component.translatable(key));
    }
}
