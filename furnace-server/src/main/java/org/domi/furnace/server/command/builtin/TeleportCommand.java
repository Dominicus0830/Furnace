// 바닐라 TeleportCommand: /teleport(=/tp) [대상] <좌표 [회전 | facing …] | 도착 엔티티>.
// 좌표는 절대·'~' 상대·'^' 국소. 엔티티와 플레이어를 가리지 않고 옮긴다. 좌표 이동은 실행 소스의 차원으로, 엔티티 이동은 도착 엔티티의 차원으로.
// 차이: 일반 엔티티가 대상이면 반환값이 늘 1 이고 결과는 나중에 메시지로 온다(context-notes 의 "반환값 차이").
package org.domi.furnace.server.command.builtin;

import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.command.EntityOps;
import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.List;
import java.util.Locale;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.BlockPosArgument;
import org.domi.furnace.server.command.arguments.EntityAnchorArgument;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.RotationArgument;
import org.domi.furnace.server.command.arguments.Vec2Argument;
import org.domi.furnace.server.command.arguments.Vec3Argument;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.entity.Relative;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.net.protocol.play.PlayerLookAt;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.commands.TeleportCommand")
public final class TeleportCommand {
    private TeleportCommand() { }

    static final SimpleCommandExceptionType INVALID_POSITION = new SimpleCommandExceptionType(Text.translatable("commands.teleport.invalidPosition"));

    /** 바라볼 점({x, y, z})과, 엔티티를 가리키면 그 번호·앵커(아니면 -1) — facing 절이 없으면 null. */
    private record LookAt(double[] point, int entityId, int entityAnchor) { }

    public static void register(CommandDispatcher<CommandSource> d) {
        var node = d.register(literal("teleport").requires(s -> s.hasPermission(2))
                .then(argument("location", Vec3Argument.vec3())
                        .executes(c -> EntityOps.result(c.getSource(), toPosition(c, self(c.getSource()), null, null))))
                .then(argument("destination", EntityArgument.entity())
                        .executes(c -> EntityOps.result(c.getSource(), EntityArgument.withEntityAsync(c, "destination", dest -> toEntityAsync(c.getSource(), self(c.getSource()), dest.get(0))))))
                .then(argument("targets", EntityArgument.entities())
                        .then(argument("location", Vec3Argument.vec3())
                                .executes(c -> EntityOps.result(c.getSource(), EntityArgument.withEntitiesAsync(c, "targets",
                                        t -> toPosition(c, t, null, null))))
                                .then(argument("rotation", RotationArgument.rotation())
                                        .executes(c -> EntityOps.result(c.getSource(), EntityArgument.withEntitiesAsync(c, "targets",
                                                t -> toPosition(c, t, RotationArgument.getRotation(c, "rotation"), null)))))
                                .then(literal("facing")
                                        .then(literal("entity")
                                                .then(argument("facingEntity", EntityArgument.entity())
                                                        .executes(c -> facingEntity(c, EntityAnchorArgument.Anchor.FEET))
                                                        .then(argument("facingAnchor", EntityAnchorArgument.anchor())
                                                                .executes(c -> facingEntity(c, EntityAnchorArgument.getAnchor(c, "facingAnchor"))))))
                                        .then(argument("facingLocation", Vec3Argument.vec3())
                                                .executes(c -> EntityOps.result(c.getSource(), EntityArgument.withEntitiesAsync(c, "targets",
                                                        t -> toPosition(c, t, null,
                                                                new LookAt(Vec3Argument.getVec3(c, "facingLocation"), -1, 0))))))))
                        .then(argument("destination", EntityArgument.entity())
                                .executes(c -> EntityOps.result(c.getSource(), EntityArgument.withEntitiesAsync(c, "targets",
                                        t -> EntityArgument.withEntityAsync(c, "destination",
                                                dest -> toEntityAsync(c.getSource(), t, dest.get(0)))))))));
        d.register(literal("tp").requires(s -> s.hasPermission(2)).redirect(node));
    }

    private static int facingEntity(CommandContext<CommandSource> c, EntityAnchorArgument.Anchor anchor) throws CommandSyntaxException {
        return EntityOps.result(c.getSource(), EntityArgument.withEntitiesAsync(c, "targets", t -> EntityArgument.withEntityAsync(c, "facingEntity",
                f -> toPosition(c, t, null, new LookAt(anchor.apply(f.get(0)), f.get(0).id(), anchor.ordinal())))));
    }

    private static List<Rider> self(CommandSource source) throws CommandSyntaxException {
        return List.of(source.getEntityOrException());
    }

    /** 좌표로 옮긴다. rotation 이 null 이면 각자 지금 회전을 유지한다(상대 회전 0). */
    private static CompletableFuture<Integer> toPosition(CommandContext<CommandSource> c, List<Rider> targets, RotationArgument.Rotation rotation, LookAt look)
            throws CommandSyntaxException {
        return toPositionAsync(c.getSource(), targets, c.getArgument("location", BlockPosArgument.Coordinates.class), rotation, look);
    }

    /** 바닐라 getRelatives: '~'·'^' 인 좌표 축은 속도를 잇고, 같은 차원이면 위치도 상대값으로. 회전은 생략했거나 '~' 면 상대값. */
    static int relatives(BlockPosArgument.Coordinates location, RotationArgument.Rotation rotation, boolean sameDimension) {
        boolean x = true, y = true, z = true;   // ^ 좌표는 세 축 모두 상대
        if (location instanceof BlockPosArgument.World w) {
            x = w.c().x().relative();
            y = w.c().y().relative();
            z = w.c().z().relative();
        }
        int r = 0;
        if (x) r |= Relative.DELTA_X | (sameDimension ? Relative.X : 0);
        if (y) r |= Relative.DELTA_Y | (sameDimension ? Relative.Y : 0);
        if (z) r |= Relative.DELTA_Z | (sameDimension ? Relative.Z : 0);
        if (rotation == null || rotation.isPitchRelative()) r |= Relative.X_ROT;
        if (rotation == null || rotation.isYawRelative()) r |= Relative.Y_ROT;
        return r;
    }

    static CompletableFuture<Integer> toPositionAsync(CommandSource source, List<Rider> targets, BlockPosArgument.Coordinates location,
                                                      RotationArgument.Rotation rotation, LookAt look) throws CommandSyntaxException {
        double[] pos = location.getPosition(source);
        Vec2Argument.Vec2 rot = rotation == null ? null : rotation.get(source);
        if (!Teleports.inSpawnableBounds(pos[0], pos[1], pos[2])) throw INVALID_POSITION.create();
        String dimension = source.level().dimension();
        List<CompletableFuture<Void>> moves = new java.util.ArrayList<>(targets.size());
        for (Rider t : targets) {
            boolean same = t.dimensionKey().equals(dimension);
            int relatives = relatives(location, rotation, same);
            float yaw = rot == null ? t.riderYRot() : rot.y();
            float pitch = rot == null ? t.riderXRot() : rot.x();
            if ((relatives & Relative.Y_ROT) == 0) yaw = Teleports.wrapDegrees(yaw);
            if ((relatives & Relative.X_ROT) == 0) pitch = Teleports.wrapDegrees(pitch);
            // 바닐라는 옮긴 뒤(상대 회전 그대로) lookAt 을 한다: 플레이어는 player_look_at 을 따로 보내고, 일반 엔티티는 도착 회전이 곧 바라보는 방향이다.
            // 다른 차원으로 간 일반 엔티티는 lookAt 이 옛 엔티티에 가서 안 바뀐다.
            EntityAnchorArgument.Anchor from = source.getAnchor();
            double eye = from == EntityAnchorArgument.Anchor.EYES ? t.eyeY() - t.y() : 0.0;
            float[] facing = look == null ? null : Teleports.lookAt(pos[0], pos[1] + eye, pos[2], look.point());
            if (facing != null && !(t instanceof org.domi.furnace.server.entity.Player) && same) {
                yaw = facing[0];
                pitch = facing[1];
                relatives &= ~(Relative.X_ROT | Relative.Y_ROT);
            }
            var move = Teleports.teleport(source, t, dimension, pos[0], pos[1], pos[2], yaw, pitch, relatives, true);
            if (facing != null && t instanceof org.domi.furnace.server.entity.Player pl) {
                double[] pt = look.point();
                move = move.thenRun(() -> {
                    pl.setRotRaw(facing[0], facing[1]);
                    pl.send(look.entityId() < 0 ? PlayerLookAt.atPosition(from.ordinal(), pt[0], pt[1], pt[2])
                            : PlayerLookAt.atEntity(from.ordinal(), pt[0], pt[1], pt[2], look.entityId(), look.entityAnchor()));
                });
            }
            moves.add(move);
        }
        // 옮김이 모두 끝난 뒤(다음 줄이 새 위치를 읽도록) 전역 스레드에서 메시지
        return EntityOps.awaitAsync(source, CompletableFuture.allOf(moves.toArray(new CompletableFuture[0])), v -> {
            if (targets.size() == 1) {
                Rider t = targets.get(0);
                source.sendSuccess(() -> Text.translatable("commands.teleport.success.location.single", t.displayName(),
                        format(pos[0]), format(pos[1]), format(pos[2])), true);
            } else {
                source.sendSuccess(() -> Text.translatable("commands.teleport.success.location.multiple", targets.size(),
                        format(pos[0]), format(pos[1]), format(pos[2])), true);
            }
            return CompletableFuture.completedFuture(targets.size());
        });
    }

    /** 도착 엔티티의 위치·회전으로 옮긴다. */
    static CompletableFuture<Integer> toEntityAsync(CommandSource source, List<Rider> targets, Rider destination) throws CommandSyntaxException {
        double x = destination.x(), y = destination.y(), z = destination.z();
        if (!Teleports.inSpawnableBounds(x, y, z)) throw INVALID_POSITION.create();
        String dimension = destination.dimensionKey();
        float yaw = Teleports.wrapDegrees(destination.riderYRot()), pitch = Teleports.wrapDegrees(destination.riderXRot());
        List<CompletableFuture<Void>> moves = new java.util.ArrayList<>(targets.size());
        for (Rider t : targets) moves.add(Teleports.teleport(source, t, dimension, x, y, z, yaw, pitch, true));
        return EntityOps.awaitAsync(source, CompletableFuture.allOf(moves.toArray(new CompletableFuture[0])), v -> {
            if (targets.size() == 1) {
                source.sendSuccess(() -> Text.translatable("commands.teleport.success.entity.single", targets.get(0).displayName(), destination.displayName()), true);
            } else {
                source.sendSuccess(() -> Text.translatable("commands.teleport.success.entity.multiple", targets.size(), destination.displayName()), true);
            }
            return CompletableFuture.completedFuture(targets.size());
        });
    }

    /** String.format(Locale.ROOT, "%f", v). */
    static String format(double v) { return String.format(Locale.ROOT, "%f", v); }
}
