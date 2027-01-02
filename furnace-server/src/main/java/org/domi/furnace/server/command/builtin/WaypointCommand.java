// /waypoint list | modify <대상> color|style: 위치 표시 막대에 점을 보내는 것을 보고 색·모양을 바꾼다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.literal;
import static org.domi.furnace.server.command.Commands.argument;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.HexColorArgument;
import org.domi.furnace.server.command.arguments.ResourceLocationArgument;
import org.domi.furnace.server.command.arguments.ScoreboardArguments;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.scores.ChatFormatting;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.waypoint.WaypointBearer;
import org.domi.furnace.server.world.waypoint.WaypointIcon;

@VanillaPort({"net.minecraft.server.commands.WaypointCommand", "net.minecraft.commands.arguments.WaypointArgument"})
public final class WaypointCommand {

    private static final SimpleCommandExceptionType ERROR_NOT_A_WAYPOINT =
            new SimpleCommandExceptionType(Text.translatable("argument.waypoint.invalid"));

    private WaypointCommand() {}

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("waypoint").requires(CommandSource.needs(2))
                .then(literal("list").executes(WaypointCommand::list))
                .then(literal("modify")
                        .then(argument("waypoint", EntityArgument.entity())
                                .then(literal("color")
                                        .then(argument("color", ScoreboardArguments.color()).executes(c -> {
                                            ChatFormatting f = c.getArgument("color", ChatFormatting.class);
                                            Integer rgb = f.textColor() == null ? null : f.textColor().value();
                                            return modify(c, i -> new WaypointIcon(i.style(), rgb), () -> Text.translatable(
                                                    "commands.waypoint.modify.color", colored(f.key(), f.textColor())));
                                        }))
                                        .then(literal("hex").then(argument("color", HexColorArgument.hexColor()).executes(c -> {
                                            int argb = c.getArgument("color", Integer.class);
                                            return modify(c, i -> new WaypointIcon(i.style(), argb), () -> Text.translatable(
                                                    "commands.waypoint.modify.color",
                                                    colored(String.format("%06X", argb & 0xFFFFFF), TextColor.color(argb & 0xFFFFFF))));
                                        })))
                                        .then(literal("reset").executes(c -> modify(c, i -> new WaypointIcon(i.style(), null),
                                                () -> Text.translatable("commands.waypoint.modify.color.reset")))))
                                .then(literal("style")
                                        .then(literal("reset").executes(c -> style(c, WaypointIcon.DEFAULT_STYLE)))
                                        .then(literal("set").then(argument("style", ResourceLocationArgument.id())
                                                .executes(c -> style(c, ResourceLocationArgument.getId(c, "style").toString()))))))));
    }

    private static Text colored(String text, TextColor color) {
        Text t = Text.text(text);
        return color == null ? t : t.color(color);
    }

    private static int style(CommandContext<CommandSource> c, String style) throws CommandSyntaxException {
        return modify(c, i -> new WaypointIcon(style, i.color()), () -> Text.translatable("commands.waypoint.modify.style"));
    }

    /** 결과 값은 바닐라처럼 0. 바뀐 값은 주인 스레드에서 쓰고, 다음 틱에 관리자가 끊고 새로 잇는다. */
    private static int modify(CommandContext<CommandSource> c, UnaryOperator<WaypointIcon> change, java.util.function.Supplier<Text> message)
            throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return EntityArgument.withEntity(c, "waypoint", list -> {
            Rider target = list.get(0);
            if (!(target instanceof WaypointBearer)) throw ERROR_NOT_A_WAYPOINT.create();
            return EntityOps.result(source, EntityOps.thenOnGlobal(source, EntityOps.onOwner(source, target, r -> {
                WaypointBearer w = (WaypointBearer) r;
                w.waypointIcon(change.apply(w.waypointIcon()));
                return w;
            }), w -> {
                source.sendSuccess(message, false);
                return 0;
            }));
        });
    }

    /** 목록 한 줄에 필요한 값(주인 스레드에서 떠 온다). */
    private record Line(Text name, int x, int y, int z, Integer color) {}

    private static Line line(Rider r, WaypointBearer w) {
        return new Line(r.displayName(), (int) Math.floor(r.x()), (int) Math.floor(r.y()), (int) Math.floor(r.z()), w.waypointIcon().color());
    }

    private static int list(CommandContext<CommandSource> c) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        World world = source.level();
        String dimension = world.dimension();
        List<UUID> ids = world.waypoints().transmitters();
        if (ids.isEmpty()) {
            source.sendSuccess(() -> Text.translatable("commands.waypoint.list.empty", dimension), false);
            return 0;
        }
        var server = source.getServer();
        var lines = new ConcurrentHashMap<UUID, Line>();
        List<UUID> others = new ArrayList<>();
        for (UUID id : ids) {
            Player p = server.playerByUuid(id);
            if (p != null) lines.put(id, line(p, p));
            else others.add(id);
        }
        CompletableFuture<Void> collected = others.isEmpty() ? CompletableFuture.completedFuture(null)
                : CompletableFuture.allOf(world.forEachRegion(region -> {
                    var level = region.level();
                    if (level == null) return;
                    for (UUID id : others) {
                        Entity e = level.entities().get(id);
                        if (e instanceof WaypointBearer w) lines.put(id, line(e, w));
                    }
                }).toArray(new CompletableFuture[0]));
        return EntityOps.result(source, EntityOps.thenOnGlobal(source, collected, done -> {
            Text out = null;
            for (UUID id : ids) {
                Line l = lines.get(id);
                if (l == null) continue;
                Text name = l.name()
                        .clickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                                "/execute in " + dimension + " run tp @s " + l.x() + " " + l.y() + " " + l.z()))
                        .hoverText(Text.translatable("chat.coordinates.tooltip"))
                        .color(TextColor.color(l.color() == null ? 0xFFFFFF : l.color() & 0xFFFFFF));
                out = out == null ? name : out.append(Text.text(", ").color(org.domi.furnace.api.text.NamedTextColor.GRAY)).append(name);
            }
            Text names = out == null ? Text.empty() : out;
            source.sendSuccess(() -> Text.translatable("commands.waypoint.list.success", lines.size(), dimension, names), false);
            return lines.size();
        }));
    }
}
