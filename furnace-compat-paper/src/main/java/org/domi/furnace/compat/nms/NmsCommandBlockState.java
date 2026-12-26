package org.domi.furnace.compat.nms;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCommandBlock;
import org.domi.furnace.api.text.Text;

/**
 * 명령 블록 {@code BaseCommandBlock} 보기({@link NmsLinkedCommandBlock}·{@link NmsLinkedCartCommandBlock})의 필드 칸(2026-12-21). 바닐라 필드 일곱 개
 * ({@code command}·{@code name}·{@code lastOutput}·{@code successCount}·{@code trackOutput}·{@code updateLastExecution}·{@code lastExecution})를
 * 읽고 쓰는 길은 하나다 — 월드에 있는 쪽은 서버 BaseCommandBlock({@link OnCommandBlock}, 그 칸 주인 스레드 규칙은 호스트가 지킨다), 월드 밖 수레는 이 객체가 값을
 * 들고(처음은 바닐라 기본값) 쓴 값을 수레에 기록해 넣을 때 서버가 재생한다. 글(이름·마지막 출력)은 서버 글과 NMS {@code Component} 사이를 오간다.
 */
final class NmsCommandBlockState {

    static final String KEY = "BaseCommandBlock#";

    /** 이 보기가 서 있는 곳(명령 블록 블록 엔티티·명령 블록 수레)이 해 주는 일. */
    interface Host {
        /** 월드 밖이라 값을 보기가 든다(수레만 참 — 블록 엔티티는 자기 저장 꼴로 돌아 늘 거짓). */
        boolean detached();

        /** 조작 하나(월드 밖 수레면 쓰기를 기록만, 읽기는 부르지 않는다). */
        Object edit(String what, OnCommandBlock op);
    }

    private final Host host;
    private final ConcurrentHashMap<String, Object> local = new ConcurrentHashMap<>();

    NmsCommandBlockState(Host host) { this.host = host; }

    /** 바닐라 {@code BaseCommandBlock} 필드 초기값. 마지막 출력의 null 은 map 에 못 넣어 따로 센다. */
    private static Object initial(String field) {
        return switch (field) {
            case "command" -> "";
            case "successCount" -> 0;
            case "trackOutput", "updateLastExecution" -> Boolean.TRUE;
            case "lastExecution" -> -1L;
            case "name" -> DEFAULT_NAME;
            default -> null;
        };
    }

    /** 바닐라 {@code DEFAULT_NAME}. */
    static final Text DEFAULT_NAME = Text.text("@");

    private static String field(String key) {
        if (!key.startsWith(KEY)) throw new UnsupportedNmsCall(key, "no such command block field");
        String f = key.substring(KEY.length());
        switch (f) {
            case "command", "name", "lastOutput", "successCount", "trackOutput", "updateLastExecution", "lastExecution" -> { return f; }
            default -> throw new UnsupportedNmsCall(key, "no such command block field");
        }
    }

    /**
     * performCommand(Level) 의 서버 위임: 서버 명령 블록이 명령을 돌리고(주 스레드면 그 자리에서, 아니면 소유 스레드로 넘겨 기다린다)
     * Paper 처럼 이번에 돌았는지를 돌려준다. 월드 밖(서버에 명령 블록이 없다)이면 돌 곳이 없어 false.
     */
    boolean perform() {
        if (host.detached()) return false;
        return Boolean.TRUE.equals(host.edit(KEY + "perform", new OnCommandBlock("perform")));
    }

    Object get(String key) {
        String f = field(key);
        if (host.detached()) return local.containsKey(f) ? fromLocal(f) : toNms(f, initial(f));
        return toNms(f, host.edit(key, new OnCommandBlock(f)));
    }

    void set(String key, Object value) {
        String f = field(key);
        Object server = toServer(f, value);
        if (host.detached()) local.put(f, value == null ? NULL : value);
        host.edit(key, new OnCommandBlock(f, true, server));
    }

    private static final Object NULL = new Object();

    private Object fromLocal(String f) {
        Object v = local.get(f);
        return v == NULL ? null : v;
    }

    private static Object toNms(String field, Object v) {
        return (field.equals("name") || field.equals("lastOutput")) && v instanceof Text t ? Component.fromFurnace(t) : v;
    }

    private static Object toServer(String field, Object v) {
        return (field.equals("name") || field.equals("lastOutput")) && v instanceof Component c ? Component.furnace(c) : v;
    }
}
