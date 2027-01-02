// 받는 요청과 보내는 알림의 목록(바닐라 IncomingRpcMethods·OutgoingRpcMethods)과 rpc.discover. 등록 순서가 discover 의 순서다.
package org.domi.furnace.server.management;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.jsonrpc.IncomingRpcMethods", "net.minecraft.server.jsonrpc.IncomingRpcMethod",
        "net.minecraft.server.jsonrpc.OutgoingRpcMethods", "net.minecraft.server.jsonrpc.OutgoingRpcMethod",
        "net.minecraft.server.jsonrpc.methods.DiscoveryService", "net.minecraft.server.jsonrpc.api.MethodInfo",
        "net.minecraft.server.jsonrpc.api.ParamInfo", "net.minecraft.server.jsonrpc.api.ResultInfo"})
final class RpcMethods {

    record Named(String name, Schema schema) {}

    /**
     * 받는 요청 하나. param 이 없으면 call 은 params 를 null 로 받는다. 네트워크 스레드에서 불리며, 서버 상태는 call 안에서 게임 스레드로 넘겨 만진다.
     */
    record Incoming(String description, Named param, Named result, boolean discoverable,
                    BiFunction<Integer, JsonElement, JsonElement> call) {

        /** 바닐라 IncomingRpcMethod.apply: 인자 모양을 검사하고 부른다. */
        JsonElement apply(int client, JsonElement params) {
            if (param == null) {
                if (params != null && !(params.isJsonArray() && params.getAsJsonArray().isEmpty())) {
                    throw RpcError.invalidParams("Expected no params, or an empty array");
                }
                return call.apply(client, null);
            }
            JsonElement value;
            if (params != null && params.isJsonObject()) {
                value = params.getAsJsonObject().get(param.name());
                if (value == null) {
                    throw RpcError.invalidParams("Params passed by-name, but expected param [" + param.name() + "] does not exist");
                }
            } else if (params != null && params.isJsonArray()) {
                JsonArray array = params.getAsJsonArray();
                if (array.size() != 1) throw RpcError.invalidParams("Expected exactly one element in the params array");
                value = array.get(0);
            } else {
                throw RpcError.invalidParams("Expected params as array or named");
            }
            try {
                return call.apply(client, value);
            } catch (Params.Bad bad) {
                throw RpcError.invalidParams(bad.getMessage());
            }
        }
    }

    record Outgoing(String description, Named param) {}

    private final Map<String, Incoming> incoming = new LinkedHashMap<>();
    private final Map<String, Outgoing> outgoing = new LinkedHashMap<>();

    Incoming incoming(String method) { return incoming.get(method); }

    private void add(String name, Incoming method) { incoming.put("minecraft:" + name, method); }

    private void get(String name, String description, String result, Schema schema, Function<Integer, JsonElement> call) {
        add(name, new Incoming(description, null, new Named(result, schema), true, (client, ignored) -> call.apply(client)));
    }

    private void with(String name, String description, String param, Schema paramSchema, String result, Schema schema,
                      BiFunction<Integer, JsonElement, JsonElement> call) {
        add(name, new Incoming(description, new Named(param, paramSchema), new Named(result, schema), true, call));
    }

    private void notification(String name, String description, String param, Schema schema) {
        outgoing.put(name, new Outgoing(description, param == null ? null : new Named(param, schema)));
    }

    RpcMethods(ManagementApi api) {
        Schema players = Schema.PLAYER.array();
        get("allowlist", "Get the allowlist", "allowlist", players, api::allowlist);
        with("allowlist/set", "Set the allowlist", "players", players, "allowlist", players, api::allowlistSet);
        with("allowlist/add", "Add players to allowlist", "add", players, "allowlist", players, api::allowlistAdd);
        with("allowlist/remove", "Remove players from allowlist", "remove", players, "allowlist", players, api::allowlistRemove);
        get("allowlist/clear", "Clear all players in allowlist", "allowlist", players, api::allowlistClear);

        Schema bans = Schema.USER_BAN.array();
        get("bans", "Get the ban list", "banlist", bans, api::bans);
        with("bans/set", "Set the banlist", "bans", bans, "banlist", bans, api::bansSet);
        with("bans/add", "Add players to ban list", "add", bans, "banlist", bans, api::bansAdd);
        with("bans/remove", "Remove players from ban list", "remove", players, "banlist", bans, api::bansRemove);
        get("bans/clear", "Clear all players in ban list", "banlist", bans, api::bansClear);

        Schema ipBans = Schema.IP_BAN.array();
        get("ip_bans", "Get the ip ban list", "banlist", ipBans, api::ipBans);
        with("ip_bans/set", "Set the ip banlist", "banlist", ipBans, "banlist", ipBans, api::ipBansSet);
        with("ip_bans/add", "Add ip to ban list", "add", Schema.INCOMING_IP_BAN.array(), "banlist", ipBans, api::ipBansAdd);
        with("ip_bans/remove", "Remove ip from ban list", "ip", Schema.STRING.array(), "banlist", ipBans, api::ipBansRemove);
        get("ip_bans/clear", "Clear all ips in ban list", "banlist", ipBans, api::ipBansClear);

        get("players", "Get all connected players", "players", players, api::players);
        with("players/kick", "Kick players", "kick", Schema.KICK_PLAYER.array(), "kicked", players, api::kick);

        Schema ops = Schema.OPERATOR.array();
        get("operators", "Get all oped players", "operators", ops, api::operators);
        with("operators/set", "Set all oped players", "operators", ops, "operators", ops, api::operatorsSet);
        with("operators/add", "Op players", "add", ops, "operators", ops, api::operatorsAdd);
        with("operators/remove", "Deop players", "remove", players, "operators", ops, api::operatorsRemove);
        get("operators/clear", "Deop all players", "operators", ops, api::operatorsClear);

        get("server/status", "Get server status", "status", Schema.SERVER_STATE, api::status);
        with("server/save", "Save server state", "flush", Schema.BOOL, "saving", Schema.BOOL, api::save);
        get("server/stop", "Stop server", "stopping", Schema.BOOL, api::stop);
        with("server/system_message", "Send a system message", "message", Schema.SYSTEM_MESSAGE, "sent", Schema.BOOL, api::systemMessage);

        for (ManagementApi.Setting<?> s : api.settings()) {
            get("serversettings/" + s.name(), s.getDescription(), s.result(), s.schema(), client -> s.read(api));
            with("serversettings/" + s.name() + "/set", s.setDescription(), s.param(), s.schema(), s.result(), s.schema(),
                    (client, value) -> s.write(api, client, value));
        }

        Schema rules = Schema.TYPED_GAME_RULE.array();
        get("gamerules", "Get the available game rule keys and their current values", "gamerules", rules, api::gameRules);
        with("gamerules/update", "Update game rule value", "gamerule", Schema.UNTYPED_GAME_RULE, "gamerule", Schema.TYPED_GAME_RULE,
                api::updateGameRule);

        add("rpc.discover", new Incoming(null, null, new Named("result", Schema.STRING), false, (client, ignored) -> discover()));

        notification("server/started", "Server started", null, null);
        notification("server/stopping", "Server shutting down", null, null);
        notification("server/saving", "Server save started", null, null);
        notification("server/saved", "Server save completed", null, null);
        notification("players/joined", "Player joined", "player", Schema.PLAYER);
        notification("players/left", "Player left", "player", Schema.PLAYER);
        notification("operators/added", "Player was oped", "player", Schema.OPERATOR);
        notification("operators/removed", "Player was deoped", "player", Schema.OPERATOR);
        notification("allowlist/added", "Player was added to allowlist", "player", Schema.PLAYER);
        notification("allowlist/removed", "Player was removed from allowlist", "player", Schema.PLAYER);
        notification("ip_bans/added", "Ip was added to ip ban list", "player", Schema.IP_BAN);
        notification("ip_bans/removed", "Ip was removed from ip ban list", "player", Schema.STRING);
        notification("bans/added", "Player was added to ban list", "player", Schema.USER_BAN);
        notification("bans/removed", "Player was removed from ban list", "player", Schema.PLAYER);
        notification("gamerules/updated", "Gamerule was changed", "gamerule", Schema.TYPED_GAME_RULE);
        notification("server/status", "Server status heartbeat", "status", Schema.SERVER_STATE);
    }

    /** 알림 한 건(바닐라 OutgoingRpcMethod 의 요청 모양, id 없음). */
    JsonObject notificationMessage(String name, JsonElement param) {
        if (!outgoing.containsKey(name)) throw new IllegalArgumentException(name);
        JsonObject o = new JsonObject();
        o.addProperty("jsonrpc", "2.0");
        o.addProperty("method", "minecraft:notification/" + name);
        if (param != null) {
            JsonArray a = new JsonArray();
            a.add(param);
            o.add("params", a);
        }
        return o;
    }

    private JsonObject discover() {
        JsonArray methods = new JsonArray();
        incoming.forEach((name, m) -> {
            if (m.discoverable()) methods.add(method(name, m.description(), m.param(), m.result()));
        });
        outgoing.forEach((name, m) -> methods.add(method("minecraft:notification/" + name, m.description(), m.param(), null)));
        JsonObject info = new JsonObject();
        info.addProperty("title", "Minecraft Server JSON-RPC");
        info.addProperty("version", "1.0.0");
        JsonObject o = new JsonObject();
        o.addProperty("openrpc", "1.3.2");
        o.add("info", info);
        o.add("methods", methods);
        o.add("components", Schema.components());
        return o;
    }

    private static JsonObject method(String name, String description, Named param, Named result) {
        JsonObject o = new JsonObject();
        o.addProperty("name", name);
        o.addProperty("description", description);
        JsonArray params = new JsonArray();
        if (param != null) {
            JsonObject p = named(param);
            p.addProperty("required", true);
            params.add(p);
        }
        o.add("params", params);
        if (result != null) o.add("result", named(result));
        return o;
    }

    private static JsonObject named(Named n) {
        JsonObject o = new JsonObject();
        o.addProperty("name", n.name());
        o.add("schema", n.schema().json());
        return o;
    }

    List<String> incomingNames() { return List.copyOf(incoming.keySet()); }
}
