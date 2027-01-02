// 바닐라 JsonRPCErrors·JsonRPCUtils 와 JSON-RPC 처리 예외들. 응답 객체의 키 순서(jsonrpc, id, error{code, message, data})까지 같다.
package org.domi.furnace.server.management;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.jsonrpc.JsonRPCErrors")
enum RpcError {
    PARSE_ERROR(-32700, "Parse error"),
    INVALID_REQUEST(-32600, "Invalid Request"),
    METHOD_NOT_FOUND(-32601, "Method not found"),
    INVALID_PARAMS(-32602, "Invalid params"),
    INTERNAL_ERROR(-32603, "Internal error");

    private final int code;
    private final String message;

    RpcError(int code, String message) {
        this.code = code;
        this.message = message;
    }

    JsonObject create(JsonElement id, String data) {
        JsonObject o = envelope(id);
        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message);
        if (data != null && !data.isBlank()) error.addProperty("data", data);
        o.add("error", error);
        return o;
    }

    JsonObject createWithoutData(JsonElement id) { return create(id, null); }

    JsonObject createWithUnknownId(String data) { return create(JsonNull.INSTANCE, data); }

    /** 응답·알림의 앞부분. */
    static JsonObject envelope(JsonElement id) {
        JsonObject o = new JsonObject();
        o.addProperty("jsonrpc", "2.0");
        o.add("id", id == null ? JsonNull.INSTANCE : id);
        return o;
    }

    /** 요청 처리 중 던지는 예외 — 종류가 응답의 오류 코드가 된다. */
    static final class Failure extends RuntimeException {
        final RpcError error;

        Failure(RpcError error, String data) {
            super(data, null, false, false);
            this.error = error;
        }
    }

    static Failure invalidParams(String data) { return new Failure(INVALID_PARAMS, data); }
}
