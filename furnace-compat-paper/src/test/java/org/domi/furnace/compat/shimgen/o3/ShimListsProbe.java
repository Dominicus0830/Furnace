package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.time.Instant;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 관리자·차단·허용 목록 정답기의 shim 쪽(껍데기 로더 안). Paper {@code PlayerList} 몸통으로 목록을 바꾸고 서버 목록(로그인 검사·Bukkit 이 보는 것)을,
 * 서버 쪽으로 바꾸고 Paper 몸통이 보는 값을 줄로 낸다. 껍데기 메서드는 컴파일 틀에 없어서 MethodHandles 로 부른다.
 */
public final class ShimListsProbe {
    static FurnaceTestServer server;

    static final UUID ALICE = new UUID(0, 1), BOB = new UUID(0, 2), DAVE = new UUID(0, 4);

    private ShimListsProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    private static Object call(Object target, String name, Class<?> ret, Class<?>[] params, Object... args) throws Throwable {
        return MethodHandles.publicLookup().findVirtual(target.getClass(), name, MethodType.methodType(ret, params)).bindTo(target).invokeWithArguments(args);
    }

    private static Class<?> cls(String simple) throws ClassNotFoundException {
        return Class.forName("net.minecraft.server.players." + simple, false, ShimListsProbe.class.getClassLoader());
    }

    private static String furnace(String list, UUID id) { return Internals.get().storedUserEntry(list, id.toString()); }

    /** 줄마다 "단계: 값". */
    public static String run() throws Throwable {
        Object pl = MinecraftServer.getServer().getPlayerList();
        GameProfile alice = new GameProfile(ALICE, "Alice"), bob = new GameProfile(BOB, "Bob"), dave = new GameProfile(DAVE, "Dave");
        Class<?>[] prof = {GameProfile.class};
        StringBuilder out = new StringBuilder();

        // 1) Paper op → 서버 ops 목록·Bukkit
        call(pl, "op", void.class, prof, alice);
        out.append("op server: ").append(furnace("ops", ALICE)).append('\n');
        out.append("op bukkit: ").append(Bukkit.getOperators().stream().anyMatch(p -> p.getUniqueId().equals(ALICE))).append('\n');
        out.append("op paper isOp: ").append(call(pl, "isOp", boolean.class, prof, alice)).append('\n');
        Object ops = call(pl, "getOps", Class.forName("net.minecraft.server.players.ServerOpList", false, pl.getClass().getClassLoader()), new Class<?>[0]);
        Object opEntry = call(ops, "get", cls("StoredUserEntry"), new Class<?>[] {Object.class}, alice);
        out.append("op paper level: ").append(call(opEntry, "getLevel", int.class, new Class<?>[0])).append('\n');
        call(pl, "deop", void.class, prof, alice);
        out.append("deop server: ").append(furnace("ops", ALICE)).append('\n');

        // 2) 서버 쪽 밴 → Paper 밴 목록
        Furnace.server().access().addPlayerBan(BOB, "Bob", "griefing", null, "Console", Instant.parse("2026-01-02T03:04:05Z"));
        Object bans = call(pl, "getBans", Class.forName("net.minecraft.server.players.UserBanList", false, pl.getClass().getClassLoader()), new Class<?>[0]);
        out.append("ban paper isBanned: ").append(call(bans, "isBanned", boolean.class, prof, bob)).append('\n');
        Object ban = call(bans, "get", cls("StoredUserEntry"), new Class<?>[] {Object.class}, bob);
        out.append("ban paper reason/source: ").append(call(ban, "getReason", String.class, new Class<?>[0])).append('/')
                .append(call(ban, "getSource", String.class, new Class<?>[0])).append('\n');

        // 3) Paper IP 밴 → 서버
        Object ipBans = call(pl, "getIpBans", Class.forName("net.minecraft.server.players.IpBanList", false, pl.getClass().getClassLoader()), new Class<?>[0]);
        Class<?> ipEntry = Class.forName("net.minecraft.server.players.IpBanListEntry", true, pl.getClass().getClassLoader());
        call(ipBans, "add", void.class, new Class<?>[] {Class.forName("net.minecraft.server.players.StoredUserEntry", false, ipEntry.getClassLoader())},
                ipEntry.getConstructor(String.class).newInstance("10.1.2.3"));
        out.append("ipban server: ").append(Furnace.server().access().isIpBanned("10.1.2.3")).append('\n');
        out.append("ipban paper names: ").append(String.join(",", (String[]) call(ipBans, "getUserList", String[].class, new Class<?>[0]))).append('\n');

        // 4) 파일을 손으로 고친 뒤 Paper 다시 읽기 → 서버 허용 목록
        Files.writeString(server.directory().resolve("whitelist.json"), "[\n  {\n    \"uuid\": \"" + DAVE + "\",\n    \"name\": \"Dave\"\n  }\n]");
        call(pl, "reloadWhiteList", void.class, new Class<?>[0]);
        out.append("reload server: ").append(furnace("whitelist", DAVE)).append('\n');
        out.append("reload paper isWhiteListed: ").append(call(call(pl, "getWhiteList",
                Class.forName("net.minecraft.server.players.UserWhiteList", false, pl.getClass().getClassLoader()), new Class<?>[0]),
                "isWhiteListed", boolean.class, prof, dave)).append('\n');
        out.append("reload file: ").append(Files.readString(server.directory().resolve("whitelist.json")).replaceAll("\\s+", "")).append('\n');
        return out.toString();
    }
}
