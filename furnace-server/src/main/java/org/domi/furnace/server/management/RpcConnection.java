// 웹소켓 접속 하나의 JSON-RPC 처리(바닐라 Connection). 이 채널의 네트워크 스레드에서 돈다.
package org.domi.furnace.server.management;

import java.net.SocketAddress;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.jsonrpc.Connection", "net.minecraft.server.jsonrpc.JsonRPCUtils",
        "net.minecraft.server.jsonrpc.methods.ClientInfo"})
final class RpcConnection extends SimpleChannelInboundHandler<JsonElement> {

    private static final Logger log = LoggerFactory.getLogger(RpcConnection.class);

    private final ManagementServer server;
    private final int id;

    RpcConnection(ManagementServer server, int id) {
        this.server = server;
        this.id = id;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        SocketAddress from = ctx.channel().remoteAddress();
        ManagementApi.log(id, "Management connection opened for {}", from);
        super.channelActive(ctx);
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) throws Exception {
        // 알림은 손잡기(인증)를 마친 접속에만 보낸다
        if (event instanceof WebSocketServerProtocolHandler.HandshakeComplete) server.joined(ctx.channel());
        super.userEventTriggered(ctx, event);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        ManagementApi.log(id, "Management connection closed for {}", ctx.channel().remoteAddress());
        server.left(ctx.channel());
        super.channelInactive(ctx);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        if (cause.getCause() instanceof JsonParseException) {   // 해석기가 DecoderException 으로 감싼다
            ctx.channel().writeAndFlush(RpcError.PARSE_ERROR.createWithUnknownId(cause.getMessage()));
            return;
        }
        super.exceptionCaught(ctx, cause);
        ctx.channel().close().awaitUninterruptibly();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, JsonElement message) {
        if (message.isJsonObject()) {
            JsonObject response = handle(message.getAsJsonObject());
            if (response != null) ctx.channel().writeAndFlush(response);
        } else if (message.isJsonArray()) {
            JsonArray responses = new JsonArray();
            for (JsonElement e : message.getAsJsonArray()) {
                JsonObject response = handle(e.getAsJsonObject());   // 객체가 아니면 바닐라처럼 예외 — 접속이 끊긴다
                if (response != null) responses.add(response);
            }
            ctx.channel().writeAndFlush(responses);
        } else {
            ctx.channel().writeAndFlush(RpcError.INVALID_REQUEST.createWithUnknownId(null));
        }
    }

    /** 요청 하나. 답이 없으면 null. */
    private JsonObject handle(JsonObject o) {
        try {
            JsonElement requestId = o.get("id");
            String method = o.has("method") ? asString(o.get("method")) : null;
            JsonElement result = o.get("result");
            JsonElement params = o.get("params");
            JsonObject error = o.has("error") ? o.get("error").getAsJsonObject() : null;
            if (method != null && result == null && error == null) {
                if (requestId != null && !validId(requestId)) {
                    return RpcError.INVALID_REQUEST.createWithUnknownId("Invalid request id - only String, Number and NULL supported");
                }
                return request(requestId, method, params);
            }
            if (method == null && result != null && error == null && requestId != null) {
                // 서버는 요청을 보내지 않으므로(알림만) 모르는 응답이다
                if (requestId.isJsonPrimitive() && requestId.getAsJsonPrimitive().isNumber()) {
                    log.warn("Received response for unknown request (id: {}): {}", requestId.getAsInt(), result);
                } else {
                    log.warn("Received response with non-numeric id: {}", requestId);
                }
                return null;
            }
            if (method == null && result == null && error != null) {
                log.error("Received error (id: {}): {}", requestId, error);
                return null;
            }
            return RpcError.INVALID_REQUEST.createWithoutData(requestId == null ? JsonNull.INSTANCE : requestId);
        } catch (Exception e) {
            log.error("Error while handling rpc request", e);
            return RpcError.INTERNAL_ERROR.createWithUnknownId("Unknown error handling request - check server logs for stack trace");
        }
    }

    private static String asString(JsonElement e) {
        if (e.isJsonPrimitive()) return e.getAsString();
        throw new JsonSyntaxException("Expected method to be a string");
    }

    private static boolean validId(JsonElement e) {
        return e.isJsonNull() || e.isJsonPrimitive() && (e.getAsJsonPrimitive().isNumber() || e.getAsJsonPrimitive().isString());
    }

    private JsonObject request(JsonElement requestId, String name, JsonElement params) {
        boolean hasId = requestId != null;
        try {
            String location = location(name);
            if (location == null) throw new RpcError.Failure(RpcError.INVALID_REQUEST, "Failed to parse method value: " + name);
            RpcMethods.Incoming method = server.methods().incoming(location);
            if (method == null) throw new RpcError.Failure(RpcError.METHOD_NOT_FOUND, "Method not found: " + name);
            JsonElement result = method.apply(id, params);
            if (!hasId) return null;
            JsonObject response = RpcError.envelope(requestId);
            response.add("result", result);
            return response;
        } catch (RpcError.Failure failure) {
            return hasId ? failure.error.create(requestId, failure.getMessage()) : null;
        } catch (Exception e) {
            log.error("Error while dispatching rpc method {}", name, e);
            return hasId ? RpcError.INTERNAL_ERROR.createWithoutData(requestId) : null;
        }
    }

    /** 바닐라 ResourceLocation.tryParse — 이름 공간을 안 적으면 minecraft. 쓸 수 없는 글자가 있으면 null. */
    static String location(String name) {
        int colon = name.indexOf(':');
        String namespace = colon > 0 ? name.substring(0, colon) : "minecraft";
        String path = name.substring(colon + 1);
        if (!namespace.matches("[a-z0-9_.-]*") || !path.matches("[a-z0-9_.\\-/]*")) return null;
        return namespace + ":" + path;
    }
}
