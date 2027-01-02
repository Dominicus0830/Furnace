package org.domi.furnace.compat.nms;

import java.util.UUID;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;

/**
 * 다른 엔티티를 가리키는 필드({@link EntityReference}, 1.21.5 부터) 리다이렉트 대상. 서버는 가리키는 쪽의 UUID 를 내주므로 읽을 때마다 그 UUID 의
 * 참조를 새로 만든다 — 바닐라 참조도 UUID 로 같음을 보고, 실제 엔티티는 물을 때 레벨에서 찾는다. 월드 밖 엔티티에 객체로 넣은 참조는 그 객체를 쥔 참조로 돌려준다.
 * 차이: 돌려준 참조 객체는 읽을 때마다 다르다(== 비교만 다르다).
 */
public final class NmsEntityReferences {

    private NmsEntityReferences() {}

    @SuppressWarnings("unchecked")
    private static <E extends Entity> EntityReference<E> read(Entity self, String paperKey, String serverKey) {
        Entity[] held = new Entity[1];
        if (self.furnaceDetachedRef(paperKey, held) && held[0] != null) return new EntityReference<>((E) held[0]);
        UUID id = (UUID) self.furnaceNamedField(paperKey, serverKey);
        return id == null ? null : new EntityReference<>(id);
    }

    /** 바닐라 대입처럼 값만 바꾼다. 월드 밖이면 참조가 쥔 객체도 기억한다(레벨에 없는 엔티티일 수 있다). */
    private static void write(Entity self, String paperKey, String serverKey, EntityReference<? extends Entity> value) {
        self.furnaceSetNamedField(paperKey, serverKey, value == null ? null : value.getUUID());
        self.furnaceRememberDetachedRef(paperKey, value == null ? null : held(value));
    }

    /** 참조가 객체를 쥐고 있으면 그 객체(UUID 만 쥔 참조면 null). */
    private static <E extends Entity> Entity held(EntityReference<E> ref) {
        // 아무것도 못 찾는 조회기로 물으면 쥔 객체만 나온다
        @SuppressWarnings({"unchecked", "rawtypes"}) Class<E> any = (Class<E>) Entity.class;
        return ref.getEntity((net.minecraft.world.level.entity.UUIDLookup) id -> null, any);
    }

    /**
     * {@code Projectile.owner}: 쏜 엔티티. setOwner 로 받은 객체가 지워지지 않았고 서버 주인이 그대로면 그 객체를 쥔 참조다(월드 밖 주인 — 레벨에서는 못 찾는다).
     */
    public static EntityReference<Entity> projectileOwner(net.minecraft.world.entity.projectile.Projectile self) {
        UUID id = (UUID) self.furnaceNamedField("Projectile#owner", "Projectile#ownerUUID");
        if (id == null) return null;
        Entity o = self.furnaceOwnerObject();
        return o != null && !o.isRemoved() && id.equals(o.getUUID()) ? new EntityReference<>(o) : new EntityReference<>(id);
    }

    /** 쏜 엔티티 객체: 쥔 객체, 없으면 그 월드에서 찾은 것(Paper {@code Projectile.getOwner}). */
    static Entity projectileOwnerEntity(net.minecraft.world.entity.projectile.Projectile self) {
        EntityReference<Entity> ref = projectileOwner(self);
        if (ref == null) return null;
        Entity o = held(ref);
        return o != null ? o : self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getEntity(ref.getUUID()) : null;
    }

    public static void projectileOwner(net.minecraft.world.entity.projectile.Projectile self, EntityReference<Entity> value) {
        self.furnaceSetNamedField("Projectile#owner", "Projectile#ownerUUID", value == null ? null : value.getUUID());
        self.furnaceOwnerObject(value == null ? null : held(value));
    }

    /** {@code PrimedTnt.owner}: 켠 생물. */
    public static EntityReference<LivingEntity> primedTntOwner(net.minecraft.world.entity.item.PrimedTnt self) { return read(self, "PrimedTnt#owner", "PrimedTnt#ownerUuid"); }

    /** {@code PrimedTnt.owner} 쓰기: 서버 값과 같거나 null 만 받는다 — 다른 생물을 넣는 것은 서버 주인을 바꾸는 일이라 UnsupportedNmsCall. */
    public static void primedTntOwner(net.minecraft.world.entity.item.PrimedTnt self, EntityReference<LivingEntity> value) {
        if (value == null || value.equals(primedTntOwner(self))) return;
        throw new UnsupportedNmsCall("PrimedTnt#owner", "assigning a different owner to a primed TNT is not supported");
    }

    /** 송곳니를 부른 생물. */
    public static EntityReference<LivingEntity> evokerFangsOwner(net.minecraft.world.entity.projectile.EvokerFangs self) { return read(self, "EvokerFangs#owner", "EvokerFangs#owner"); }

    public static void evokerFangsOwner(net.minecraft.world.entity.projectile.EvokerFangs self, EntityReference<LivingEntity> value) { write(self, "EvokerFangs#owner", "EvokerFangs#owner", value); }

    /** 말의 주인(서버 이름은 ownerUUID). */
    public static EntityReference<LivingEntity> abstractHorseOwner(net.minecraft.world.entity.animal.horse.AbstractHorse self) { return read(self, "AbstractHorse#owner", "AbstractHorse#ownerUUID"); }

    public static void abstractHorseOwner(net.minecraft.world.entity.animal.horse.AbstractHorse self, EntityReference<LivingEntity> value) { write(self, "AbstractHorse#owner", "AbstractHorse#ownerUUID", value); }

    /** 셜커 탄이 쫓는 엔티티. */
    public static EntityReference<Entity> shulkerBulletFinalTarget(net.minecraft.world.entity.projectile.ShulkerBullet self) { return read(self, "ShulkerBullet#finalTarget", "ShulkerBullet#finalTarget"); }

    public static void shulkerBulletFinalTarget(net.minecraft.world.entity.projectile.ShulkerBullet self, EntityReference<Entity> value) { write(self, "ShulkerBullet#finalTarget", "ShulkerBullet#finalTarget", value); }

    /** 먹이를 준 플레이어. */
    public static EntityReference<net.minecraft.server.level.ServerPlayer> animalLoveCause(net.minecraft.world.entity.animal.Animal self) { return read(self, "Animal#loveCause", "Animal#loveCause"); }

    public static void animalLoveCause(net.minecraft.world.entity.animal.Animal self, EntityReference<net.minecraft.server.level.ServerPlayer> value) { write(self, "Animal#loveCause", "Animal#loveCause", value); }

    /** 마지막으로 때린 플레이어. */
    public static EntityReference<net.minecraft.world.entity.player.Player> livingEntityLastHurtByPlayer(LivingEntity self) { return read(self, "LivingEntity#lastHurtByPlayer", "LivingEntity#lastHurtByPlayer"); }

    public static void livingEntityLastHurtByPlayer(LivingEntity self, EntityReference<net.minecraft.world.entity.player.Player> value) { write(self, "LivingEntity#lastHurtByPlayer", "LivingEntity#lastHurtByPlayer", value); }

    /** 마지막으로 때린 생물. */
    public static EntityReference<LivingEntity> livingEntityLastHurtByMob(LivingEntity self) { return read(self, "LivingEntity#lastHurtByMob", "LivingEntity#lastHurtByMob"); }

    public static void livingEntityLastHurtByMob(LivingEntity self, EntityReference<LivingEntity> value) { write(self, "LivingEntity#lastHurtByMob", "LivingEntity#lastHurtByMob", value); }

    /** 아이템을 던진 엔티티. */
    public static EntityReference<Entity> itemEntityThrower(net.minecraft.world.entity.item.ItemEntity self) { return read(self, "ItemEntity#thrower", "ItemEntity#thrower"); }

    public static void itemEntityThrower(net.minecraft.world.entity.item.ItemEntity self, EntityReference<Entity> value) { write(self, "ItemEntity#thrower", "ItemEntity#thrower", value); }

    /** 구름의 주인. */
    public static EntityReference<LivingEntity> areaEffectCloudOwner(AreaEffectCloud self) { return read(self, "AreaEffectCloud#owner", "AreaEffectCloud#owner"); }

    public static void areaEffectCloudOwner(AreaEffectCloud self, EntityReference<LivingEntity> value) { write(self, "AreaEffectCloud#owner", "AreaEffectCloud#owner", value); }
}
