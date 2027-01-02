package net.minecraft.server.level;

import java.util.Comparator;

/**
 * 청크 티켓 종류(Mojang 이름 shim, N2b-6). 1.21.5 부터 바닐라 종류에는 이름·값이 없고 만료 틱·저장 여부·쓰임만 있다 — 값 비교기는 Paper(Moonrise)가 붙인 것이다.
 * 티켓을 거는 길은 {@link ServerChunkCache#addTicketWithRadius}·{@link ServerChunkCache#addTicketAtLevel}(Furnace 청크 티켓으로 옮긴다 — {@code NmsTickets}).
 */
class TicketType {

    private static final java.util.concurrent.atomic.AtomicLong ID_GENERATOR = new java.util.concurrent.atomic.AtomicLong();
    public static final long NO_TIMEOUT = 0L;
    public static final TicketType START = register("start", 0L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType DRAGON = register("dragon", 0L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType PLAYER_LOADING = register("player_loading", 0L, false, TicketUse.LOADING);
    public static final TicketType PLAYER_SIMULATION = register("player_simulation", 0L, false, TicketUse.SIMULATION);
    public static final TicketType FORCED = register("forced", 0L, true, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType PORTAL = register("portal", 300L, true, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType ENDER_PEARL = register("ender_pearl", 40L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType UNKNOWN = register("unknown", 1L, false, TicketUse.LOADING);
    public static final TicketType PLUGIN = register("plugin", 0L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType POST_TELEPORT = register("post_teleport", 5L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType PLUGIN_TICKET = register("plugin_ticket", 0L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType FUTURE_AWAIT = register("future_await", 0L, false, TicketUse.LOADING_AND_SIMULATION);
    public static final TicketType CHUNK_LOAD = register("chunk_load", 0L, false, TicketUse.LOADING);
    public static int PLUGIN_TYPE_TIMEOUT = 600;

    static {
        PLUGIN_TICKET.moonrise$setIdentifierComparator(Comparator.comparing(p -> ((org.bukkit.plugin.Plugin) p).getName()));
    }

    private final long id = ID_GENERATOR.getAndIncrement();
    private Comparator<T> identifierComparator;
    private long timeout;
    private final boolean persist;
    private final TicketUse use;

    /** 바닐라는 레지스트리에 이름을 올린다 — 여기서는 {@code NmsTickets} 가 종류 객체를 바로 쓰므로 이름을 두지 않는다. */
    private static TicketType register(String name, long timeout, boolean persist, TicketUse use) { return new TicketType(timeout, persist, use); }

    public TicketType(long timeout, boolean persist, TicketUse use) {
        this.timeout = timeout;
        this.persist = persist;
        this.use = use;
    }

    public final long moonrise$getId() { return id; }

    public final Comparator<T> moonrise$getIdentifierComparator() { return identifierComparator; }

    public final void moonrise$setIdentifierComparator(Comparator<T> comparator) { this.identifierComparator = comparator; }

    public final void moonrise$setTimeout(long to) { this.timeout = to; }

    public boolean persist() { return persist; }

    public TicketUse use() { return use; }

    /** 바닐라 레코드: 세 값이 같으면 같다. */
    @Override
    public boolean equals(Object o) {
        return o == this || o instanceof TicketType t && o.getClass() == getClass() && timeout == t.timeout && persist == t.persist && use == t.use;
    }

    @Override
    public int hashCode() { return java.util.Objects.hash(timeout, persist, use); }

    @Override
    public String toString() { return "TicketType[timeout=" + timeout + ", persist=" + persist + ", use=" + use + "]"; }

    /** Paper: plugin 종류만 설정 값(spigot.yml 이 아니라 static 칸)을 쓴다. */
    public long timeout() { return this == PLUGIN ? PLUGIN_TYPE_TIMEOUT : timeout; }

    public boolean doesLoad() { return use == TicketUse.LOADING || use == TicketUse.LOADING_AND_SIMULATION; }

    public boolean doesSimulate() { return use == TicketUse.SIMULATION || use == TicketUse.LOADING_AND_SIMULATION; }

    public boolean hasTimeout() { return timeout() != 0L; }

    /** 티켓의 쓰임: 읽기만·틱만·둘 다. */
    public enum TicketUse {
        LOADING,
        SIMULATION,
        LOADING_AND_SIMULATION
    }
}
