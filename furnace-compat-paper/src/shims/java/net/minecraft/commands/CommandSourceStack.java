package net.minecraft.commands;

import net.minecraft.network.chat.Component;
import org.bukkit.command.CommandSender;

/**
 * 명령을 실행하는 쪽(Mojang 이름 shim, NMS shim 5번 묶음). Bukkit 명령 보낸이({@link CommandSender}) 하나를 감싼 것({@link #furnaceOf(CommandSender)})이거나,
 * Paper Brigadier 명령이 실행될 때 서버가 준 실행 자리({@link #furnaceOf(org.domi.furnace.api.command.CommandSourceView)} — /execute as·at 로 바뀐 실행 엔티티·
 * 월드·좌표·시선이 그대로 보인다)다. 바닐라의 권한 단계·결과 콜백 같은 멤버는 아직 없다(호출 위치에서 실패).
 */
class CommandSourceStack {

    /** Paper 필드: 선택자 권한 검사를 건너뛰는지(기본 false). */
    public boolean bypassSelectorPermissions;
    /** Paper 필드: 스레드마다 지금 실행 중인 명령 노드(처음엔 없음). */
    @SuppressWarnings("rawtypes")
    public java.util.Map<Thread, com.mojang.brigadier.tree.CommandNode> currentCommand;
    private net.minecraft.commands.CommandResultCallback resultCallback = (net.minecraft.commands.CommandResultCallback) staticOf(net.minecraft.commands.CommandResultCallback.class, "EMPTY");
    private net.minecraft.commands.arguments.EntityAnchorArgument.Anchor anchor = net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET;
    private net.minecraft.commands.CommandSigningContext signingContext = (net.minecraft.commands.CommandSigningContext) staticOf(net.minecraft.commands.CommandSigningContext.class, "ANONYMOUS");

    /** 껍데기가 채우는 정적 상수(EMPTY·ANONYMOUS)를 이름으로 읽는다 — 손 조각 컴파일 때는 아직 안 보이고, 전체 껍데기 없는 클래스패스에서는 null. */
    private static Object staticOf(Class<?> type, String name) {
        try {
            return type.getField(name).get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null; // 전체 껍데기가 없는 클래스패스(단위 시험)에서는 상수가 없다
        }
    }

    private final CommandSender sender;
    /** 서버가 준 실행 자리(보낸이만 감싼 것이면 null). */
    private final org.domi.furnace.api.command.CommandSourceView view;

    private CommandSourceStack(CommandSender sender, org.domi.furnace.api.command.CommandSourceView view) {
        this.sender = java.util.Objects.requireNonNull(sender, "sender");
        this.view = view;
    }

    /** 호환 모듈 전용 — 그 보낸이로 실행하는 명령 출처. */
    public static CommandSourceStack furnaceOf(CommandSender sender) { return new CommandSourceStack(sender, null); }

    /** 호환 모듈 전용 — 서버가 준 실행 자리로 만든 명령 출처(Paper Brigadier 명령의 출처). */
    public static CommandSourceStack furnaceOf(org.domi.furnace.api.command.CommandSourceView view) {
        return new CommandSourceStack(org.domi.furnace.compat.paper.Compat.sender(view.sender()), view);
    }

    /** 호환 모듈 전용 — 이 출처를 만든 실행 자리(보낸이만 감싼 것이면 null). */
    public org.domi.furnace.api.command.CommandSourceView furnaceView() { return view; }

    /** Paper 가 더한 메서드: 이 출처의 Bukkit 보낸이. */
    @Override
    public CommandSender getBukkitSender() { return sender; }

    @Override
    public CommandSourceStack getHandle() { return this; }

    private net.minecraft.world.entity.Entity entityOrNull() {
        if (view != null) {
            org.domi.furnace.api.entity.Entity e = view.executor();
            return e == null ? null : ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(e)).getHandle();
        }
        return sender instanceof org.bukkit.craftbukkit.entity.CraftEntity ce ? ce.getHandle() : null;
    }

    /** 바닐라: 실행하는 엔티티(플레이어·엔티티 보낸이), 콘솔·명령 블록은 null. */
    public net.minecraft.world.entity.Entity getEntity() { return entityOrNull(); }

    /** 바닐라: 실행 위치. 엔티티는 그 위치, 명령 블록은 블록 중심, 그 밖(콘솔)은 오버월드 월드 스폰 칸의 아래 모서리(오버월드 없으면 영점). */
    public net.minecraft.world.phys.Vec3 getPosition() {
        if (view != null) return new net.minecraft.world.phys.Vec3(view.x(), view.y(), view.z());
        var e = entityOrNull();
        if (e != null) return e.position();
        if (sender instanceof org.bukkit.command.BlockCommandSender b) {
            var l = b.getBlock().getLocation();
            return new net.minecraft.world.phys.Vec3(l.getBlockX() + 0.5, l.getBlockY() + 0.5, l.getBlockZ() + 0.5);
        }
        // 바닐라·Paper 콘솔 출처: 오버월드 월드 스폰 칸의 아래 모서리(오버월드가 없을 때만 영점)
        var overworld = getServer().overworld();
        return overworld == null ? net.minecraft.world.phys.Vec3.ZERO : net.minecraft.world.phys.Vec3.atLowerCornerOf(overworld.getSharedSpawnPos());
    }

    /** 바닐라: 실행 시선(x=피치, y=요). 엔티티만 값이 있고 나머지는 영. */
    public net.minecraft.world.phys.Vec2 getRotation() {
        if (view != null) return new net.minecraft.world.phys.Vec2(view.pitch(), view.yaw());
        var e = entityOrNull();
        return e == null ? net.minecraft.world.phys.Vec2.ZERO : new net.minecraft.world.phys.Vec2(e.getXRot(), e.getYRot());
    }

    /** 바닐라: 실행 월드. 엔티티·명령 블록은 그 월드, 콘솔은 오버월드. */
    public net.minecraft.server.level.ServerLevel getLevel() {
        if (view != null && view.world() != null) return ((org.bukkit.craftbukkit.CraftWorld) org.domi.furnace.compat.paper.Compat.world(view.world())).getHandle();
        var e = entityOrNull();
        if (e != null && e.level() instanceof net.minecraft.server.level.ServerLevel sl) return sl;
        if (sender instanceof org.bukkit.command.BlockCommandSender b) return ((org.bukkit.craftbukkit.CraftWorld) b.getBlock().getWorld()).getHandle();
        return getServer().overworld();
    }

    public net.minecraft.server.MinecraftServer getServer() { return net.minecraft.server.MinecraftServer.getServer(); }

    /**
     * 바닐라: 이 출처에 시스템 메시지를 보낸다. 플레이어는 채팅에 그대로(글 꾸밈·클릭·호버 포함), 콘솔·명령 블록은 평문(서버 언어로 번역한 글)으로 받는다.
     */
    public void sendSystemMessage(Component message) {
        if (sender instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) cp.getHandle().sendSystemMessage(message);
        else sender.sendMessage(message.getString());
    }

    @Override
    public String toString() { return "CommandSourceStack{" + sender.getName() + "}"; }
}
