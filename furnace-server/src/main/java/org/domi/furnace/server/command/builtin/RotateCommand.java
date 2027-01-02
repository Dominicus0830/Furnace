// /rotate <target> <rotation> | facing entity <facingEntity> [facingAnchor] | facing <facingLocation> (바닐라 RotateCommand·LookAt).
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.command.arguments.EntityAnchorArgument;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.RotationArgument;
import org.domi.furnace.server.command.arguments.Vec2Argument;
import org.domi.furnace.server.command.arguments.Vec3Argument;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.net.protocol.play.PlayerLookAt;
import org.domi.furnace.server.net.protocol.play.PlayerRotation;

@VanillaPort("net.minecraft.server.commands.RotateCommand")
public final class RotateCommand {

    private RotateCommand() {}

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("rotate").requires(CommandSource.needs(2))
                .then(argument("target", EntityArgument.entity())
                        .then(argument("rotation", RotationArgument.rotation()).executes(RotateCommand::rotate))
                        .then(literal("facing")
                                .then(literal("entity")
                                        .then(argument("facingEntity", EntityArgument.entity())
                                                .executes(c -> facingEntity(c, EntityAnchorArgument.Anchor.FEET))
                                                .then(argument("facingAnchor", EntityAnchorArgument.anchor())
                                                        .executes(c -> facingEntity(c, EntityAnchorArgument.getAnchor(c, "facingAnchor"))))))
                                .then(argument("facingLocation", Vec3Argument.vec3())
                                        .executes(c -> apply(c, pl -> Vec3Argument.getVec3(c, "facingLocation"), -1, 0))))));
    }

    private static int rotate(CommandContext<CommandSource> c) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        var coordinates = RotationArgument.getRotation(c, "rotation");
        Vec2Argument.Vec2 rot = coordinates.get(source);   // x = pitch, y = yaw
        return EntityOps.result(source, EntityArgument.withEntityAsync(c, "target", t -> finish(source, t.get(0), r -> {
            if (r instanceof Player p) {
                boolean relY = coordinates.isYawRelative(), relX = coordinates.isPitchRelative();   // 상대 축은 대상의 지금 시선과의 차이로 보낸다
                p.send(new PlayerRotation(relY ? rot.y() - p.yaw() : rot.y(), relY, relX ? rot.x() - p.pitch() : rot.x(), relX));   // ServerPlayer.forceSetRotation: 패킷만(서버 회전은 클라이언트 응답이 바꾼다)
            } else if (r instanceof Entity e) {
                e.setYRot(rot.y());
                if (e instanceof LivingEntity l) l.setYHeadRot(rot.y());
                e.setXRot(Math.clamp(rot.x() % 360.0F, -90.0F, 90.0F));
                e.yRotO = e.yRot();
                e.xRotO = e.xRot();
            }
        })));
    }

    private static int facingEntity(CommandContext<CommandSource> c, EntityAnchorArgument.Anchor anchor) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return EntityOps.result(source, EntityArgument.withEntityAsync(c, "facingEntity",
                f -> lookAsync(c, r -> anchor.apply(f.get(0)), f.get(0).id(), anchor.ordinal())));
    }

    /** 바라볼 점을 구해 대상에게 적용한다. entityId 가 0 이상이면 플레이어에게 엔티티를 바라보는 패킷을 보낸다. */
    private static int apply(CommandContext<CommandSource> c, PointOf point, int entityId, int entityAnchor) throws CommandSyntaxException {
        return EntityOps.result(c.getSource(), lookAsync(c, point, entityId, entityAnchor));
    }

    @FunctionalInterface
    private interface PointOf {
        double[] get(Rider r);
    }

    private static CompletableFuture<Integer> lookAsync(CommandContext<CommandSource> c, PointOf point, int entityId, int entityAnchor) {
        CommandSource source = c.getSource();
        try {
            return EntityArgument.withEntityAsync(c, "target", t -> finish(source, t.get(0), r -> {
                double[] at = point.get(r);
                double[] from = source.getAnchor().apply(r);
                float[] look = Teleports.lookAt(from[0], from[1], from[2], at);
                if (r instanceof Player p) {
                    p.setRotRaw(look[0], look[1]);
                    p.send(entityId < 0 ? PlayerLookAt.atPosition(source.getAnchor().ordinal(), at[0], at[1], at[2])
                            : PlayerLookAt.atEntity(source.getAnchor().ordinal(), at[0], at[1], at[2], entityId, entityAnchor));
                } else if (r instanceof Entity e) {
                    e.setXRot(look[1]);
                    e.setYRot(look[0]);
                    if (e instanceof LivingEntity l) l.setYHeadRot(e.yRot());
                    e.xRotO = e.xRot();
                    e.yRotO = e.yRot();
                }
            }));
        } catch (CommandSyntaxException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /** 대상의 주인 스레드에서 task 를 하고 성공 문구를 낸다. */
    private static CompletableFuture<Integer> finish(CommandSource source, Rider target, java.util.function.Consumer<Rider> task) {
        return EntityOps.awaitAsync(source, EntityOps.onOwner(source, target, r -> {
            task.accept(r);
            return r;
        }), v -> {
            source.sendSuccess(() -> Text.translatable("commands.rotate.success", target.displayName()), true);
            return CompletableFuture.completedFuture(1);
        });
    }
}
