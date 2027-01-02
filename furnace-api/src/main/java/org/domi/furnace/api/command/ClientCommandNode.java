// 클라이언트로 보낼 명령 트리의 노드(바닐라 ClientboundCommandsPacket 이 싣는 모양 — 이름·종류·실행 가능·리다이렉트·자식·인자 형·후보 제공자).
// 서버가 플레이어 몫으로 걸러 만든 복사본이라 고쳐도 서버 명령 트리는 바뀌지 않는다. 같은 노드를 여러 곳이 가리킬 수 있다(리다이렉트·별칭).
package org.domi.furnace.api.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ClientCommandNode {

    public enum Kind { ROOT, LITERAL, ARGUMENT }

    private final Kind kind;
    private final String name;
    private final List<ClientCommandNode> children = new ArrayList<>();
    private boolean executable;
    private boolean restricted;
    private ClientCommandNode redirect;
    private String suggestionProvider;
    private final Object nativeType;
    private final CommandBuilder.ArgType argType;

    private ClientCommandNode(Kind kind, String name, Object nativeType, CommandBuilder.ArgType argType) {
        this.kind = kind;
        this.name = Objects.requireNonNull(name, "name");
        this.nativeType = nativeType;
        this.argType = argType;
    }

    public static ClientCommandNode root() { return new ClientCommandNode(Kind.ROOT, "", null, null); }

    public static ClientCommandNode literal(String name) { return new ClientCommandNode(Kind.LITERAL, name, null, null); }

    /** 서버가 만든 인자 노드: nativeType 은 서버 인자 형 그대로(플러그인에게는 뜻 없는 손잡이). */
    public static ClientCommandNode nativeArgument(String name, Object nativeType) {
        return new ClientCommandNode(Kind.ARGUMENT, name, Objects.requireNonNull(nativeType, "nativeType"), null);
    }

    /** 플러그인이 더한 인자 노드(기본 인자 형만 보낼 수 있다). */
    public static ClientCommandNode argument(String name, CommandBuilder.ArgType type) {
        return new ClientCommandNode(Kind.ARGUMENT, name, null, Objects.requireNonNull(type, "type"));
    }

    public Kind kind() { return kind; }

    public String name() { return name; }

    /** 바꿀 수 있는 자식 목록(보낼 순서). */
    public List<ClientCommandNode> children() { return children; }

    public boolean executable() { return executable; }

    public void setExecutable(boolean executable) { this.executable = executable; }

    /** 권한이 필요한 노드인가. 클라이언트는 글자를 눌러 이런 명령을 실행할 때 확인 창을 띄운다. */
    public boolean restricted() { return restricted; }

    public void setRestricted(boolean restricted) { this.restricted = restricted; }

    public ClientCommandNode redirect() { return redirect; }

    public void setRedirect(ClientCommandNode redirect) { this.redirect = redirect; }

    /** 서버에 후보를 묻는 인자면 그 제공자 이름(minecraft:ask_server 등), 아니면 null. */
    public String suggestionProvider() { return suggestionProvider; }

    public void setSuggestionProvider(String suggestionProvider) { this.suggestionProvider = suggestionProvider; }

    /** 클라이언트가 서버에 후보를 묻는 노드인가. */
    public boolean askServer() { return "minecraft:ask_server".equals(suggestionProvider); }

    /** 서버 인자 형(서버가 만든 노드만, 아니면 null). */
    public Object nativeType() { return nativeType; }

    /** 플러그인이 정한 인자 형(플러그인이 더한 노드만, 아니면 null). */
    public CommandBuilder.ArgType argType() { return argType; }

    /** 이름이 name 인 자식(없으면 null). */
    public ClientCommandNode child(String name) {
        for (ClientCommandNode c : children) if (c.name.equals(name)) return c;
        return null;
    }

    /** 이름이 name 인 자식을 뺀다(바닐라 removeCommand 와 같다). */
    public boolean removeChild(String name) { return children.removeIf(c -> c.name.equals(name)); }

    @Override
    public String toString() { return kind + ":" + name; }
}
