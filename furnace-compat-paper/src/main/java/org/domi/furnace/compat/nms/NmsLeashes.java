package org.domi.furnace.compat.nms;

import com.mojang.datafixers.util.Either;
import java.lang.ref.WeakReference;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;

/**
 * 바닐라 {@code Mob.leashData}·{@code Boat.leashData}(2026-12-22, 설계 docs/compat/entity-attributes-leash-2026-12-22.md): 끈 정보 객체 하나를
 * 그 엔티티의 서버 끈에 묶는다. 묶인 객체의 필드는 서버 값을 읽고 쓰므로 {@code Leashable} 의 Paper 몸통이 서버 끈 위에서 돈다. 끈이 없으면 null.
 * 아직 월드에 없는 엔티티는 객체가 제 값을 들고 있다가, 월드에 들어간 직후 서버 끈이 된다.
 */
public final class NmsLeashes {

    private static final String VIEW = "Leashable#leashData";
    private static final String HOLDER = "Leashable#leashHolder", PENDING = "Leashable#leashPending";

    private NmsLeashes() {}

    /** 묶인 끈 정보의 손잡이. 엔티티를 약하게 쥔다(묶음 표의 값이 열쇠를 붙잡지 않게 — 엔티티가 이 객체를 든다). */
    private record Handle(WeakReference<Entity> ref) implements NmsBoundView {

        private Entity self() {
            Entity e = ref.get();
            if (e == null) throw new UnsupportedNmsCall("Leashable$LeashData", "the leashed entity is gone");
            return e;
        }

        @Override public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) {
            return switch (key) {
                case "LeashData#leashHolder" -> holder(self());
                case "LeashData#delayedLeashInfo" -> pending(self());
                default -> throw new IllegalArgumentException(key);
            };
        }

        @Override
        public void furnaceSetBoundField(String key, Object value) {
            switch (key) {
                case "LeashData#leashHolder" -> NmsEntityFields.setNamed(self(), HOLDER, value == null ? null : ((Entity) value).getUUID());
                case "LeashData#delayedLeashInfo" -> pending(self(), (Either<?, ?>) value);
                default -> throw new IllegalArgumentException(key);
            }
        }
    }

    /** 필드 읽기: 끈 정보가 없으면 null. */
    public static Leashable.LeashData data(Entity self) {
        var had = (Leashable.LeashData) self.furnacePaperValue(VIEW);
        if (self.furnaceNotInWorld()) {   // 붙잡은 쪽은 객체가 들고, 못 이은 끈(저장에서 읽은 것)은 임시 서버 엔티티도 안다
            if (had != null) return had;
            var read = pending(self);
            if (read == null) return null;
            had = (Leashable.LeashData) NmsBoundBehaviors.allocate(Leashable.LeashData.class);
            NmsBoundFields.setNamed(had, Leashable.LeashData.class, "delayedLeashInfo", "LeashData#delayedLeashInfo", read);
            self.furnaceSetPaperValue(VIEW, had);
            return had;
        }
        if (NmsEntityFields.named(self, HOLDER) == null && NmsEntityFields.named(self, PENDING) == null) {
            forget(self);   // 서버가 그사이 풀었다: 다음 끈은 새 객체다(바닐라처럼)
            return null;
        }
        if (had == null) {
            had = (Leashable.LeashData) NmsBoundBehaviors.allocate(Leashable.LeashData.class);
            keep(self, had);
        }
        return had;
    }

    /** 객체의 필드(묶였으면 서버 값, 아니면 제 값). */
    private static Object get(Leashable.LeashData data, String name) { return NmsBoundFields.named(data, Leashable.LeashData.class, name, "LeashData#" + name); }

    /** 필드 쓰기: 바닐라 대입처럼 값만 바꾼다(알림·끈 아이템은 부르는 Paper 몸통이 한다). */
    @SuppressWarnings("unchecked")
    public static void data(Entity self, Leashable.LeashData value) {
        if (self.furnaceNotInWorld()) {
            pending(self, value == null ? null : (Either<?, ?>) get(value, "delayedLeashInfo"));
            self.furnaceSetPaperValue(VIEW, value);
            return;
        }
        var had = (Leashable.LeashData) self.furnacePaperValue(VIEW);
        if (had == value && had != null) return;
        Entity holder = value == null ? null : (Entity) get(value, "leashHolder");
        Either<UUID, BlockPos> pending = value == null ? null : (Either<UUID, BlockPos>) get(value, "delayedLeashInfo");
        if (had != null) release(self, had);
        NmsEntityFields.setNamed(self, HOLDER, holder == null ? null : holder.getUUID());
        pending(self, pending);
        self.furnaceSetPaperValue(VIEW, null);
        if (value != null) keep(self, value);
    }

    /** 월드에 들어간 직후: 밖에서 맨 끈을 서버에 잇고 보는 사람에게 알린다. */
    public static void attached(Entity self) {
        var made = (Leashable.LeashData) self.furnacePaperValue(VIEW);
        if (made == null) return;
        Entity holder = (Entity) get(made, "leashHolder");
        if (holder != null && !((io.papermc.paper.entity.Leashable) self.getBukkitEntity()).setLeashHolder(holder.getBukkitEntity())) {
            throw new UnsupportedNmsCall(HOLDER, "the leash holder " + holder.getUUID() + " is not in this level");
        }
        keep(self, made);
    }

    private static void keep(Entity self, Leashable.LeashData data) {
        NmsBoundCalls.bind(data, new Handle(new WeakReference<>(self)));
        self.furnaceSetPaperValue(VIEW, data);
    }

    /** 지금 묶인 객체를 떼어 놓는다(끈을 푸는 서버 메서드를 부르기 직전). 없으면 아무것도 안 한다. */
    public static void forget(Entity self) {
        if (!(self.furnacePaperValue(VIEW) instanceof Leashable.LeashData had)) return;
        if (!self.furnaceNotInWorld()) release(self, had);
        else if (get(had, "leashHolder") == null) return;   // 못 이은 끈은 dropLeash 가 풀지 않는다
        self.furnaceSetPaperValue(VIEW, null);
    }

    /** 더는 이 엔티티의 끈이 아닌 객체: 마지막 값을 제 필드에 남긴다(바닐라에서 떼어 낸 객체처럼). */
    private static void release(Entity self, Leashable.LeashData data) {
        Entity holder;
        try {
            holder = holder(self);
        } catch (UnsupportedNmsCall gone) {
            holder = null;   // 붙잡은 엔티티가 이미 없다 — 끈을 푸는 일까지 막지 않는다
        }
        var pending = pending(self);
        NmsBoundCalls.unbind(data);
        NmsBoundFields.setNamed(data, Leashable.LeashData.class, "leashHolder", "LeashData#leashHolder", holder);
        NmsBoundFields.setNamed(data, Leashable.LeashData.class, "delayedLeashInfo", "LeashData#delayedLeashInfo", pending);
    }

    private static Entity holder(Entity self) {
        UUID id = (UUID) NmsEntityFields.named(self, HOLDER);
        if (id == null) return null;
        Entity e = self.furnaceByUuid(id, HOLDER);
        if (e == null && org.bukkit.Bukkit.getPlayer(id) instanceof org.bukkit.craftbukkit.entity.CraftPlayer p) e = p.getHandle();   // 다른 차원으로 간 플레이어
        if (e == null) throw new UnsupportedNmsCall(HOLDER, "the leash holder " + id + " is no longer in this level");
        return e;
    }

    private static Either<UUID, BlockPos> pending(Entity self) {
        Object v = NmsEntityFields.named(self, PENDING);
        if (v == null) return null;
        return v instanceof org.domi.furnace.api.world.BlockPos p ? Either.right(new BlockPos(p.x(), p.y(), p.z())) : Either.left((UUID) v);
    }

    private static void pending(Entity self, Either<?, ?> value) {
        Object v = value == null ? null : value.map(u -> u, p -> {
            BlockPos at = (BlockPos) p;
            return new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ());
        });
        NmsEntityFields.setNamed(self, PENDING, v);
    }
}
