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
    public java.util.Map<Thread, com.mojang.brigadier.tree.CommandNode> currentCommand = new java.util.concurrent.ConcurrentHashMap<>();
    /** 명령이 끝나면 부르는 것(바닐라 생성자의 빈 받이). */
    private com.mojang.brigadier.ResultConsumer<CommandSourceStack> consumer = (context, success, result) -> { };
    /** 바닐라 {@code /return} 값을 받는 것. */
    private java.util.function.IntConsumer returnValueConsumer = value -> { };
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

    /** 채팅 작업 줄(Paper 생성자는 TaskChainer.immediate(서버)). 정적 메서드라 이름으로 부르고, 전체 껍데기가 없으면 null. */
    private net.minecraft.util.TaskChainer chatMessageChainer = immediateChainer();

    private static net.minecraft.util.TaskChainer immediateChainer() {
        try {
            for (var m : net.minecraft.util.TaskChainer.class.getMethods()) {
                if (m.getName().equals("immediate") && java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isInstance(net.minecraft.server.MinecraftServer.getServer())) {
                    return (net.minecraft.util.TaskChainer) m.invoke(null, net.minecraft.server.MinecraftServer.getServer());
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // 전체 껍데기가 없는 클래스패스
        }
        return null;
    }

    // 바닐라 with* 는 값을 바꾼 새 출처를 돌려준다 — 바뀐 칸만 여기 덮어쓰고, 나머지는 보낸이·실행 자리에서 읽는다.
    private net.minecraft.world.phys.Vec3 posOv;
    private net.minecraft.world.phys.Vec2 rotOv;
    private net.minecraft.server.level.ServerLevel levelOv;
    private boolean entityOvSet;
    private net.minecraft.world.entity.Entity entityOv;
    private String nameOv;
    private Component displayOv;
    private Integer permOv;
    private net.minecraft.commands.CommandSource sourceOv;
    private boolean silentOv;

    /** 보낸이를 감싼 출처의 Bukkit 보낸이. 공개 생성자로 만든 출처는 null — {@link #sender()} 가 출처 객체에서 풀어 준다. */
    private CommandSender sender;
    /** 서버가 준 실행 자리(보낸이만 감싼 것이면 null). */
    private final org.domi.furnace.api.command.CommandSourceView view;

    private CommandSourceStack(CommandSender sender, org.domi.furnace.api.command.CommandSourceView view) {
        this.sender = sender;
        this.view = view;
    }

    /**
     * Paper/바닐라 공개 생성자: 출력 대상·위치·시선·월드·권한 단계·이름·표시 이름·실행 엔티티를 직접 정한 출처(플러그인이 NMS 디스패처로 명령을 돌릴 때 만든다).
     * 값은 with* 와 같은 덮어쓰기 칸에 넣는다 — 보낸이는 출처 객체에서 풀린다({@link #sender()}).
     */
    public CommandSourceStack(net.minecraft.commands.CommandSource source, net.minecraft.world.phys.Vec3 position, net.minecraft.world.phys.Vec2 rotation,
                              net.minecraft.server.level.ServerLevel level, int permission, String textName, Component displayName,
                              net.minecraft.server.MinecraftServer server, net.minecraft.world.entity.Entity entity) {
        this(source, position, rotation, level, permission, textName, displayName, server, entity, false,
                (context, success, result) -> { },
                net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET,
                (net.minecraft.commands.CommandSigningContext) staticOf(net.minecraft.commands.CommandSigningContext.class, "ANONYMOUS"),
                immediateChainer(), value -> { });
    }

    protected CommandSourceStack(net.minecraft.commands.CommandSource source, net.minecraft.world.phys.Vec3 position, net.minecraft.world.phys.Vec2 rotation,
                                 net.minecraft.server.level.ServerLevel level, int permission, String textName, Component displayName,
                                 net.minecraft.server.MinecraftServer server, net.minecraft.world.entity.Entity entity, boolean silent,
                                 com.mojang.brigadier.ResultConsumer<CommandSourceStack> consumer, net.minecraft.commands.arguments.EntityAnchorArgument.Anchor anchor,
                                 net.minecraft.commands.CommandSigningContext signingContext, net.minecraft.util.TaskChainer chainer,
                                 java.util.function.IntConsumer returnValueConsumer) {
        this.sender = null;
        this.view = null;
        this.sourceOv = source;
        this.posOv = position;
        this.rotOv = rotation;
        this.levelOv = level;
        this.permOv = permission;
        this.nameOv = textName;
        this.displayOv = displayName;
        this.entityOvSet = true;
        this.entityOv = entity;
        this.silentOv = silent;
        this.consumer = consumer;
        this.anchor = anchor;
        this.signingContext = signingContext;
        this.chatMessageChainer = chainer;
        this.returnValueConsumer = returnValueConsumer;
    }

    /**
     * 이 출처의 Bukkit 보낸이. 보낸이를 감싼 출처는 그 보낸이, 공개 생성자로 만든 출처는 Paper 의 {@code source.getBukkitSender(stack)} 처럼 출처 객체에서 푼다:
     * 실행 엔티티·엔티티 출처는 그 엔티티, 서버 출처는 콘솔. 그 밖(NULL·플러그인이 만든 출처)은 출처가 직접 답한다(없으면 거절).
     */
    private CommandSender sender() {
        if (sender != null) return sender;
        if (entityOv != null) return entityOv.getBukkitEntity();
        var src = sourceOv;
        if (src instanceof net.minecraft.world.entity.Entity se) return se.getBukkitEntity();
        if (src instanceof net.minecraft.server.MinecraftServer) return org.bukkit.craftbukkit.CraftServer.INSTANCE.getConsoleSender();
        try {
            var viaSource = src == null ? null : (CommandSender) src.getClass().getMethod("getBukkitSender", CommandSourceStack.class).invoke(src, this);
            if (viaSource != null) return viaSource;
        } catch (ReflectiveOperationException | LinkageError e) {
            // 출처가 답하지 않는다(NULL 등) — 아래에서 거절
        }
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CommandSourceStack.getBukkitSender",
                "the command source " + (src == null ? "null" : src.getClass().getName()) + " has no Bukkit sender here");
    }

    private CommandSourceStack(CommandSourceStack o) {
        this(o.sender, o.view);
        bypassSelectorPermissions = o.bypassSelectorPermissions;
        currentCommand = o.currentCommand;
        consumer = o.consumer;
        returnValueConsumer = o.returnValueConsumer;
        anchor = o.anchor;
        signingContext = o.signingContext;
        chatMessageChainer = o.chatMessageChainer;
        posOv = o.posOv;
        rotOv = o.rotOv;
        levelOv = o.levelOv;
        entityOvSet = o.entityOvSet;
        entityOv = o.entityOv;
        nameOv = o.nameOv;
        displayOv = o.displayOv;
        permOv = o.permOv;
        sourceOv = o.sourceOv;
        silentOv = o.silentOv;
    }

    /** 호환 모듈 전용 — with* 로 덮어쓴 값(없으면 null). NmsServerFields 의 필드 보기가 보낸이보다 먼저 본다. */
    public Integer furnacePermissionOverride() { return permOv; }
    public String furnaceNameOverride() { return nameOv; }
    public Component furnaceDisplayNameOverride() { return displayOv; }
    public net.minecraft.commands.CommandSource furnaceSourceOverride() { return sourceOv; }
    public boolean furnaceSilentOverride() { return silentOv; }
    /** with* 로 위치·시선·월드·실행 엔티티를 바꿨나(서버가 준 실행 자리를 그대로 쓸 수 없다). */
    public boolean furnaceMoved() { return posOv != null || rotOv != null || levelOv != null || entityOvSet; }

    private int permission() { return permOv != null ? permOv : org.domi.furnace.compat.nms.NmsServerFields.stackPermissionLevel(this); }

    /** 호환 모듈 전용 — 그 보낸이로 실행하는 명령 출처. */
    public static CommandSourceStack furnaceOf(CommandSender sender) { return new CommandSourceStack(java.util.Objects.requireNonNull(sender, "sender"), null); }

    /** 호환 모듈 전용 — 서버가 준 실행 자리로 만든 명령 출처(Paper Brigadier 명령의 출처). */
    public static CommandSourceStack furnaceOf(org.domi.furnace.api.command.CommandSourceView view) {
        return new CommandSourceStack(org.domi.furnace.compat.paper.Compat.sender(view.sender()), view);
    }

    /** 호환 모듈 전용 — 이 출처를 만든 실행 자리(보낸이만 감싼 것이면 null). */
    public org.domi.furnace.api.command.CommandSourceView furnaceView() { return view; }

    /** Paper 가 더한 메서드: 이 출처의 Bukkit 엔티티(없으면 null). */
    @Override
    public org.bukkit.entity.Entity getBukkitEntity() {
        var e = getEntity();
        return e == null ? null : e.getBukkitEntity();
    }

    /** Paper 가 더한 메서드: 이 출처의 월드(없으면 null). */
    @Override
    public org.bukkit.World getBukkitWorld() {
        var level = getLevel();
        return level == null ? null : level.getWorld();
    }

    /** Paper 가 더한 메서드: 이 출처의 자리(월드·좌표가 없으면 null). */
    @Override
    public org.bukkit.Location getBukkitLocation() {
        var level = getLevel();
        var pos = getPosition();
        if (level == null || pos == null) return null;
        var rot = getRotation();
        return new org.bukkit.Location(level.getWorld(), pos.x, pos.y, pos.z, rot != null ? rot.y : 0.0F, rot != null ? rot.x : 0.0F);
    }

    /** Paper 가 더한 메서드: 이 출처의 Bukkit 보낸이. */
    @Override
    public CommandSender getBukkitSender() { return sender(); }

    public CommandSourceStack getHandle() { return this; }

    private net.minecraft.world.entity.Entity entityOrNull() {
        if (view != null) {
            org.domi.furnace.api.entity.Entity e = view.executor();
            return e == null ? null : ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(e)).getHandle();
        }
        return sender instanceof org.bukkit.craftbukkit.entity.CraftEntity ce ? ce.getHandle() : null;
    }

    /** 바닐라: 실행하는 엔티티(플레이어·엔티티 보낸이), 콘솔·명령 블록은 null. */
    public net.minecraft.world.entity.Entity getEntity() { return entityOvSet ? entityOv : entityOrNull(); }

    /** 바닐라: 실행 위치. 엔티티는 그 위치, 명령 블록은 블록 중심, 그 밖(콘솔)은 오버월드 월드 스폰 칸의 아래 모서리(오버월드 없으면 영점). */
    public net.minecraft.world.phys.Vec3 getPosition() {
        if (posOv != null) return posOv;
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
        if (rotOv != null) return rotOv;
        if (view != null) return new net.minecraft.world.phys.Vec2(view.pitch(), view.yaw());
        var e = entityOrNull();
        return e == null ? net.minecraft.world.phys.Vec2.ZERO : new net.minecraft.world.phys.Vec2(e.getXRot(), e.getYRot());
    }

    /** 바닐라: 실행 월드. 엔티티·명령 블록은 그 월드, 콘솔은 오버월드. */
    public net.minecraft.server.level.ServerLevel getLevel() {
        if (levelOv != null) return levelOv;
        if (view != null && view.world() != null) return ((org.bukkit.craftbukkit.CraftWorld) org.domi.furnace.compat.paper.Compat.world(view.world())).getHandle();
        var e = entityOrNull();
        if (e != null && e.level() instanceof net.minecraft.server.level.ServerLevel sl) return sl;
        if (sender instanceof org.bukkit.command.BlockCommandSender b) return ((org.bukkit.craftbukkit.CraftWorld) b.getBlock().getWorld()).getHandle();
        return getServer().overworld();
    }

    private CommandSourceStack copy() { return new CommandSourceStack(this); }

    /** 바닐라 withSource: 같은 출처면 자기 자신. */
    public CommandSourceStack withSource(net.minecraft.commands.CommandSource source) {
        if (sourceOv == source && source != null) return this;
        var c = copy();
        c.sourceOv = source;
        return c;
    }

    /** 바닐라 withEntity: 이름과 표시 이름도 그 엔티티의 것으로 바뀐다. */
    public CommandSourceStack withEntity(net.minecraft.world.entity.Entity entity) {
        if (getEntity() == entity) return this;
        var c = copy();
        c.entityOvSet = true;
        c.entityOv = entity;
        c.nameOv = entity.getBukkitEntity().getName();
        c.displayOv = null; // 바닐라 Entity#getDisplayName(팀 꾸밈·마우스 올림 글)은 여기 없다 — NmsServerFields.stackDisplayName 이 거절한다
        return c;
    }

    public CommandSourceStack withPosition(net.minecraft.world.phys.Vec3 position) {
        if (getPosition().equals(position)) return this;
        var c = copy();
        c.posOv = position;
        return c;
    }

    public CommandSourceStack withRotation(net.minecraft.world.phys.Vec2 rotation) {
        if (getRotation().equals(rotation)) return this;
        var c = copy();
        c.rotOv = rotation;
        return c;
    }

    public CommandSourceStack withCallback(com.mojang.brigadier.ResultConsumer<CommandSourceStack> consumer) {
        if (java.util.Objects.equals(this.consumer, consumer)) return this;
        var c = copy();
        c.consumer = consumer;
        return c;
    }

    public CommandSourceStack withCallback(com.mojang.brigadier.ResultConsumer<CommandSourceStack> consumer,
            java.util.function.BinaryOperator<com.mojang.brigadier.ResultConsumer<CommandSourceStack>> merger) {
        return withCallback(merger.apply(this.consumer, consumer));
    }

    public CommandSourceStack withReturnValueConsumer(java.util.function.IntConsumer consumer) {
        if (this.returnValueConsumer == consumer) return this;
        var c = copy();
        c.returnValueConsumer = consumer;
        return c;
    }

    public java.util.function.IntConsumer getReturnValueConsumer() { return returnValueConsumer; }

    public void onCommandComplete(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, boolean success, int result) {
        if (consumer != null) consumer.onCommandComplete(context, success, result);
    }

    /** 바닐라 withSuppressedOutput: 이미 조용하거나 출처가 늘 받아들이면(alwaysAccepts) 그대로. */
    public CommandSourceStack withSuppressedOutput() {
        if (silentOv || org.domi.furnace.compat.nms.NmsServerFields.stackSource(this).alwaysAccepts()) return this;
        var c = copy();
        c.silentOv = true;
        return c;
    }

    public CommandSourceStack withPermission(int level) {
        if (permission() == level) return this;
        var c = copy();
        c.permOv = level;
        return c;
    }

    /** 바닐라 withMaximumPermission: 지금보다 높은 값을 줄 때만 바뀐다(이름과 달리 올리는 쪽). */
    public CommandSourceStack withMaximumPermission(int level) {
        if (level <= permission()) return this;
        var c = copy();
        c.permOv = level;
        return c;
    }

    public CommandSourceStack withAnchor(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor anchor) {
        if (anchor == this.anchor) return this;
        var c = copy();
        c.anchor = anchor;
        return c;
    }

    /** 바닐라 withLevel: 차원 이동 배율(네더 1/8)만큼 x·z 를 곱한 위치로 옮긴다. */
    public CommandSourceStack withLevel(net.minecraft.server.level.ServerLevel level) {
        var current = getLevel();
        if (level == current) return this;
        double scale = current.dimensionType().coordinateScale() / level.dimensionType().coordinateScale();
        var pos = getPosition();
        var c = copy();
        c.levelOv = level;
        c.posOv = new net.minecraft.world.phys.Vec3(pos.x * scale, pos.y, pos.z * scale);
        return c;
    }

    public CommandSourceStack withChatMessageChainer(net.minecraft.util.TaskChainer chainer) {
        if (chainer == chatMessageChainer) return this;
        var c = copy();
        c.chatMessageChainer = chainer;
        return c;
    }

    public CommandSourceStack withSigningContext(net.minecraft.commands.CommandSigningContext signingContext) {
        if (signingContext == this.signingContext) return this;
        var c = copy();
        c.signingContext = signingContext;
        return c;
    }

    public net.minecraft.server.MinecraftServer getServer() { return net.minecraft.server.MinecraftServer.getServer(); }

    /**
     * 바닐라: 이 출처에 시스템 메시지를 보낸다. 플레이어는 채팅에 그대로(글 꾸밈·클릭·호버 포함), 콘솔·명령 블록은 평문(서버 언어로 번역한 글)으로 받는다.
     */
    public void sendSystemMessage(Component message) {
        if (sender == null && sourceOv != null) {   // 공개 생성자 출처: 바닐라처럼 출력 대상(출처 객체)이 받는다 — NULL 은 버린다, 플러그인 출처는 자기 메서드로
            try {
                sourceOv.getClass().getMethod("sendSystemMessage", Component.class).invoke(sourceOv, message);
                return;
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException re) throw re;
                if (e.getCause() instanceof Error er) throw er;
                throw new IllegalStateException(e.getCause());
            } catch (ReflectiveOperationException | LinkageError noMethod) {
                // 전체 껍데기가 없는 클래스패스 — 아래 보낸이 길로
            }
        }
        var sender = sender();
        if (sender instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) cp.getHandle().sendSystemMessage(message);
        else sender.sendMessage(message.getString());
    }

    @Override
    public String toString() { return "CommandSourceStack{" + (sender != null ? sender.getName() : textNameForString()) + "}"; }

    private String textNameForString() { return nameOv; }
}
