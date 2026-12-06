package org.bukkit.block;

import java.util.HashMap;
import java.util.Map;

/** 피스톤에 밀릴 때의 반응(바닐라 PushReaction 과 같은 순서·번호). */
public enum PistonMoveReaction {
    MOVE(0),
    BREAK(1),
    BLOCK(2),
    IGNORE(3),
    PUSH_ONLY(4);

    private final int id;
    private static final Map<Integer, PistonMoveReaction> byId = new HashMap<>();

    static {
        for (PistonMoveReaction r : values()) byId.put(r.id, r);
    }

    PistonMoveReaction(int id) { this.id = id; }

    /** @deprecated 마법 번호. */
    @Deprecated
    public int getId() { return id; }

    /** @deprecated 마법 번호(모르는 번호는 null). */
    @Deprecated
    public static PistonMoveReaction getById(int id) { return byId.get(id); }
}
