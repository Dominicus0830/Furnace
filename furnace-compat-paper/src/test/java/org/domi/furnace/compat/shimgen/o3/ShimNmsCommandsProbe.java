package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 바닐라 명령 관리자({@code MinecraftServer#getCommands})에 닿던 Paper 몸통(함수 관리자의 디스패처·명령 출처의 디스패처·명령 블록 등)이
 * 전체 껍데기에서 같은 거울 디스패처를 보는지. 따로 된 로더(전체 껍데기 jar 가 앞)에 올라가 시험 서버를 띄운다.
 */
public final class ShimNmsCommandsProbe {
    static FurnaceTestServer server;

    private ShimNmsCommandsProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    /** 플레이어 하나를 들인다(선택자 시험용). */
    public static void join(String name) {
        server.join(name);
        server.tick(2);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    private static net.minecraft.commands.CommandSourceStack console() {
        return net.minecraft.commands.CommandSourceStack.furnaceOf(Bukkit.getConsoleSender());
    }

    /** 컴파일 때는 손 조각만 보이므로(Paper 몸통은 전체 껍데기가 채운다) 이름으로 부른다. */
    private static Object call(Object target, String name) throws ReflectiveOperationException {
        return target.getClass().getMethod(name).invoke(target);
    }

    /** 함수 관리자·명령 출처의 디스패처(Paper 몸통)가 명령 관리자의 디스패처와 같은 객체인가. */
    public static String dispatcherIdentity() throws ReflectiveOperationException {
        var ms = net.minecraft.server.MinecraftServer.getServer();
        var d = ms.getCommands().getDispatcher();
        return "functions=" + (call(call(ms, "getFunctions"), "getDispatcher") == d) + ";stack=" + (call(console(), "dispatcher") == d);
    }

    /** Paper 정적 몸통 Commands.literal 로 만든 노드 이름과, 서버 명령 그림자의 모습. */
    public static String shapes() throws ReflectiveOperationException {
        var d = net.minecraft.server.MinecraftServer.getServer().getCommands().getDispatcher();
        var say = d.getRoot().getChild("say");
        var lit = (com.mojang.brigadier.builder.LiteralArgumentBuilder<?>) net.minecraft.commands.Commands.class.getMethod("literal", String.class).invoke(null, "abc");
        return "literal=" + lit.build().getName()
                + ";say=" + (say == null ? "none" : say.getName() + ":" + say.getChildren().size() + ":" + say.canUse(console()));
    }

    /** 서버 명령 하나를 디스패처로 그 자리에서 실행한 결과 수. */
    public static int executeSay() throws Exception {
        return net.minecraft.server.MinecraftServer.getServer().getCommands().getDispatcher().execute("say probe", console());
    }

    /**
     * Paper 몸통의 엔티티 인자: EntityArgument.players()/entity() 가 읽은 선택자를 Paper 의 getPlayers·getEntity·getPlayer 가 그대로 꺼낸다.
     * 문맥은 디스패처가 만드는 것과 같은 모양(인자 이름 → 읽은 값)으로 손수 만든다.
     */
    public static String selectors() throws Exception {
        Class<?> ea = Class.forName("net.minecraft.commands.arguments.EntityArgument");
        StringBuilder out = new StringBuilder();
        out.append("players=").append(names(ea.getMethod("getPlayers", com.mojang.brigadier.context.CommandContext.class, String.class)
                .invoke(null, ctx(ea.getMethod("players").invoke(null), "@a"), "t")));
        Object one = ea.getMethod("getEntity", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(ea.getMethod("entity").invoke(null), "Ana"), "t");
        out.append(";entity=").append(((net.minecraft.world.entity.Entity) one).getBukkitEntity().getName());
        try {
            ea.getMethod("getPlayer", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(ea.getMethod("player").invoke(null), "Nobody"), "t");
            out.append(";missing=none");
        } catch (java.lang.reflect.InvocationTargetException e) {
            out.append(";missing=").append(((com.mojang.brigadier.exceptions.CommandSyntaxException) e.getCause()).getRawMessage().getString());
        }
        try {
            ea.getMethod("entity").invoke(null).getClass().getMethod("parse", com.mojang.brigadier.StringReader.class)
                    .invoke(ea.getMethod("entity").invoke(null), new com.mojang.brigadier.StringReader("@e"));
            out.append(";many=none");
        } catch (java.lang.reflect.InvocationTargetException e) {
            out.append(";many=").append(((com.mojang.brigadier.exceptions.CommandSyntaxException) e.getCause()).getRawMessage().getString());
        }
        Object sel = ((com.mojang.brigadier.arguments.ArgumentType<?>) ea.getMethod("players").invoke(null)).parse(new com.mojang.brigadier.StringReader("@a[limit=3]"));
        out.append(";max=").append(sel.getClass().getMethod("getMaxResults").invoke(sel)).append(";uses=").append(sel.getClass().getMethod("usesSelector").invoke(sel));
        return out.toString();
    }

    private static String names(Object players) {
        List<String> n = new ArrayList<>();
        for (Object p : (java.util.Collection<?>) players) n.add(((net.minecraft.server.level.ServerPlayer) p).getBukkitEntity().getName());
        java.util.Collections.sort(n);
        return n.toString();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx(Object type, String text) throws Exception {
        Object value = ((com.mojang.brigadier.arguments.ArgumentType<?>) type).parse(new com.mojang.brigadier.StringReader(text));
        var arg = new com.mojang.brigadier.context.ParsedArgument(0, text.length(), value);
        return new com.mojang.brigadier.context.CommandContext(console(), text, java.util.Map.of("t", arg), null, null, List.of(),
                com.mojang.brigadier.context.StringRange.between(0, text.length()), null, null, false);
    }
}
