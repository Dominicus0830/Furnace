// rpc.discover 가 내보내는 OpenRPC 스키마(바닐라 api.Schema). properties·components 의 키 순서는 바닐라처럼 HashMap 순회 순서다.
package org.domi.furnace.server.management;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.jsonrpc.api.Schema", "net.minecraft.server.jsonrpc.api.SchemaComponent",
        "net.minecraft.server.jsonrpc.api.ReferenceUtil"})
record Schema(String ref, String type, Schema items, Map<String, Schema> properties, List<String> enumValues) {

    static final Schema BOOL = ofType("boolean");
    static final Schema INT = ofType("integer");
    static final Schema STRING = ofType("string");

    /** 이름이 붙은 스키마(components.schemas). */
    private static final Map<String, Schema> COMPONENTS = new HashMap<>();

    static final Schema DIFFICULTY = component("difficulty", ofEnum(List.of("peaceful", "easy", "normal", "hard")));
    static final Schema GAME_TYPE = component("game_type", ofEnum(List.of("survival", "creative", "adventure", "spectator")));
    static final Schema PLAYER = component("player", record("id", STRING, "name", STRING));
    static final Schema VERSION = component("version", record("name", STRING, "protocol", INT));
    static final Schema SERVER_STATE = component("server_state",
            record("started", BOOL, "players", PLAYER.array(), "version", VERSION));
    static final Schema TYPED_GAME_RULE = component("typed_game_rule",
            record("key", STRING, "value", STRING, "type", ofEnum(List.of("integer", "boolean"))));
    static final Schema UNTYPED_GAME_RULE = component("untyped_game_rule", record("key", STRING, "value", STRING));
    static final Schema MESSAGE = component("message",
            record("literal", STRING, "translatable", STRING, "translatableParams", STRING.array()));
    static final Schema SYSTEM_MESSAGE = component("system_message",
            record("message", MESSAGE, "overlay", BOOL, "receivingPlayers", PLAYER.array()));
    static final Schema KICK_PLAYER = component("kick_player", record("message", MESSAGE, "player", PLAYER));
    static final Schema OPERATOR = component("operator",
            record("player", PLAYER, "bypassesPlayerLimit", BOOL, "permissionLevel", INT));
    static final Schema INCOMING_IP_BAN = component("incoming_ip_ban",
            record("player", PLAYER, "ip", STRING, "reason", STRING, "source", STRING, "expires", STRING));
    static final Schema IP_BAN = component("ip_ban", record("ip", STRING, "reason", STRING, "source", STRING, "expires", STRING));
    static final Schema USER_BAN = component("user_ban",
            record("player", PLAYER, "reason", STRING, "source", STRING, "expires", STRING));

    /** 스키마를 components 에 올리고, 그것을 가리키는 참조를 돌려준다. */
    private static Schema component(String name, Schema schema) {
        COMPONENTS.put(name, schema);
        return new Schema("#/components/schemas/" + name, null, null, null, null);
    }

    private static Schema ofType(String type) { return new Schema(null, type, null, null, null); }

    private static Schema ofEnum(List<String> values) { return new Schema(null, "string", null, null, values); }

    private static Schema record(Object... fields) {
        Map<String, Schema> properties = new HashMap<>();
        for (int i = 0; i < fields.length; i += 2) properties.put((String) fields[i], (Schema) fields[i + 1]);
        return new Schema(null, "object", null, properties, null);
    }

    Schema array() { return new Schema(null, "array", this, null, null); }

    JsonObject json() {
        JsonObject o = new JsonObject();
        if (ref != null) o.addProperty("$ref", ref);
        if (type != null) o.addProperty("type", type);
        if (items != null) o.add("items", items.json());
        if (properties != null) {
            JsonObject p = new JsonObject();
            properties.forEach((k, v) -> p.add(k, v.json()));
            o.add("properties", p);
        }
        if (enumValues != null) {
            JsonArray a = new JsonArray();
            enumValues.forEach(a::add);
            o.add("enum", a);
        }
        return o;
    }

    static JsonObject components() {
        JsonObject schemas = new JsonObject();
        COMPONENTS.forEach((k, v) -> schemas.add(k, v.json()));
        JsonObject o = new JsonObject();
        o.add("schemas", schemas);
        return o;
    }
}
