package org.domi.furnace.compat.nms;

import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.execution.ExecutionContext;
import net.minecraft.commands.execution.Frame;
import net.minecraft.commands.execution.UnboundEntryAction;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.commands.functions.InstantiatedFunction;
import net.minecraft.nbt.CompoundTag;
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
 *   <li>{@link Function#instantiate} — 바닐라처럼 인스턴스화한 함수: 실행하면 그 출처·인자로 서버가 함수를 돌린다.</li>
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

    static void run(ResourceLocation id, CompoundTag args, CommandSourceStack source) {
        CompatInternals.get().runFunction(id.toString(), args == null ? null : args.furnace(), where(source),
                NmsServerFields.stackPermissionLevel(source), source.furnaceSilentOverride());
    }

    /** 서버 함수 하나(이름만 든다 — 내용은 서버가 들고 있다). */
    public record Function(ResourceLocation id) implements CommandFunction<CommandSourceStack> {

        /** 바닐라 instantiate: 인자를 묶은 실행 가능한 함수. 실행하면 서버가 같은 인자로 인스턴스화해 돌린다(인자가 모자라면 바닐라처럼 조용히 안 돈다). */
        @Override
        public InstantiatedFunction<CommandSourceStack> instantiate(CompoundTag arguments, CommandDispatcher<CommandSourceStack> dispatcher) {
            CompoundTag args = arguments == null ? null : arguments.copy();
            List<UnboundEntryAction<CommandSourceStack>> entries = List.of(new RunOnServer(id, args));
            return new Instantiated(id, entries);
        }
    }

    record Instantiated(ResourceLocation id, List<UnboundEntryAction<CommandSourceStack>> entries) implements InstantiatedFunction<CommandSourceStack> {}

    record RunOnServer(ResourceLocation id, CompoundTag args) implements UnboundEntryAction<CommandSourceStack> {
        @Override
        public void execute(CommandSourceStack source, ExecutionContext<CommandSourceStack> context, Frame frame) { run(id, args, source); }
    }

    /** 서버 함수 라이브러리를 비추는 {@code ServerFunctionLibrary}. */
    public static final class Library extends ServerFunctionLibrary {

        Library() { super(2, null); }

        private static Internals in() { return CompatInternals.get(); }

        @Override
        public Optional<CommandFunction<CommandSourceStack>> getFunction(ResourceLocation id) {
            return in().functionNames().contains(id.toString()) ? Optional.of(new Function(id)) : Optional.empty();
        }

        @Override
        public Map<ResourceLocation, CommandFunction<CommandSourceStack>> getFunctions() {
            Map<ResourceLocation, CommandFunction<CommandSourceStack>> out = new LinkedHashMap<>();
            for (String n : in().functionNames()) {
                ResourceLocation id = ResourceLocation.parse(n);
                out.put(id, new Function(id));
            }
            return java.util.Collections.unmodifiableMap(out);
        }

        @Override
        public Collection<CommandFunction<CommandSourceStack>> getTag(ResourceLocation id) {
            List<CommandFunction<CommandSourceStack>> out = new ArrayList<>();
            for (String n : in().functionTag(id.toString())) out.add(new Function(ResourceLocation.parse(n)));
            return out;
        }

        @Override
        public Iterable<ResourceLocation> getAvailableTags() {
            List<ResourceLocation> out = new ArrayList<>();
            for (String n : in().functionTagNames()) out.add(ResourceLocation.parse(n));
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
         * 바닐라 execute: 인자 없이 인스턴스화해 실행 — 서버 관리자로(같은 명령 큐·같은 함수 이벤트). 함수 본문은 서버가 들고 있으므로
         * 플러그인이 따로 만든 함수 객체도 그 이름의 서버 함수로 돈다. 서버가 모르는 이름이면 Paper 가 실행 실패를 남기듯 경고만 남긴다.
         */
        @Override
        public void execute(CommandFunction<CommandSourceStack> function, CommandSourceStack source) {
            if (!CompatInternals.get().runFunction(function.id().toString(), null, where(source),
                    NmsServerFields.stackPermissionLevel(source), source.furnaceSilentOverride())) {
                LOG.warn("Failed to execute function {}", function.id());
            }
        }
    }
}
