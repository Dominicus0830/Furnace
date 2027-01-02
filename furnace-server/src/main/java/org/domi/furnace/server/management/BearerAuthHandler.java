// 웹소켓 손잡기 전에 "Authorization: Bearer <비밀 값>" 을 검사한다(바닐라 AuthenticationHandler). 틀리면 401 을 답하고 끊는다.
package org.domi.furnace.server.management;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.util.AttributeKey;
import io.netty.util.ReferenceCountUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.jsonrpc.security.AuthenticationHandler")
@ChannelHandler.Sharable
final class BearerAuthHandler extends ChannelDuplexHandler {

    private static final Logger log = LoggerFactory.getLogger(BearerAuthHandler.class);
    private static final AttributeKey<Boolean> AUTHENTICATED = AttributeKey.valueOf("furnace:management_authenticated");
    private static final String BEARER = "Bearer ";

    private final byte[] secret;

    BearerAuthHandler(String secret) { this.secret = secret.getBytes(StandardCharsets.UTF_8); }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof HttpRequest request) {
            if (!authorized(request.headers().get(HttpHeaderNames.AUTHORIZATION))) {
                log.debug("Authentication rejected for connection from {}", ctx.channel().remoteAddress());
                ctx.channel().attr(AUTHENTICATED).set(false);
                ReferenceCountUtil.release(msg);
                reject(ctx);
                return;
            }
            ctx.channel().attr(AUTHENTICATED).set(true);
        } else if (!Boolean.TRUE.equals(ctx.channel().attr(AUTHENTICATED).get())) {
            ReferenceCountUtil.release(msg);
            ctx.channel().close();
            return;
        }
        super.channelRead(ctx, msg);
    }

    private boolean authorized(String header) {
        if (header == null || header.isBlank() || !header.startsWith(BEARER)) return false;
        // 길이가 같으면 앞에서 틀리든 뒤에서 틀리든 같은 시간이 걸리는 비교
        return MessageDigest.isEqual(header.substring(BEARER.length()).trim().getBytes(StandardCharsets.UTF_8), secret);
    }

    private static void reject(ChannelHandlerContext ctx) {
        byte[] body = "{\"error\":\"Unauthorized\",\"message\":\"Invalid or missing API key\"}".getBytes(StandardCharsets.UTF_8);
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, HttpResponseStatus.UNAUTHORIZED,
                Unpooled.wrappedBuffer(body));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json");
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, body.length);
        response.headers().set(HttpHeaderNames.CONNECTION, "close");
        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }
}
