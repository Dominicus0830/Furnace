package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionLibrary;
import net.minecraft.server.ServerFunctionManager;
import org.domi.furnace.api.command.CommandSourceView;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;

/**
 * 필드 리다이렉트 {@code MinecraftServer.functionManager}: 서버 함수(데이터 팩 {@code function})를 Paper {@code ServerFunctionManager} 모양으로 보여 준다.
 * <ul>
 *   <li>{@link Library} — 함수·태그 목록을 그때그때 서버 라이브러리에서 읽는다({@code /reload} 뒤 새 목록). 함수 하나는 {@link Function}.</li>
 *   <li>{@link Manager} — 실행은 서버 함수 관리자로(같은 명령 큐·같은 함수 이벤트). 나머지(get·getTag·이름 목록·tick)는 Paper 몸통이 라이브러리로 한다.</li>
 * </ul>
 */
public final class NmsFunctions {

    private NmsFunctions() {}

    private static volatile Manager instance;

    /** 리다이렉트 접근자(얇은 껍데기에서는 상위 생성자가 던지므로 처음 읽을 때 만든다). */
    public static ServerFunctionManager functionManager(MinecraftServer self) {
        var i = instance;
        if (i != null) return i;
        synchronized (NmsFunctions.class) {
            if (instance == null) instance = new Manager(self, new Library());
            return instance;
        }
    }

    /** 함수 라이브러리({@code ReloadableServerResources.getFunctionLibrary} — 관리자와 같은 객체). */
    public static ServerFunctionLibrary library(MinecraftServer self) { return ((Manager) functionManager(self)).library; }

    /** 명령 출처 → 서버가 아는 실행 자리(보낸 쪽·월드·좌표·시선·실행 엔티티). */
    static CommandSourceView where(CommandSourceStack s) {
        var sender = Compat.furnaceSender(s.getBukkitSender());
        var world = s.getLevel().getWorld().furnaceHandle();
        var pos = s.getPosition();
        var rot = s.getRotation();
        var e = s.getEntity();
        var executor = e == null ? null : e.getBukkitEntity().furnaceHandle();
        return new CommandSourceView() {
            @Override public org.domi.furnace.api.command.CommandSender sender() { return sender; }
            @Override public org.domi.furnace.api.world.World world() { return world; }
            @Override public double x() { return pos.x; }
            @Override public double y() { return pos.y; }
            @Override public double z() { return pos.z; }
            @Override public float yaw() { return rot.y; }
            @Override public float pitch() { return rot.x; }
            @Override public org.domi.furnace.api.entity.Entity executor() { return executor; }
        };
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(NmsFunctions.class);

    /** 서버가 함수를 돌린다. 서버가 모르는 이름이면 false. */
    static boolean run(ResourceLocation id, CommandSourceStack source) {
        return CompatInternals.get().runFunction(id.toString(), null, where(source),
                NmsServerFields.stackPermissionLevel(source), source.furnaceSilentOverride());
    }

    /** 서버 함수 하나. 내용은 서버가 들고 있으므로 항목은 "그 함수를 서버에서 돌린다" 하나뿐이다. */
    public static final class Function extends CommandFunction {
        Function(ResourceLocation id) { super(id, new Entry[] {new RunOnServer(id)}); }
    }

    private record RunOnServer(ResourceLocation id) implements CommandFunction.Entry {
        @Override
        public void execute(ServerFunctionManager manager, CommandSourceStack source, java.util.Deque<ServerFunctionManager.QueuedCommand> queue,
                            int maxChainLength, int depth, ServerFunctionManager.TraceCallbacks tracer) { run(id, source); }
    }

    /** 서버 함수 라이브러리를 비추는 {@code ServerFunctionLibrary}. */
    public static final class Library extends ServerFunctionLibrary {

        Library() { super(2, null); }

        private static Internals in() { return CompatInternals.get(); }

        @Override
        public Optional<CommandFunction> getFunction(ResourceLocation id) {
            return in().functionNames().contains(id.toString()) ? Optional.of(new Function(id)) : Optional.empty();
        }

        @Override
        public Map<ResourceLocation, CommandFunction> getFunctions() {
            Map<ResourceLocation, CommandFunction> out = new LinkedHashMap<>();
            for (String n : in().functionNames()) {
                ResourceLocation id = new ResourceLocation(n);
                out.put(id, new Function(id));
            }
            return java.util.Collections.unmodifiableMap(out);
        }

        @Override
        public Collection<CommandFunction> getTag(ResourceLocation id) {
            List<CommandFunction> out = new ArrayList<>();
            for (String n : in().functionTag(id.toString())) out.add(new Function(new ResourceLocation(n)));
            return out;
        }

        @Override
        public Iterable<ResourceLocation> getAvailableTags() {
            List<ResourceLocation> out = new ArrayList<>();
            for (String n : in().functionTagNames()) out.add(new ResourceLocation(n));
            return out;
        }
    }

    /** 서버 함수 관리자를 비추는 {@code ServerFunctionManager}: 서버 함수는 서버 관리자로 돌린다. */
    public static final class Manager extends ServerFunctionManager {

        /** 이 관리자의 라이브러리({@code MinecraftServer.resources} 묶음도 같은 객체를 준다). */
        final Library library;

        Manager(MinecraftServer server, Library library) {
            super(server, library);
            this.library = library;
        }

        /**
         * 바닐라 execute: 서버 관리자로 돌린다(같은 명령 큐·같은 함수 이벤트). 함수 본문은 서버가 들고 있으므로 플러그인이 따로 만든 함수 객체도
         * 그 이름의 서버 함수로 돈다. 서버가 모르는 이름이면 경고만 남긴다.
         * <p>Paper 와 다른 점: 돌려주는 값은 실행한 명령 수가 아니라 돌렸으면 1, 못 돌렸으면 0 이고, 추적({@code tracer})은 받지 않는다.
         */
        @Override
        public int execute(CommandFunction function, CommandSourceStack source, ServerFunctionManager.TraceCallbacks tracer) {
            if (tracer != null) throw new UnsupportedNmsCall("ServerFunctionManager.execute", "function tracing is only available through /debug function");
            if (run(function.getId(), source)) return 1;
            LOG.warn("Failed to execute function {}", function.getId());
            return 0;
        }

        @Override
        public int execute(CommandFunction function, CommandSourceStack source) { return execute(function, source, null); }
    }
}
