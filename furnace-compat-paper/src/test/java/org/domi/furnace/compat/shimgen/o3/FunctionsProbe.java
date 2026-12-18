package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionManager;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.function.FunctionLibrary;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * MinecraftServer.functionManager(서버 함수 비추기, 2026-12-18) — 전체 껍데기 로더에서({@link FunctionsShellTest}). 서버 라이브러리에 넣은 함수·태그가
 * Paper 몸통(get·getFunctionNames·getTag)으로 보이는지, execute 가 서버 함수를 실제로 돌리는지(점수가 오르는지), 라이브러리를 바꾸면 따라오는지 본다.
 */
public final class FunctionsProbe {
    private FunctionsProbe() {}

    @SuppressWarnings("unchecked")
    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var core = server.internals();
            server.execute("scoreboard objectives add o dummy");
            ResourceId add = ResourceId.parse("probe:add");
            ResourceId twice = ResourceId.parse("probe:twice");
            server.onGlobal(() -> {
                var d = core.commands().getDispatcher();
                var src = core.functions().gameLoopSender();
                var f1 = org.domi.furnace.server.function.CommandFunction.fromLines(add, d, src, List.of("scoreboard players add #p o 1"));
                var f2 = org.domi.furnace.server.function.CommandFunction.fromLines(twice, d, src, List.of("function probe:add", "function probe:add"));
                core.functions().replaceLibrary(new FunctionLibrary(Map.of(add, f1, twice, f2), Map.of(ResourceId.parse("probe:all"), List.of(f1, f2))));
                return null;
            });
            server.tick(2);

            MinecraftServer ms = MinecraftServer.getServer();
            var lookup = MethodHandles.publicLookup();
            var fm = (ServerFunctionManager) lookup.findVirtual(ms.getClass(), "getFunctions", MethodType.methodType(ServerFunctionManager.class)).bindTo(ms).invoke();
            check(out, "same manager", true, fm == lookup.findVirtual(ms.getClass(), "getFunctions", MethodType.methodType(ServerFunctionManager.class)).bindTo(ms).invoke());
            var names = (Iterable<ResourceLocation>) lookup.findVirtual(ServerFunctionManager.class, "getFunctionNames", MethodType.methodType(Iterable.class)).bindTo(fm).invoke();
            List<String> ns = new ArrayList<>();
            names.forEach(n -> ns.add(n.toString()));
            check(out, "names", Set.of("probe:add", "probe:twice"), Set.copyOf(ns));
            var tagNames = (Iterable<ResourceLocation>) lookup.findVirtual(ServerFunctionManager.class, "getTagNames", MethodType.methodType(Iterable.class)).bindTo(fm).invoke();
            List<String> ts = new ArrayList<>();
            tagNames.forEach(n -> ts.add(n.toString()));
            check(out, "tag names", List.of("probe:all"), ts);
            var tag = (Collection<CommandFunction<CommandSourceStack>>) lookup.findVirtual(ServerFunctionManager.class, "getTag",
                    MethodType.methodType(Collection.class, ResourceLocation.class)).bindTo(fm).invoke(ResourceLocation.parse("probe:all"));
            List<String> tagIds = new ArrayList<>();
            for (var f : tag) tagIds.add(f.id().toString());
            check(out, "tag members", List.of("probe:add", "probe:twice"), tagIds);
            var get = lookup.findVirtual(ServerFunctionManager.class, "get", MethodType.methodType(Optional.class, ResourceLocation.class)).bindTo(fm);
            check(out, "missing", Optional.empty(), get.invoke(ResourceLocation.parse("probe:none")));
            var twiceFn = (Optional<CommandFunction<CommandSourceStack>>) get.invoke(ResourceLocation.parse("probe:twice"));
            check(out, "found", "probe:twice", twiceFn.map(f -> f.id().toString()).orElse(null));

            var stack = (CommandSourceStack) lookup.findVirtual(ms.getClass(), "createCommandSourceStack", MethodType.methodType(CommandSourceStack.class)).bindTo(ms).invoke();
            fm.execute(twiceFn.orElseThrow(), stack);   // 시험 스레드(전역 아님) → 전역에서 돌고 기다린다
            check(out, "ran twice", 2, server.execute("scoreboard players get #p o").result());
            server.onGlobal(() -> { fm.execute(twiceFn.orElseThrow(), stack); return null; });   // 전역 → 바로
            check(out, "ran again on global", 4, server.execute("scoreboard players get #p o").result());

            // 라이브러리를 바꾸면(/reload) 목록이 따라온다
            server.onGlobal(() -> { core.functions().replaceLibrary(FunctionLibrary.EMPTY); return null; });
            check(out, "after reload", Optional.empty(), get.invoke(ResourceLocation.parse("probe:add")));
            fm.execute(twiceFn.orElseThrow(), stack);   // 서버가 모르는 이름 → 경고만, 점수 그대로
            check(out, "unknown not run", 4, server.execute("scoreboard players get #p o").result());
        } catch (Throwable t) {
            out.add("probe threw: " + t);
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add(sw.toString());
        } finally {
            server.close();
        }
        return out;
    }

    private static void check(List<String> out, String what, Object want, Object got) {
        if (!java.util.Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }
}
