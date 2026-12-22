package org.domi.furnace.server.plugin;

import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Portal;
import org.domi.furnace.server.entity.PortalProcessor;

/**
 * {@link EntityEdit.OnPortal}: 엔티티·플레이어의 포털 처리기(서버 PortalProcessor) 조작 — 호환 모듈의 {@code Entity.portalProcess} NMS 보기가 쓴다.
 * 처리기 표지는 객체 정체(identityHashCode)라 보기가 만든 뒤 처리기가 바뀌면 거절한다. 주인 스레드에서 부른다(부르는 쪽이 지킨다).
 */
final class PortalEdits {

    private PortalEdits() {}

    static Object apply(EntityEdit.OnPortal op, Supplier<PortalProcessor> get, Consumer<PortalProcessor> set, BiPredicate<PortalProcessor, Boolean> process) {
        PortalProcessor p = get.get();
        switch (op.op()) {
            case "state" -> {
                if (p == null) return null;
                Pos at = p.getEntryPosition();
                return new EntityEdit.PortalState(token(p), name(p.portal()), at.x(), at.y(), at.z(), p.getPortalTime(), p.isInsidePortalThisTick());
            }
            case "set" -> {
                PortalProcessor n = new PortalProcessor(portal(op.portal()), new Pos(op.x(), op.y(), op.z()));
                n.restore(op.value(), op.flag());
                set.accept(n);
                return token(n);
            }
            case "clear" -> {
                set.accept(null);
                return null;
            }
            default -> {}
        }
        if (p == null || token(p) != op.token()) throw new IllegalStateException("the entity no longer has that portal processor");
        return switch (op.op()) {
            case "entry" -> {
                p.updateEntryPosition(new Pos(op.x(), op.y(), op.z()));
                yield null;
            }
            case "inside" -> {
                p.setAsInsidePortalThisTick(op.flag());
                yield null;
            }
            case "process" -> process.test(p, op.flag());
            default -> throw new IllegalArgumentException("unknown portal op " + op.op());
        };
    }

    private static int token(PortalProcessor p) { return System.identityHashCode(p); }

    private static String name(Portal portal) {
        if (!(portal instanceof org.domi.furnace.server.block.BlockBehavior b)) throw new IllegalStateException("portal is not a block: " + portal);
        return Blocks.get().name(b.block());
    }

    private static Portal portal(String name) {
        int block = name == null ? -1 : Blocks.get().block(name);
        if (block >= 0 && BlockBehaviors.ofBlock(block) instanceof Portal portal) return portal;
        throw new IllegalArgumentException("not a portal block: " + name);
    }
}
