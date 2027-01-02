// 주고받는 값들(바닐라 PlayerDto·Message·UserBanDto·IpBanDto·OperatorDto·KickDto·SystemMessage·TypedRule). 필드 순서가 응답 JSON 순서다.
package org.domi.furnace.server.management;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.IpBanListEntry;
import org.domi.furnace.server.players.ServerOpListEntry;
import org.domi.furnace.server.players.UserBanListEntry;

final class Dtos {

    private Dtos() {}

    @VanillaPort("net.minecraft.server.jsonrpc.api.PlayerDto")
    record Player(Optional<UUID> id, Optional<String> name) {
        static Player decode(JsonElement e) {
            var f = new Params.Fields(e);
            var id = f.optional("id", Params::uuid);
            var name = f.optional("name", Params::string);
            f.check();
            return new Player(id, name);
        }

        static Player of(GameProfile p) { return new Player(Optional.of(p.id()), Optional.of(p.name())); }

        JsonObject json() {
            JsonObject o = new JsonObject();
            id.ifPresent(v -> o.addProperty("id", v.toString()));
            name.ifPresent(v -> o.addProperty("name", v));
            return o;
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.Message")
    record Message(Optional<String> literal, Optional<String> translatable, Optional<List<String>> translatableParams) {
        static Message decode(JsonElement e) {
            var f = new Params.Fields(e);
            var literal = f.optional("literal", Params::string);
            var translatable = f.optional("translatable", Params::string);
            var params = f.lenient("translatableParams", Params.list(Params::string));
            f.check();
            return new Message(literal, translatable, params);
        }

        Optional<Text> text() {
            if (translatable.isPresent()) {
                return Optional.of(Text.translatable(translatable.get(), translatableParams.map(List::toArray).orElse(new Object[0])));
            }
            return literal.map(Text::text);
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.BanlistService$UserBanDto")
    record UserBan(Player player, Optional<String> reason, Optional<String> source, Optional<Instant> expires) {
        static UserBan decode(JsonElement e) {
            var f = new Params.Fields(e);
            var player = f.required("player", Player::decode);
            var reason = f.optional("reason", Params::string);
            var source = f.optional("source", Params::string);
            var expires = f.optional("expires", Params::instant);
            f.check();
            return new UserBan(player, reason, source, expires);
        }

        static UserBan of(UserBanListEntry e) {
            return new UserBan(Player.of(e.getUser()), Optional.ofNullable(e.getReason()), Optional.of(e.getSource()),
                    Optional.ofNullable(e.getExpires()).map(java.util.Date::toInstant));
        }

        JsonObject json() {
            JsonObject o = new JsonObject();
            o.add("player", player.json());
            banFields(o, reason, source, expires);
            return o;
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.IpBanlistService$IpBanDto")
    record IpBan(String ip, Optional<String> reason, Optional<String> source, Optional<Instant> expires) {
        static IpBan decode(JsonElement e) {
            var f = new Params.Fields(e);
            var ip = f.required("ip", Params::string);
            var reason = f.optional("reason", Params::string);
            var source = f.optional("source", Params::string);
            var expires = f.optional("expires", Params::instant);
            f.check();
            return new IpBan(ip, reason, source, expires);
        }

        static IpBan of(IpBanListEntry e) {
            return new IpBan(e.getUser(), Optional.ofNullable(e.getReason()), Optional.of(e.getSource()),
                    Optional.ofNullable(e.getExpires()).map(java.util.Date::toInstant));
        }

        JsonObject json() {
            JsonObject o = new JsonObject();
            o.addProperty("ip", ip);
            banFields(o, reason, source, expires);
            return o;
        }
    }

    private static void banFields(JsonObject o, Optional<String> reason, Optional<String> source, Optional<Instant> expires) {
        reason.ifPresent(v -> o.addProperty("reason", v));
        source.ifPresent(v -> o.addProperty("source", v));
        expires.ifPresent(v -> o.addProperty("expires", DateTimeFormatter.ISO_INSTANT.format(v)));
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.IpBanlistService$IncomingIpBanDto")
    record IncomingIpBan(Optional<Player> player, Optional<String> ip, Optional<String> reason, Optional<String> source,
                         Optional<Instant> expires) {
        static IncomingIpBan decode(JsonElement e) {
            var f = new Params.Fields(e);
            var player = f.optional("player", Player::decode);
            var ip = f.optional("ip", Params::string);
            var reason = f.optional("reason", Params::string);
            var source = f.optional("source", Params::string);
            var expires = f.optional("expires", Params::instant);
            f.check();
            return new IncomingIpBan(player, ip, reason, source, expires);
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.OperatorService$OperatorDto")
    record Operator(Player player, Optional<Integer> permissionLevel, Optional<Boolean> bypassesPlayerLimit) {
        static Operator decode(JsonElement e) {
            var f = new Params.Fields(e);
            var player = f.required("player", Player::decode);
            var level = f.optional("permissionLevel", Params::integer);
            var bypass = f.optional("bypassesPlayerLimit", Params::bool);
            f.check();
            return new Operator(player, level, bypass);
        }

        static Operator of(ServerOpListEntry e) {
            return new Operator(Player.of(e.getUser()), Optional.of(e.getLevel()), Optional.of(e.getBypassesPlayerLimit()));
        }

        JsonObject json() {
            JsonObject o = new JsonObject();
            o.add("player", player.json());
            permissionLevel.ifPresent(v -> o.addProperty("permissionLevel", v));
            bypassesPlayerLimit.ifPresent(v -> o.addProperty("bypassesPlayerLimit", v));
            return o;
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.PlayerService$KickDto")
    record Kick(Player player, Optional<Message> message) {
        static Kick decode(JsonElement e) {
            var f = new Params.Fields(e);
            var player = f.required("player", Player::decode);
            var message = f.optional("message", Message::decode);
            f.check();
            return new Kick(player, message);
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.ServerStateService$SystemMessage")
    record SystemMessage(Message message, boolean overlay, Optional<List<Player>> receivingPlayers) {
        static SystemMessage decode(JsonElement e) {
            var f = new Params.Fields(e);
            var message = f.required("message", Message::decode);
            var overlay = f.required("overlay", Params::bool);
            var receiving = f.lenient("receivingPlayers", Params.list(Player::decode));
            f.check();
            return new SystemMessage(message, overlay, receiving);
        }
    }

    /** 게임 규칙 하나 — type 은 "integer" 또는 "boolean". */
    @VanillaPort("net.minecraft.server.jsonrpc.methods.GameRulesService$TypedRule")
    record Rule(String key, String value, String type) {
        JsonObject json() {
            JsonObject o = new JsonObject();
            o.addProperty("key", key);
            o.addProperty("value", value);
            o.addProperty("type", type);
            return o;
        }
    }

    @VanillaPort("net.minecraft.server.jsonrpc.methods.GameRulesService$UntypedRule")
    record UntypedRule(String key, String value) {
        static UntypedRule decode(JsonElement e) {
            var f = new Params.Fields(e);
            var key = f.required("key", Params::string);
            var value = f.required("value", Params::string);
            f.check();
            return new UntypedRule(key, value);
        }
    }

    static <T> JsonArray array(Iterable<T> values, java.util.function.Function<T, JsonElement> encode) {
        JsonArray a = new JsonArray();
        for (T v : values) a.add(encode.apply(v));
        return a;
    }
}
