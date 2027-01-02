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

    /** 바닐라 생성자·validate: 새 디스패처에 등록한 뿌리, 콘솔 권한, 서버로 가는 실행. */
    public static String vanillaRegistry() throws Exception {
        Class<?> selection = Class.forName("net.minecraft.commands.Commands$CommandSelection", true, ShimNmsCommandsProbe.class.getClassLoader());
        Class<?> context = Class.forName("net.minecraft.commands.CommandBuildContext", true, ShimNmsCommandsProbe.class.getClassLoader());
        var ctor = net.minecraft.commands.Commands.class.getConstructor(selection, context);
        Object dedicated = selection.getEnumConstants()[1];
        Object ctx = Class.forName("org.domi.furnace.compat.nms.NmsCommandRegistry", true, ShimNmsCommandsProbe.class.getClassLoader())
                .getMethod("validationContext").invoke(null);
        var made = (net.minecraft.commands.Commands) ctor.newInstance(dedicated, ctx);
        net.minecraft.commands.Commands.class.getMethod("validate").invoke(null);
        var d = made.getDispatcher();
        var root = d.getRoot();
        boolean all = root.getChild("give") != null && root.getChild("ban") != null && root.getChild("minecraft:tp") != null
                && root.getChild("debugconfig") == null && root.getChild("publish") == null;
        return "roots=" + all + ";can=" + root.getChild("say").canUse(console()) + ";run=" + d.execute("say probe", console());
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

    /**
     * 남은 바닐라 인자 값(2편): 프로필·메시지는 선택자 읽개 손 조각, 차원·시선 기준·시간·글자 모양은 손 조각 읽기, 꺼내기는 Paper 몸통.
     * 메시지의 선택자는 플레이어 표시 이름을 주인 스레드에서 읽으므로 다른 스레드에서 부르고 서버 틱을 돌린다.
     */
    public static String arguments() throws Exception {
        String A = "net.minecraft.commands.arguments.";
        StringBuilder out = new StringBuilder();
        Class<?> gp = Class.forName(A + "GameProfileArgument");
        Object gpt = gp.getMethod("gameProfile").invoke(null);
        out.append("profile=").append(profileNames(gp.getMethod("getGameProfiles", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(gpt, "Ana"), "t")));
        out.append(";profiles=").append(profileNames(gp.getMethod("getGameProfiles", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(gpt, "@a"), "t")));
        out.append(";profileErr=").append(error(() -> ((com.mojang.brigadier.arguments.ArgumentType<?>) gpt).parse(new com.mojang.brigadier.StringReader("@x"))));
        Class<?> dim = Class.forName(A + "DimensionArgument");
        Object level = dim.getMethod("getDimension", com.mojang.brigadier.context.CommandContext.class, String.class)
                .invoke(null, ctx(dim.getMethod("dimension").invoke(null), "minecraft:overworld"), "t");
        out.append(";dimension=").append(((net.minecraft.server.level.ServerLevel) level).getWorld().getName());
        Class<?> msg = Class.forName(A + "MessageArgument");
        Object mt = msg.getMethod("message").invoke(null);
        java.lang.reflect.Method getMessage = msg.getMethod("getMessage", com.mojang.brigadier.context.CommandContext.class, String.class);
        var ctxSel = ctx(mt, "hi @a and a@b");
        var done = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                return ((net.minecraft.network.chat.Component) getMessage.invoke(null, ctxSel, "t")).getString();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        while (!done.isDone()) server.tick(1);
        out.append(";message=").append(done.get());
        Class<?> anchor = Class.forName(A + "EntityAnchorArgument");
        Object at = anchor.getMethod("anchor").invoke(null);
        out.append(";anchor=").append(anchor.getMethod("getAnchor", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(at, "eyes"), "t"));
        out.append(";anchorErr=").append(error(() -> ((com.mojang.brigadier.arguments.ArgumentType<?>) at).parse(new com.mojang.brigadier.StringReader("nose"))));
        Class<?> time = Class.forName(A + "TimeArgument");
        var tt = (com.mojang.brigadier.arguments.ArgumentType<?>) time.getMethod("time").invoke(null);
        out.append(";time=").append(tt.parse(new com.mojang.brigadier.StringReader("3d"))).append(',').append(tt.parse(new com.mojang.brigadier.StringReader("1.5s")));
        out.append(";timeErr=").append(error(() -> tt.parse(new com.mojang.brigadier.StringReader("5x"))));
        var tmin = (com.mojang.brigadier.arguments.ArgumentType<?>) time.getMethod("time", int.class).invoke(null, 100);
        out.append(";timeMin=").append(error(() -> tmin.parse(new com.mojang.brigadier.StringReader("1t"))));
        Class<?> style = Class.forName(A + "StyleArgument");
        Object st = style.getMethod("style", Class.forName("net.minecraft.commands.CommandBuildContext")).invoke(null, buildContext());
        var s = (net.minecraft.network.chat.Style) style.getMethod("getStyle", com.mojang.brigadier.context.CommandContext.class, String.class).invoke(null, ctx(st, "{\"bold\":true}"), "t");
        out.append(";style=").append(s.isBold()).append(',').append(s.isItalic());
        return out.toString();
    }

    /** 명령 트리 안쪽(2026-12-23): 비공개 메서드·NULL 출처·선택자의 종류 조건. */
    public static String internals() throws Exception {
        var ms = net.minecraft.server.MinecraftServer.getServer();
        var commands = ms.getCommands();
        var stack = console();
        StringBuilder out = new StringBuilder();
        var root = new com.mojang.brigadier.tree.RootCommandNode<net.minecraft.commands.CommandSourceStack>();
        var from = new com.mojang.brigadier.tree.RootCommandNode<net.minecraft.commands.CommandSourceStack>();
        var lit = com.mojang.brigadier.builder.LiteralArgumentBuilder.<net.minecraft.commands.CommandSourceStack>literal("abc")
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<net.minecraft.commands.CommandSourceStack>literal("def")).build();
        from.addChild(lit);
        var map = new java.util.HashMap<>();
        map.put(from, root);
        invoke(commands, "fillUsableCommands", from.getChildren(), root, stack, map);
        out.append("filled=").append(root.getChild("abc") != null && root.getChild("abc").getChild("def") != null);
        var player = ms.getPlayerList().getPlayers().get(0);
        invoke(commands, "runSync", player, new ArrayList<>(List.of("abc")), root);
        invoke(commands, "sendAsync", player, from.getChildren());
        server.tick(2);
        var parse = commands.getDispatcher().parse("nothing here", stack);
        Object chain = invoke(commands, "finishParsing", parse, "nothing here", stack, "nothing here");
        out.append(";unknown=").append(chain == null);
        var nullSource = Class.forName("net.minecraft.commands.CommandSource").getField("NULL");
        nullSource.setAccessible(true);
        var get = Class.forName("net.minecraft.commands.CommandSource").getMethod("getBukkitSender", net.minecraft.commands.CommandSourceStack.class);
        get.setAccessible(true);
        out.append(";null='").append(((org.bukkit.command.CommandSender) get.invoke(nullSource.get(null), stack)).getName()).append('\'');
        var bukkit = player.getBukkitEntity();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "execute at " + bukkit.getName() + " run summon minecraft:pig ~ ~ ~");
        for (int i = 0; i < 100 && bukkit.getWorld().getEntities().size() < 2; i++) server.tick(1);
        Class<?> ea = Class.forName("net.minecraft.commands.arguments.EntityArgument");
        var type = (com.mojang.brigadier.arguments.ArgumentType<?>) ea.getMethod("entities").invoke(null);
        for (String text : new String[] {"@e[type=minecraft:pig]", "@e"}) {
            var found = new ArrayList<>();
            invoke(type.parse(new com.mojang.brigadier.StringReader(text)), "addEntities", found, player.serverLevel(), null,
                    (java.util.function.Predicate<net.minecraft.world.entity.Entity>) e -> true);
            out.append(";found=").append(found.size());
        }
        return out.toString();
    }

    private static Object invoke(Object target, String name, Object... args) throws Exception {
        for (var m : target.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }

    private interface Parse { Object run() throws Exception; }

    private static String error(Parse p) {
        try {
            return "none:" + p.run();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return e.getMessage();
        } catch (Exception e) {
            return e.toString();
        }
    }

    /** 플러그인(CommandAPI 등)이 만드는 것과 같은 명령 문맥: 서버 레지스트리 + 켜진 기능. */
    private static Object buildContext() throws Exception {
        var srv = net.minecraft.server.MinecraftServer.getServer();
        return Class.forName("net.minecraft.commands.CommandBuildContext").getMethod("simple", Class.forName("net.minecraft.core.HolderLookup$Provider"),
                Class.forName("net.minecraft.world.flag.FeatureFlagSet")).invoke(null, srv.registryAccess(), srv.getWorldData().getDataConfiguration().enabledFeatures());
    }

    private static String profileNames(Object profiles) {
        List<String> n = new ArrayList<>();
        for (Object p : (java.util.Collection<?>) profiles) n.add(((net.minecraft.server.players.NameAndId) p).name());
        return n.toString();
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
