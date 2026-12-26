package org.domi.furnace.compat.nms;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * 바닐라 {@code Mob.leashHolder}·{@code Mob.leashInfoTag}: 몹의 끈 필드 둘을 그 몹의 서버 끈에 잇는다. 끈을 거는 규칙은 Paper 몸통이 그대로 돌고, 필드가 서버 값을 읽고 쓴다.
 * 아직 월드에 없는 몹은 붙잡은 쪽을 몹이 들고 있다가, 월드에 들어간 직후 서버 끈이 된다.
 */
public final class NmsLeashes {

    /** 월드 밖 몹이 드는 붙잡은 쪽. */
    private static final String VIEW = "Mob#leashHolder";
    private static final String HOLDER = "Leashable#leashHolder", PENDING = "Leashable#leashPending";

    private NmsLeashes() {}

    /** {@code leashHolder} 읽기. */
    public static Entity holder(Mob self) {
        if (self.furnaceNotInWorld()) return (Entity) self.furnacePaperValue(VIEW);
        UUID id = (UUID) NmsEntityFields.named(self, HOLDER);
        if (id == null) return null;
        Entity e = self.furnaceByUuid(id, HOLDER);
        if (e == null && org.bukkit.Bukkit.getPlayer(id) instanceof org.bukkit.craftbukkit.entity.CraftPlayer p) e = p.getHandle();   // 다른 차원으로 간 플레이어
        if (e == null) throw new UnsupportedNmsCall(VIEW, "the leash holder " + id + " is no longer in this level");
        return e;
    }

    /** {@code leashHolder} 쓰기: 바닐라 대입처럼 값만 바꾼다(알림·끈 아이템은 부르는 Paper 몸통이 한다). */
    public static void holder(Mob self, Entity value) {
        if (self.furnaceNotInWorld()) self.furnaceSetPaperValue(VIEW, value);
        else NmsEntityFields.setNamed(self, HOLDER, value == null ? null : value.getUUID());
    }

    /** {@code leashInfoTag} 읽기: 저장에서 읽었지만 아직 못 이은 끈({@code UUID} 또는 울타리 자리 {@code X}·{@code Y}·{@code Z}). */
    public static CompoundTag pendingTag(Mob self) {
        Object v = NmsEntityFields.named(self, PENDING);
        if (v == null) return null;
        CompoundTag tag = new CompoundTag();
        if (v instanceof org.domi.furnace.api.world.BlockPos p) {
            tag.putInt("X", p.x());
            tag.putInt("Y", p.y());
            tag.putInt("Z", p.z());
        } else {
            tag.putUUID("UUID", (UUID) v);
        }
        return tag;
    }

    /** {@code leashInfoTag} 쓰기. 둘 다 없는 태그는 바닐라에서도 끝내 이어지지 않으므로 없는 것과 같다. */
    public static void pendingTag(Mob self, CompoundTag tag) {
        Object v = null;
        if (tag != null && tag.hasUUID("UUID")) v = tag.getUUID("UUID");
        else if (tag != null && tag.contains("X", 99) && tag.contains("Y", 99) && tag.contains("Z", 99)) {
            v = new org.domi.furnace.api.world.BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        }
        NmsEntityFields.setNamed(self, PENDING, v);
    }

    /** 월드에 들어간 직후: 밖에서 맨 끈을 서버에 잇고 보는 사람에게 알린다. */
    public static void attached(Entity self) {
        if (!(self instanceof Mob) || !(self.furnacePaperValue(VIEW) instanceof Entity holder)) return;
        self.furnaceSetPaperValue(VIEW, null);
        if (!((org.bukkit.entity.LivingEntity) self.getBukkitEntity()).setLeashHolder(holder.getBukkitEntity())) {
            throw new UnsupportedNmsCall(VIEW, "the leash holder " + holder.getUUID() + " is not in this level");
        }
    }
}
