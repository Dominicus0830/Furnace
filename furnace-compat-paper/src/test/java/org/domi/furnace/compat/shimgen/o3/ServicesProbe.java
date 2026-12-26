package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.Agent;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.InsecurePublicKeyException;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ProfileNotFoundException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * MinecraftServer.services(세션 서비스·공개키·프로필 저장소, 2026-12-18) — 전체 껍데기 로더에서({@link ServicesShellTest}). 세션·서비스 서버는
 * 이 탐침이 띄운 로컬 HTTP 서버로 바꾸고(시스템 속성), 프로필 속성 키는 시험 키로 넣는다.
 */
public final class ServicesProbe {
    private ServicesProbe() {}

    static final UUID ID = UUID.fromString("1b2c3d4e-0000-4000-8000-00000000abcd");
    static final String HEX = ID.toString().replace("-", "");

    public static List<String> run() throws Throwable {
        List<String> out = new ArrayList<>();
        List<String> seen = new CopyOnWriteArrayList<>();
        var keys = KeyPairGenerator.getInstance("RSA");
        keys.initialize(2048);
        var pair = keys.generateKeyPair();
        String textures = b64("{\"timestamp\":1,\"profileId\":\"" + HEX + "\",\"profileName\":\"Skinny\",\"textures\":{\"SKIN\":{\"url\":"
                + "\"http://textures.minecraft.net/texture/abc123\",\"metadata\":{\"model\":\"slim\"}}}}");
        Signature signer = Signature.getInstance("SHA1withRSA");
        signer.initSign(pair.getPrivate());
        signer.update(textures.getBytes());
        String sig = Base64.getEncoder().encodeToString(signer.sign());

        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath(), q = String.valueOf(ex.getRequestURI().getQuery());
            seen.add(ex.getRequestMethod() + " " + path + (q.equals("null") ? "" : "?" + q));
            if (path.equals("/session/minecraft/profile/" + HEX)) {
                boolean unsigned = q.contains("unsigned=true");
                reply(ex, 200, "{\"id\":\"" + HEX + "\",\"name\":\"Skinny\",\"properties\":[{\"name\":\"textures\",\"value\":\"" + textures + "\""
                        + (unsigned ? "" : ",\"signature\":\"" + sig + "\"") + "}]}");
            } else if (path.equals("/session/minecraft/join")) {
                String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                if (body.contains("\"accessToken\":\"good\"") && body.contains("\"selectedProfile\":\"" + HEX + "\"")) reply(ex, 204, null);
                else reply(ex, 403, "{\"error\":\"ForbiddenOperationException\",\"errorMessage\":\"Invalid token.\"}");
            } else if (path.equals("/session/minecraft/hasJoined") && q.contains("username=Skinny") && q.contains("serverId=abc")) {
                reply(ex, 200, "{\"id\":\"" + HEX + "\",\"name\":\"Skinny\",\"properties\":[]}");
            } else if (path.equals("/minecraft/profile/lookup/name/Skinny")) {
                reply(ex, 200, "{\"id\":\"" + HEX + "\",\"name\":\"Skinny\"}");
            } else {
                reply(ex, path.startsWith("/session/minecraft/hasJoined") ? 204 : 404, null);
            }
        });
        http.start();
        String host = "http://127.0.0.1:" + http.getAddress().getPort();
        System.setProperty("minecraft.api.session.host", host);
        System.setProperty("minecraft.api.services.host", host);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.internals().servicesKeys().setPropertyKeys(List.of(pair.getPublic()));
            server.tick(2);
            MinecraftServer ms = MinecraftServer.getServer();
            var session = (MinecraftSessionService) call(ms, "getSessionService", MinecraftSessionService.class);
            if (session != call(ms, "getSessionService", MinecraftSessionService.class)) out.add("one session service per server");

            GameProfile signed = session.fillProfileProperties(new GameProfile(ID, "Asked"), true);
            check(out, "filled name", "Skinny", signed.getName());
            check(out, "fill asks signed", true, seen.contains("GET /session/minecraft/profile/" + HEX + "?unsigned=false"));
            GameProfile unsigned = session.fillProfileProperties(new GameProfile(ID, "Asked"), false);
            check(out, "fill(false) asks unsigned", true, seen.contains("GET /session/minecraft/profile/" + HEX + "?unsigned=true"));
            check(out, "unsigned textures have no signature", false, textures(unsigned).hasSignature());

            Property packed = textures(signed);
            MinecraftProfileTexture skin = session.getTextures(signed, true).get(MinecraftProfileTexture.Type.SKIN);
            check(out, "skin url", "http://textures.minecraft.net/texture/abc123", skin == null ? null : skin.getUrl());
            check(out, "skin model", "slim", skin == null ? null : skin.getMetadata("model"));
            check(out, "skin hash", "abc123", skin == null ? null : skin.getHash());
            check(out, "secure value", textures, session.getSecurePropertyValue(packed));
            check(out, "tampered", "InvalidException", thrown(() -> session.getSecurePropertyValue(new Property("textures", b64("{}"), packed.getSignature()))));
            check(out, "missing", "MissingException", thrown(() -> session.getSecurePropertyValue(new Property("textures", textures))));
            String blocked = b64("{\"textures\":{\"SKIN\":{\"url\":\"http://evil.example.com/a.png\"}}}");
            check(out, "blocked domain", Map.of(), session.getTextures(bare(blocked), false));
            check(out, "bad payload", Map.of(), session.getTextures(bare("%%%"), false));
            check(out, "no textures", Map.of(), session.getTextures(new GameProfile(ID, "Bare"), false));

            session.joinServer(new GameProfile(ID, "Skinny"), "good", "srv");
            String refused = null;
            try {
                session.joinServer(new GameProfile(ID, "Skinny"), "bad", "srv");
            } catch (AuthenticationException e) {
                refused = e.getMessage();
            }
            check(out, "join refused", "Invalid token.", refused);
            GameProfile joined = session.hasJoinedServer(new GameProfile(null, "Skinny"), "abc", null);
            check(out, "hasJoined", ID, joined == null ? null : joined.getId());
            check(out, "not joined", null, session.hasJoinedServer(new GameProfile(null, "Skinny"), "zzz", null));

            var repo = (GameProfileRepository) call(ms, "getProfileRepository", GameProfileRepository.class);
            List<String> found = new ArrayList<>();
            repo.findProfilesByNames(new String[] {"Skinny", "Ghost", ""}, Agent.MINECRAFT, new ProfileLookupCallback() {
                @Override public void onProfileLookupSucceeded(GameProfile profile) { found.add("ok " + profile.getName() + " " + profile.getId()); }

                @Override public void onProfileLookupFailed(GameProfile profile, Exception e) { found.add("fail " + profile.getName() + " " + (e instanceof ProfileNotFoundException)); }
            });
            check(out, "repository", List.of("ok Skinny " + ID, "fail Ghost true"), found);
            // 바닐라 SignatureValidator.from: 프로필 키가 없으면 null, 있으면 검증기
            Class<?> sv = Class.forName("net.minecraft.util.SignatureValidator", false, ms.getClass().getClassLoader());
            if (call(ms, "getProfileKeySignatureValidator", sv) != null) out.add("profile key validator without keys");
            server.internals().servicesKeys().setProfileKeys(List.of(pair.getPublic()));
            if (call(ms, "getProfileKeySignatureValidator", sv) == null) out.add("profile key validator");
        } finally {
            server.close();
            http.stop(0);
            System.clearProperty("minecraft.api.session.host");
            System.clearProperty("minecraft.api.services.host");
        }
        return out;
    }

    private static Object call(MinecraftServer s, String name, Class<?> ret) throws Throwable {
        return MethodHandles.publicLookup().findVirtual(s.getClass(), name, MethodType.methodType(ret)).bindTo(s).invoke();
    }

    private static Property textures(GameProfile p) { return p.getProperties().get("textures").iterator().next(); }

    private static GameProfile bare(String value) {
        GameProfile p = new GameProfile(ID, "Bare");
        p.getProperties().put("textures", new Property("textures", value));
        return p;
    }

    private interface Call { void run() throws Exception; }

    private static String thrown(Call c) {
        try {
            c.run();
            return "none";
        } catch (InsecurePublicKeyException e) {
            return e.getClass().getSimpleName();
        } catch (Exception e) {
            return e.toString();
        }
    }

    private static String b64(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    private static void reply(HttpExchange ex, int code, String body) throws java.io.IOException {
        byte[] b = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length == 0 ? -1 : b.length);
        if (b.length > 0) ex.getResponseBody().write(b);
        ex.close();
    }

    private static void check(List<String> out, String what, Object want, Object got) {
        if (!Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }
}
