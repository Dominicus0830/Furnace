package org.domi.furnace.compat.shimgen.o3;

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
}
