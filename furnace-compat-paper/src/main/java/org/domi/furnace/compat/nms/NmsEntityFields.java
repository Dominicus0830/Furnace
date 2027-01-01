package org.domi.furnace.compat.nms;

import org.domi.furnace.api.internal.ChunkInternals.EntityField;

/**
 * 필드 리다이렉트 대상(설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4장, 명세 entity.spec 의 {@code =>} 줄): 플러그인 바이트코드의
 * {@code zombie.hurtTime}·{@code entity.hurtMarked = true} 를 연결기가 생성 접근자({@code FieldRedirects})로 바꾸고, 접근자가 소유 검사 뒤 여기를 부른다.
 * 값은 서버 엔티티의 바닐라 필드다(월드 밖 엔티티는 재생 상태 — 넣을 때 쓴 순서대로 재생).
 */
public final class NmsEntityFields {

    private NmsEntityFields() {}

    public static int hurtTime(net.minecraft.world.entity.LivingEntity self) {
        return (Integer) self.furnaceField("LivingEntity#hurtTime", EntityField.HURT_TIME);
    }

    public static void hurtTime(net.minecraft.world.entity.LivingEntity self, int value) {
        self.furnaceSetField("LivingEntity#hurtTime", EntityField.HURT_TIME, value);
    }

    public static int hurtDuration(net.minecraft.world.entity.LivingEntity self) {
        return (Integer) self.furnaceField("LivingEntity#hurtDuration", EntityField.HURT_DURATION);
    }

    public static void hurtDuration(net.minecraft.world.entity.LivingEntity self, int value) {
        self.furnaceSetField("LivingEntity#hurtDuration", EntityField.HURT_DURATION, value);
    }

    public static boolean hurtMarked(net.minecraft.world.entity.Entity self) {
        return (Boolean) self.furnaceField("Entity#hurtMarked", EntityField.HURT_MARKED);
    }

    public static void hurtMarked(net.minecraft.world.entity.Entity self, boolean value) {
        self.furnaceSetField("Entity#hurtMarked", EntityField.HURT_MARKED, value);
    }

    /** 명세 {@code 필드 => server} 줄의 읽기: 서버 엔티티 클래스의 같은 이름 원시형 필드(key {@code "단순클래스이름#필드"}). 상자 값. */
    /** 바닐라 {@code Entity.random}: 서버 엔티티 난수를 그대로 돌리는 보기(엔티티마다 같은 객체). 호출마다 주인 스레드 검사. */
    public static net.minecraft.util.RandomSource random(net.minecraft.world.entity.Entity self) { return self.furnaceRandomField(); }

    /** 바닐라 {@code Mob.navigation}: 서버 몹 길찾기에 잇는 보기(손 getNavigation 과 같은 객체 — 탈것 조종 때는 다르다). */
    public static net.minecraft.world.entity.ai.navigation.PathNavigation navigation(net.minecraft.world.entity.Mob self) { return self.furnaceNavigationField(); }

    /** {@code Mob.navigation} 쓰기: 익사체가 쥔 물·땅 길찾기로 바꾸기({@link NmsLinkedNavigation#use}). */
    public static void navigation(net.minecraft.world.entity.Mob self, net.minecraft.world.entity.ai.navigation.PathNavigation value) { NmsLinkedNavigation.use(self, value); }

    public static net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation drownedWaterNavigation(net.minecraft.world.entity.monster.Drowned self) { return NmsLinkedNavigation.water(self); }

    public static net.minecraft.world.entity.ai.navigation.GroundPathNavigation drownedGroundNavigation(net.minecraft.world.entity.monster.Drowned self) { return NmsLinkedNavigation.ground(self); }

    /** {@code AbstractChestedHorse.babyDimensions}(final): 종류의 몸 크기에서 탈 자리만 키 - 0.15625 로 바꾸고 반으로 줄인 것(바닐라 생성자의 계산). */
    public static net.minecraft.world.entity.EntityDimensions babyDimensions(net.minecraft.world.entity.animal.horse.AbstractChestedHorse self) {
        return self.furnacePaperValue("babyDimensions", () -> {
            var d = NmsEntityTypeFields.dimensions(self.getType());
            return d.withAttachments(net.minecraft.world.entity.EntityAttachments.builder().attach(net.minecraft.world.entity.EntityAttachment.PASSENGER,
                    new net.minecraft.world.phys.Vec3(0.0, d.height() - 0.15625F, 0.0))).scale(0.5F, 0.5F);
        });
    }

    /** 워든 자세 애니메이션 하나: Paper 서버는 자세가 바뀔 때 {@code start(tickCount)} 만 한다. 서버의 새 시작 틱을 보면 그때 시작시킨다. */
    private static final class PoseAnimation {
        final net.minecraft.world.entity.AnimationState state = new net.minecraft.world.entity.AnimationState();
        int seen = -1;

        synchronized net.minecraft.world.entity.AnimationState at(int started) {
            if (started != seen) state.start(seen = started);
            return state;
        }
    }

    private static net.minecraft.world.entity.AnimationState poseAnimation(net.minecraft.world.entity.monster.warden.Warden self, int i) {
        return self.furnacePaperValue("poseAnimation/" + i, PoseAnimation::new).at(((int[]) named(self, "Warden#poseStarts"))[i]);
    }

    public static net.minecraft.world.entity.AnimationState wardenEmerge(net.minecraft.world.entity.monster.warden.Warden self) { return poseAnimation(self, 0); }

    public static net.minecraft.world.entity.AnimationState wardenDigging(net.minecraft.world.entity.monster.warden.Warden self) { return poseAnimation(self, 1); }

    public static net.minecraft.world.entity.AnimationState wardenRoar(net.minecraft.world.entity.monster.warden.Warden self) { return poseAnimation(self, 2); }

    public static net.minecraft.world.entity.AnimationState wardenSniff(net.minecraft.world.entity.monster.warden.Warden self) { return poseAnimation(self, 3); }

    /** 바닐라 {@code Mob.moveControl}: 서버 몹 이동 제어에 묶인 보기(손 getMoveControl 과 같은 객체 — 탈것 조종 때는 다르다). */
    public static net.minecraft.world.entity.ai.control.MoveControl moveControl(net.minecraft.world.entity.Mob self) {
        return (net.minecraft.world.entity.ai.control.MoveControl) self.furnaceControlField(0);
    }

    /** 바닐라 {@code Mob.lookControl}: 서버 몹 시선 제어에 묶인 보기(손 getLookControl 과 같은 객체). */
    public static net.minecraft.world.entity.ai.control.LookControl lookControl(net.minecraft.world.entity.Mob self) {
        return (net.minecraft.world.entity.ai.control.LookControl) self.furnaceControlField(1);
    }

    /** 바닐라 {@code Mob.jumpControl}: 서버 몹 점프 제어에 묶인 보기(손 getJumpControl 과 같은 객체). */
    public static net.minecraft.world.entity.ai.control.JumpControl jumpControl(net.minecraft.world.entity.Mob self) {
        return (net.minecraft.world.entity.ai.control.JumpControl) self.furnaceControlField(2);
    }

    /** 바닐라 {@code Mob.bodyRotationControl}(private — 리플렉션으로만): 서버 몹 몸통 회전 제어에 묶인 보기. */
    public static net.minecraft.world.entity.ai.control.BodyRotationControl bodyRotationControl(net.minecraft.world.entity.Mob self) {
        return (net.minecraft.world.entity.ai.control.BodyRotationControl) self.furnaceControlField(3);
    }

    /** 바닐라 {@code LivingEntity.brain}: 몹은 서버 두뇌에 잇는 보기, 아니면 빈 두뇌(손 getBrain 과 같은 객체). */
    public static net.minecraft.world.entity.ai.Brain<?> brain(net.minecraft.world.entity.LivingEntity self) { return self.furnaceBrainField(); }

    /**
     * Paper {@code Projectile.cachedOwner}: 주인 엔티티의 캐시. 서버 값이 곧 사실이라(주인 UUID 를 레벨에서 찾는다 — 바닐라 getOwner 의 갱신 식과 같다)
     * 늘 지금 값을 돌려주고, 지워졌거나 못 찾으면 null. 다만 setOwner 로 받은 객체가 지워지지 않았고 주인 UUID 가 그대로면 그 객체다(Paper 캐시와 같다 — 월드 밖 주인).
     */
    public static net.minecraft.world.entity.Entity cachedOwner(net.minecraft.world.entity.projectile.Projectile self) {
        java.util.UUID id = (java.util.UUID) self.furnaceNamedField("Projectile#cachedOwner", "Projectile#ownerUUID");
        if (id == null) return null;
        // Paper 처럼 캐시한 객체가 지워지지 않았으면 그것(월드 밖 주인도 — 레벨에서는 못 찾는다), 아니면 레벨에서 UUID 로
        net.minecraft.world.entity.Entity o = self.furnaceOwnerObject();
        if (o != null && !o.isRemoved() && id.equals(o.getUUID())) return o;
        return self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getEntity(id) : null;
    }

    /**
     * {@code cachedOwner} 쓰기: 캐시라 서버 값과 같거나 null(Paper getOwner 가 못 찾았을 때 비우는 대입)만 받는다 — 다른 엔티티를 넣는 것은
     * 서버 주인을 바꾸는 일이라 UnsupportedNmsCall(주인은 setOwner 로).
     */
    public static void cachedOwner(net.minecraft.world.entity.projectile.Projectile self, net.minecraft.world.entity.Entity value) {
        if (value == null || value == cachedOwner(self)) return;
        throw new UnsupportedNmsCall("Projectile#cachedOwner", "assigning a different owner entity to the cache is not supported - use setOwner");
    }

    /** Paper {@code AbstractArrow.pickup}: 줍기 규칙(서버 값 — 소유자 설정이 바꾸기도 해서 필드 짝 증명이 안 되는 줄이라 직접 연결). */
    public static net.minecraft.world.entity.projectile.AbstractArrow.Pickup pickup(net.minecraft.world.entity.projectile.AbstractArrow self) {
        return namedEnum(self, "AbstractArrow#pickup", net.minecraft.world.entity.projectile.AbstractArrow.Pickup.class);
    }

    public static void pickup(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.world.entity.projectile.AbstractArrow.Pickup value) { setNamedEnum(self, "AbstractArrow#pickup", value); }

    /** Paper {@code Entity.id}(읽기만 — 번호는 서버가 정한다). */
    public static int id(net.minecraft.world.entity.Entity self) { return self.getId(); }

    /** Paper {@code Entity.generation}: 월드 생성이 만든 엔티티인가(Paper 쪽 상태 — 서버에 같은 개념 없음). 엔티티마다 제 값. */
    public static boolean generation(net.minecraft.world.entity.Entity self) { return self.furnaceGenerationField(); }

    public static void generation(net.minecraft.world.entity.Entity self, boolean value) { self.furnaceSetGenerationField(value); }

    /** Paper {@code ItemEntity.thrower}: 던진 사람의 UUID(서버 값 — 서버에 쓰기 메서드가 둘이라 이름 필드로 직접). */
    public static java.util.UUID thrower(net.minecraft.world.entity.item.ItemEntity self) { return (java.util.UUID) self.furnaceNamedField("ItemEntity#thrower", "ItemEntity#thrower"); }

    public static void thrower(net.minecraft.world.entity.item.ItemEntity self, java.util.UUID value) { self.furnaceSetNamedField("ItemEntity#thrower", "ItemEntity#thrower", value); }

    /**
     * Paper {@code ItemEntity.cachedThrower}: 던진 엔티티의 캐시. 서버 {@code thrower} UUID 를 레벨에서 찾아 늘 지금 값을 돌려주고(Paper getOwner 가 캐시가
     * 지워졌을 때 UUID 로 다시 찾는 식과 같다), 지워졌거나 못 찾으면 null. 월드 밖 아이템은 기록한 UUID 로 찾아 레벨이 없으면 null.
     */
    public static net.minecraft.world.entity.Entity cachedThrower(net.minecraft.world.entity.item.ItemEntity self) {
        java.util.UUID id = (java.util.UUID) self.furnaceNamedField("ItemEntity#cachedThrower", "ItemEntity#thrower");
        if (id == null) return null;
        return self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getEntity(id) : null;
    }

    /** {@code cachedThrower} 쓰기: 캐시라 서버 값과 같거나 null(Paper getOwner 가 지워진 캐시를 비우는 대입)만 받는다 — 던진 사람은 setThrower 로. */
    public static void cachedThrower(net.minecraft.world.entity.item.ItemEntity self, net.minecraft.world.entity.Entity value) {
        if (value == null || value == cachedThrower(self)) return;
        throw new UnsupportedNmsCall("ItemEntity#cachedThrower", "assigning a different thrower entity to the cache is not supported - use setThrower");
    }

    /**
     * Paper {@code PrimedTnt.owner}: 켠 생물. 서버 값이 곧 사실이라(주인 UUID 를 레벨에서 찾는다) 늘 지금 값을 돌려주고, 지워졌거나 못 찾으면 null.
     * 차이: Paper 는 지워진 주인 객체도 그대로 쥐고 있지만 여기서는 null(의도한 차이 — 지워진 엔티티를 되살리지 않는다).
     */
    public static net.minecraft.world.entity.LivingEntity owner(net.minecraft.world.entity.item.PrimedTnt self) {
        java.util.UUID id = (java.util.UUID) self.furnaceNamedField("PrimedTnt#owner", "PrimedTnt#ownerUuid");
        if (id == null) return null;
        return self.level() instanceof net.minecraft.server.level.ServerLevel l && l.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity le ? le : null;
    }

    /** {@code PrimedTnt.owner} 쓰기: 서버 값과 같거나 null 만 받는다 — 다른 생물을 넣는 것은 서버 주인을 바꾸는 일이라 UnsupportedNmsCall. */
    public static void owner(net.minecraft.world.entity.item.PrimedTnt self, net.minecraft.world.entity.LivingEntity value) {
        if (value == null || value == owner(self)) return;
        throw new UnsupportedNmsCall("PrimedTnt#owner", "assigning a different owner to a primed TNT is not supported");
    }

    /** Paper {@code Warden.angerManagement}: 서버 워든 분노 관리에 묶인 보기(워든마다 같은 객체). */
    public static net.minecraft.world.entity.monster.warden.AngerManagement angerManagement(net.minecraft.world.entity.monster.warden.Warden self) { return self.furnaceAngerField(); }

    /** {@code angerManagement} 쓰기: 같은 객체나 null 아닌 보기 자신만 받는다 — 다른 관리 객체를 넣으면 서버 분노 표를 바꾸는 일이라 UnsupportedNmsCall. */
    public static void angerManagement(net.minecraft.world.entity.monster.warden.Warden self, net.minecraft.world.entity.monster.warden.AngerManagement value) {
        if (value == self.furnaceAngerField()) return;
        throw new UnsupportedNmsCall("Warden#angerManagement", "the anger table follows the server warden and cannot be replaced");
    }

    /** Paper {@code AbstractVillager.tradingPlayer}: 거래 중인 플레이어(서버 거래 창이 정한다 — 같은 월드에서 UUID 로 찾는다, 없거나 나갔으면 null). */
    public static net.minecraft.world.entity.player.Player tradingPlayer(net.minecraft.world.entity.npc.AbstractVillager self) {
        java.util.UUID id = (java.util.UUID) self.furnaceField("AbstractVillager#tradingPlayer", EntityField.TRADING_PLAYER);
        return id != null && self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getPlayerByUUID(id) : null;
    }

    /** {@code tradingPlayer} 쓰기: 거래 창이 정하는 값이라 지금 값과 같은 것만 받는다(다른 값은 UnsupportedNmsCall — 거래는 플레이어가 창을 열어야 시작한다). */
    public static void tradingPlayer(net.minecraft.world.entity.npc.AbstractVillager self, net.minecraft.world.entity.player.Player value) {
        if (value == tradingPlayer(self)) return;
        throw new UnsupportedNmsCall("AbstractVillager#tradingPlayer", "the trading player follows the open trade window and cannot be assigned");
    }

    /** Paper {@code Evoker.wololoTarget}: 목표 양(서버 값 — 같은 월드에서 UUID 로 찾는다, 없으면 null). */
    public static net.minecraft.world.entity.animal.Sheep wololoTarget(net.minecraft.world.entity.monster.Evoker self) {
        java.util.UUID id = (java.util.UUID) self.furnaceField("Evoker#wololoTarget", EntityField.EVOKER_WOLOLO_TARGET);
        return id != null && self.level() instanceof net.minecraft.server.level.ServerLevel l && l.getEntity(id) instanceof net.minecraft.world.entity.animal.Sheep s ? s : null;
    }

    /** {@code wololoTarget} 쓰기(Paper 대입): 서버 목표 양을 그 양으로 바꾼다(null 이면 비움). */
    public static void wololoTarget(net.minecraft.world.entity.monster.Evoker self, net.minecraft.world.entity.animal.Sheep value) {
        self.furnaceSetField("Evoker#wololoTarget", EntityField.EVOKER_WOLOLO_TARGET, value == null ? new java.util.UUID(0L, 0L) : value.getUUID());
    }

    /** Paper {@code Entity.invulnerableTime}: 피해 뒤 무적 시간(서버 값 — 생물이 아닌 엔티티는 0, 0 이 아닌 값 쓰기는 거절). */
    public static int invulnerableTime(net.minecraft.world.entity.Entity self) { return (Integer) self.furnaceField("Entity#invulnerableTime", EntityField.INVULNERABLE_TIME); }

    public static void invulnerableTime(net.minecraft.world.entity.Entity self, int value) { self.furnaceSetField("Entity#invulnerableTime", EntityField.INVULNERABLE_TIME, value); }

    /** Paper {@code ExperienceOrb.sourceEntityId}: 구슬을 만든 엔티티의 UUID(서버 값). */
    public static java.util.UUID sourceEntityId(net.minecraft.world.entity.ExperienceOrb self) { return (java.util.UUID) self.furnaceField("ExperienceOrb#sourceEntityId", EntityField.EXP_SOURCE_ENTITY_ID); }

    public static void sourceEntityId(net.minecraft.world.entity.ExperienceOrb self, java.util.UUID value) {
        self.furnaceSetField("ExperienceOrb#sourceEntityId", EntityField.EXP_SOURCE_ENTITY_ID, value == null ? new java.util.UUID(0L, 0L) : value);
    }

    /** Paper {@code Mob.handDropChances}(public final): 서버 몹의 손 드롭 확률 배열 그대로(원소 쓰기가 서버를 바꾼다). */
    public static float[] handDropChances(net.minecraft.world.entity.Mob self) { return (float[]) self.furnaceField("Mob#handDropChances", EntityField.HAND_DROP_CHANCES); }

    /** Paper {@code Mob.armorDropChances}(public final): 서버 몹의 방어구 드롭 확률 배열 그대로. */
    public static float[] armorDropChances(net.minecraft.world.entity.Mob self) { return (float[]) self.furnaceField("Mob#armorDropChances", EntityField.ARMOR_DROP_CHANCES); }

    /** Paper {@code Raider.raid}: 속한 습격(서버 습격자의 현재 습격 — 레벨의 습격 보기에서 같은 객체, 없으면 null). */
    public static net.minecraft.world.entity.raid.Raid raid(net.minecraft.world.entity.raid.Raider self) {
        var info = self.furnaceRaidEdit("Raider#raid");
        var handle = self.furnaceHandleOrNull();
        if (info != null && handle != null && NmsChunks.bridge().raiderOutsideRaidNow(handle) instanceof net.minecraft.world.entity.raid.Raid mine) return mine;
        return info != null && self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.furnaceRaids().furnaceViewOf(info) : null;
    }

    /** {@code raid} 쓰기: 속한 습격은 서버 습격이 정하는 값이라 지금 값과 같은 것만 받는다(다른 값은 UnsupportedNmsCall — {@code Raid.joinRaid} 가 한다). */
    public static void raid(net.minecraft.world.entity.raid.Raider self, net.minecraft.world.entity.raid.Raid value) {
        if (value == raid(self)) return;
        throw new UnsupportedNmsCall("Raider#raid", "the raid follows the server raid membership and cannot be assigned");
    }

    /**
     * Paper {@code Animal.breedItem}: 사랑 모드로 만든 먹이(없으면 null). 서버는 값(불변 스택)을 들고 있어 읽을 때마다 새 스택 객체를 돌려준다 —
     * 차이: Paper 는 같은 객체를 쥐고 있어 고치면 그대로 보이지만 여기서는 쓰기({@code breedItem = 스택})로만 바꾼다.
     */
    public static net.minecraft.world.item.ItemStack breedItem(net.minecraft.world.entity.animal.Animal self) {
        var v = (org.domi.furnace.api.item.ItemStack) self.furnaceField("Animal#breedItem", EntityField.BREED_ITEM);
        return v == null ? null : net.minecraft.world.item.ItemStack.fromFurnace(v, v.amount());
    }

    /** {@code breedItem} 쓰기: 스택을 서버 값으로 기억한다(null 은 빈 스택으로 보내 서버가 지운다). */
    public static void breedItem(net.minecraft.world.entity.animal.Animal self, net.minecraft.world.item.ItemStack value) {
        self.furnaceSetField("Animal#breedItem", EntityField.BREED_ITEM, value == null ? org.domi.furnace.api.item.ItemStack.EMPTY : value.furnaceValue());
    }

    /** Paper {@code Mob.handItems}(final): 손 2칸 — 서버 몹의 장비 칸에 묶인 목록(몹마다 같은 객체). */
    public static net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> handItems(net.minecraft.world.entity.Mob self) { return self.furnaceEquipmentField(0); }

    /** Paper {@code Mob.armorItems}(final): 방어구 4칸(발·다리·가슴·머리) — 서버 몹의 장비 칸에 묶인 목록. */
    public static net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> armorItems(net.minecraft.world.entity.Mob self) { return self.furnaceEquipmentField(1); }

    /** Paper {@code Mob.bodyArmorDropChance}(protected float): 서버 몹의 동물 갑옷 드롭 확률. */
    public static float bodyArmorDropChance(net.minecraft.world.entity.Mob self) { return (Float) self.furnaceField("Mob#bodyArmorDropChance", EntityField.BODY_ARMOR_DROP_CHANCE); }

    /** {@code bodyArmorDropChance} 쓰기: 서버 몹의 값만 바꾼다. */
    public static void bodyArmorDropChance(net.minecraft.world.entity.Mob self, float value) { self.furnaceSetField("Mob#bodyArmorDropChance", EntityField.BODY_ARMOR_DROP_CHANCE, value); }

    /** Paper {@code Mob.bodyArmorItem}(private): 동물 갑옷 칸 — 서버 몹의 body 칸에 묶인 스택. */
    public static net.minecraft.world.item.ItemStack bodyArmorItem(net.minecraft.world.entity.Mob self) { return self.furnaceBodyArmorRead(); }

    /** {@code bodyArmorItem} 쓰기: 서버 몹의 body 칸을 소리 없이 바꾼다. */
    public static void bodyArmorItem(net.minecraft.world.entity.Mob self, net.minecraft.world.item.ItemStack value) { self.furnaceBodyArmorWrite(value); }

    /** Paper {@code LivingEntity.walkAnimation}(public final): 걷기 애니메이션 상태 — 서버 생물의 상태에 묶인 보기(생물마다 같은 객체). */
    public static net.minecraft.world.entity.WalkAnimationState walkAnimation(net.minecraft.world.entity.LivingEntity self) { return self.furnaceWalkField(); }

    /** Paper {@code Player.cooldowns}(private final): 아이템 재사용 대기 표 — 서버 플레이어의 표에 묶인 보기(플레이어마다 같은 객체). */
    public static net.minecraft.world.item.ItemCooldowns cooldowns(net.minecraft.world.entity.player.Player self) { return NmsLinkedItemCooldowns.of(self); }

    /** Paper {@code Villager.gossips}(private final): 소문 표 — 서버 주민의 표에 묶인 보기(주민마다 같은 객체). */
    public static net.minecraft.world.entity.ai.gossip.GossipContainer gossips(net.minecraft.world.entity.npc.Villager self) { return NmsLinkedGossipContainer.of(self); }

    /** Paper {@code Entity.portalProcess}: 머무는 포털의 처리 상태 — 서버 처리기에 묶인 보기(없으면 null, 플레이어 포함). */
    public static net.minecraft.world.entity.PortalProcessor portalProcess(net.minecraft.world.entity.Entity self) { return NmsLinkedPortalProcessor.read(self); }

    public static void portalProcess(net.minecraft.world.entity.Entity self, net.minecraft.world.entity.PortalProcessor value) { NmsLinkedPortalProcessor.write(self, value); }

    /** Paper {@code Pig.steering}(public final): 막대 가속 상태 — 서버 돼지의 ItemBasedSteering 에 묶인 보기(돼지마다 같은 객체). */
    public static net.minecraft.world.entity.ItemBasedSteering steering(net.minecraft.world.entity.animal.Pig self) { return self.furnaceSteeringField(); }

    /** Paper {@code Strider.steering}(public final): 막대 가속 상태 — 서버 스트라이더의 ItemBasedSteering 에 묶인 보기. */
    public static net.minecraft.world.entity.ItemBasedSteering steering(net.minecraft.world.entity.monster.Strider self) { return self.furnaceSteeringField(); }

    /** Paper {@code AbstractVillager.inventory}: 주민의 가방(8칸) — 서버 몹의 칸에 묶인 보기(몹마다 같은 객체). */
    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.npc.AbstractVillager self) { return self.furnaceInventoryField(() -> 8); }

    /** Paper {@code AbstractVillager.offers}: 거래 목록(서버 상인의 목록에 묶인 같은 객체 — 없으면 바닐라처럼 만든다). */
    public static net.minecraft.world.item.trading.MerchantOffers offers(net.minecraft.world.entity.npc.AbstractVillager self) { return self.furnaceOffersField().view(); }

    /** {@code offers} 쓰기: 그 목록을 서버 거래 목록으로 삼는다(null 은 버리고 다시 만든다 — Paper 의 {@code resetOffers}). */
    public static void offers(net.minecraft.world.entity.npc.AbstractVillager self, net.minecraft.world.item.trading.MerchantOffers value) { self.furnaceOffersField().assign(value); }

    /** Paper {@code AbstractHorse.inventory}: 말의 칸(0 안장, 1 몸통 갑옷, 2.. 상자) — 서버 몹의 칸에 묶인 보기. 월드 밖이면 안장·갑옷 2칸짜리 제 칸(상자 칸은 서버가 만든 뒤에야 안다). */
    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.animal.horse.AbstractHorse self) { return self.furnaceInventoryField(() -> 2); }

    /** Paper {@code Piglin.inventory}: 피글린 가방(8칸) — 서버 피글린의 칸에 묶인 보기(몹마다 같은 객체). */
    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.monster.piglin.Piglin self) { return self.furnaceInventoryField(() -> 8); }

    /** Paper {@code Piglin.allowedBarterItems}: 물물교환 화폐 집합 — 서버 피글린의 집합을 읽고 쓰는 보기. */
    public static java.util.Set<net.minecraft.world.item.Item> piglinAllowedBarterItems(net.minecraft.world.entity.monster.piglin.Piglin self) {
        return new NmsPiglinItems(self, true);
    }

    /** {@code allowedBarterItems} 쓰기: 서버 집합을 그 내용으로 바꾼다. */
    public static void piglinAllowedBarterItems(net.minecraft.world.entity.monster.piglin.Piglin self, java.util.Set<net.minecraft.world.item.Item> value) {
        NmsPiglinItems.replace(self, true, value);
    }

    /** Paper {@code Piglin.interestItems}: "좋아하는" 아이템 집합 — {@link #piglinAllowedBarterItems} 와 같은 보기. */
    public static java.util.Set<net.minecraft.world.item.Item> piglinInterestItems(net.minecraft.world.entity.monster.piglin.Piglin self) {
        return new NmsPiglinItems(self, false);
    }

    /** {@code interestItems} 쓰기. */
    public static void piglinInterestItems(net.minecraft.world.entity.monster.piglin.Piglin self, java.util.Set<net.minecraft.world.item.Item> value) {
        NmsPiglinItems.replace(self, false, value);
    }

    /** {@code inventory} 쓰기: 같은 보기만 받는다. */
    public static void inventory(net.minecraft.world.entity.animal.horse.AbstractHorse self, net.minecraft.world.SimpleContainer value) {
        if (value == inventory(self)) return;
        throw new UnsupportedNmsCall("AbstractHorse#inventory", "the inventory follows the server horse and cannot be replaced");
    }

    /** Paper {@code AbstractArrow.pickupItemStack}: 줍는 아이템(서버가 저장한 값 그대로 — 읽을 때마다 새 스택 객체). */
    public static net.minecraft.world.item.ItemStack pickupItemStack(net.minecraft.world.entity.projectile.AbstractArrow self) {
        var v = (org.domi.furnace.api.item.ItemStack) self.furnaceField("AbstractArrow#pickupItemStack", EntityField.PICKUP_ITEM);
        return net.minecraft.world.item.ItemStack.fromFurnace(v, v.amount());
    }

    /** {@code pickupItemStack} 쓰기: 서버 화살의 줍는 아이템으로 기억한다(null 은 NullPointerException — 바닐라 필드는 널 아님). */
    public static void pickupItemStack(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.world.item.ItemStack value) {
        self.furnaceSetField("AbstractArrow#pickupItemStack", EntityField.PICKUP_ITEM, java.util.Objects.requireNonNull(value, "pickupItemStack").furnaceValue());
    }

    /** Paper {@code AbstractArrow.firedFromWeapon}: 쏜 무기(없으면 null — 서버 값, 읽을 때마다 새 스택 객체). 화살 생성자·쏘기 몸통이 쓴다. */
    public static net.minecraft.world.item.ItemStack firedFromWeapon(net.minecraft.world.entity.projectile.AbstractArrow self) {
        var v = (org.domi.furnace.api.item.ItemStack) self.furnaceField("AbstractArrow#firedFromWeapon", EntityField.FIRED_FROM_WEAPON);
        return v.isEmpty() ? null : net.minecraft.world.item.ItemStack.fromFurnace(v, v.amount());
    }

    /** {@code firedFromWeapon} 쓰기: 서버 화살의 무기로 기억한다(null·빈 스택은 무기 없음 — 서버 계산에서 둘은 같다). */
    public static void firedFromWeapon(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.world.item.ItemStack value) {
        self.furnaceSetField("AbstractArrow#firedFromWeapon", EntityField.FIRED_FROM_WEAPON,
                value == null ? org.domi.furnace.api.item.ItemStack.EMPTY : value.furnaceValue());
    }

    /** Paper {@code Bee.hivePos}: 벌집 자리(없으면 null — 서버 값). */
    public static net.minecraft.core.BlockPos hivePos(net.minecraft.world.entity.animal.Bee self) { return blockPosOrNull((int[]) self.furnaceField("Bee#hivePos", EntityField.BEE_HIVE_POS)); }

    public static void hivePos(net.minecraft.world.entity.animal.Bee self, net.minecraft.core.BlockPos value) { self.furnaceSetField("Bee#hivePos", EntityField.BEE_HIVE_POS, intsOrEmpty(value)); }

    /** Paper {@code Bee.savedFlowerPos}: 기억한 꽃 자리(없으면 null — 서버 값). */
    public static net.minecraft.core.BlockPos savedFlowerPos(net.minecraft.world.entity.animal.Bee self) { return blockPosOrNull((int[]) self.furnaceField("Bee#savedFlowerPos", EntityField.BEE_FLOWER_POS)); }

    public static void savedFlowerPos(net.minecraft.world.entity.animal.Bee self, net.minecraft.core.BlockPos value) { self.furnaceSetField("Bee#savedFlowerPos", EntityField.BEE_FLOWER_POS, intsOrEmpty(value)); }

    private static net.minecraft.core.BlockPos blockPosOrNull(int[] p) { return p == null ? null : new net.minecraft.core.BlockPos(p[0], p[1], p[2]); }

    private static int[] intsOrEmpty(net.minecraft.core.BlockPos p) { return p == null ? new int[0] : new int[] {p.getX(), p.getY(), p.getZ()}; }

    /** Paper {@code LivingEntity.useItem}: 쓰고 있는 아이템(서버 값 — 읽을 때마다 새 스택 객체; 플레이어는 쓰는 손의 아이템). */
    public static net.minecraft.world.item.ItemStack useItem(net.minecraft.world.entity.LivingEntity self) {
        var v = (org.domi.furnace.api.item.ItemStack) self.furnaceField("LivingEntity#useItem", EntityField.USE_ITEM);
        return net.minecraft.world.item.ItemStack.fromFurnace(v, v.amount());
    }

    /** {@code useItem} 쓰기: 몹은 필드만 바뀌고(틱이 손의 같은 아이템으로 다시 맞춘다 — 바닐라와 같다), 플레이어는 쓰는 손의 아이템이라 무시한다. */
    public static void useItem(net.minecraft.world.entity.LivingEntity self, net.minecraft.world.item.ItemStack value) {
        self.furnaceSetField("LivingEntity#useItem", EntityField.USE_ITEM, java.util.Objects.requireNonNull(value, "useItem").furnaceValue());
    }

    /** Paper {@code LivingEntity.useItemRemaining}: 아이템 사용 남은 틱(서버 값). */
    public static int useItemRemaining(net.minecraft.world.entity.LivingEntity self) { return (Integer) self.furnaceField("LivingEntity#useItemRemaining", EntityField.USE_ITEM_REMAINING); }

    public static void useItemRemaining(net.minecraft.world.entity.LivingEntity self, int value) { self.furnaceSetField("LivingEntity#useItemRemaining", EntityField.USE_ITEM_REMAINING, value); }

    /** Paper {@code LivingEntity.eatStartTime}·{@code totalEatTimeTicks}: 아이템 쓰기 시작한 때({@link System#nanoTime}, 안 쓰면 -1)와 그때의 전체 틱. */
    public static long eatStartTime(net.minecraft.world.entity.LivingEntity self) { return (Long) named(self, "LivingEntity#eatStartTime"); }

    public static void eatStartTime(net.minecraft.world.entity.LivingEntity self, long v) { setNamed(self, "LivingEntity#eatStartTime", v); }

    public static int totalEatTimeTicks(net.minecraft.world.entity.LivingEntity self) { return (Integer) named(self, "LivingEntity#totalEatTimeTicks"); }

    public static void totalEatTimeTicks(net.minecraft.world.entity.LivingEntity self, int v) { setNamed(self, "LivingEntity#totalEatTimeTicks", v); }

    /** Paper {@code Player.containerMenu}: 지금 열린 창 — 읽을 때마다 서버 창에 맞춘 보기(플러그인이 넣은 창은 서버 창이 바뀔 때까지 그대로). */
    public static net.minecraft.world.inventory.AbstractContainerMenu containerMenu(net.minecraft.world.entity.player.Player self) {
        if (self instanceof net.minecraft.server.level.ServerPlayer sp) sp.furnaceRefreshMenus();
        return self.furnaceContainerMenuRaw();
    }

    /**
     * {@code containerMenu} 쓰기(Paper 는 필드 대입뿐): 접속한 플레이어는 서버 열린 창을 그 창으로 맞춘다 — 플러그인이 NMS 로 만든 창의 짝·인벤토리 창·지금 창의
     * 보기({@code ServerPlayer#furnaceAssignContainerMenu}). 서버 창이 없는 플러그인 창과 월드 밖 플레이어는 이 필드에만 둔다.
     */
    public static void containerMenu(net.minecraft.world.entity.player.Player self, net.minecraft.world.inventory.AbstractContainerMenu value) {
        if (self instanceof net.minecraft.server.level.ServerPlayer sp) sp.furnaceAssignContainerMenu(value);
        else self.furnaceSetContainerMenuRaw(value);
    }

    /** Paper {@code Player.inventoryMenu}(final): 인벤토리 창 — 읽을 때마다 서버 창에 맞춘 보기. */
    public static net.minecraft.world.inventory.InventoryMenu inventoryMenu(net.minecraft.world.entity.player.Player self) {
        if (self instanceof net.minecraft.server.level.ServerPlayer sp) sp.furnaceRefreshMenus();
        return self.furnaceInventoryMenuRaw();
    }

    /** Paper {@code Entity.valid}: 월드에 들어가 지워지지 않았는가(핸들의 isValid). 월드 밖 엔티티는 거짓. */
    public static boolean valid(net.minecraft.world.entity.Entity self) { return self.furnaceInWorld(); }

    /** {@code valid} 쓰기: 서버가 정하는 값이라 같은 값만 받는다(다른 값은 UnsupportedNmsCall). */
    public static void valid(net.minecraft.world.entity.Entity self, boolean value) {
        if (value != self.furnaceInWorld()) throw new UnsupportedNmsCall("Entity#valid", "valid follows the entity being in a world and cannot be assigned");
    }

    /** Paper {@code Entity.inWorld}: 월드에 들어가 있는가(서버에서는 {@code valid} 와 같은 때 참). */
    public static boolean inWorld(net.minecraft.world.entity.Entity self) { return self.furnaceInWorld(); }

    public static void inWorld(net.minecraft.world.entity.Entity self, boolean value) {
        if (value != self.furnaceInWorld()) throw new UnsupportedNmsCall("Entity#inWorld", "inWorld follows the entity being in a world and cannot be assigned");
    }

    /**
     * 바닐라 {@code Player.STANDING_DIMENSIONS}(서 있는 몸: 너비 0.6·키 1.8·눈 1.62·탈것 붙임 자리 0,0.6,0) — 바닐라 클래스 초기화 식 그대로.
     * 몸통 복사가 없는 껍데기(시험·EntityDimensions 가 던지는 빌드)에서는 {@code Player} 초기화가 깨지지 않게 null 로 둔다 — 값을 쓰는 코드는
     * 어차피 같은 {@code EntityDimensions} 몸통이 필요하다.
     */
    public static net.minecraft.world.entity.EntityDimensions standingDimensions() {
        try {
            return net.minecraft.world.entity.EntityDimensions.scalable(0.6F, 1.8F).withEyeHeight(1.62F).withAttachments(
                    net.minecraft.world.entity.EntityAttachments.builder().attach(net.minecraft.world.entity.EntityAttachment.VEHICLE,
                            new net.minecraft.world.phys.Vec3(0.0, 0.6, 0.0)));
        } catch (UnsupportedNmsCall noBody) {
            return null;
        }
    }

    /**
     * 바닐라 {@code Entity.dimensions}: 지금 몸 크기. 종류 기본 크기와 같으면 그 객체(붙는 점 포함), 아기처럼 비율만 다르면 바닐라 getDimensions 처럼
     * 종류 크기의 scale, 그 밖(자세별 크기)은 바닐라 POSES 표처럼 눈높이만 붙인 새 크기(붙는 점은 기본값).
     * 차이: 바닐라는 refreshDimensions 가 정한 같은 객체를 쥐지만 여기서는 읽을 때마다 서버 값으로 맞춰 만든다.
     */
    public static net.minecraft.world.entity.EntityDimensions dimensions(net.minecraft.world.entity.Entity self) {
        float[] d = self.furnaceDimsField();
        net.minecraft.world.entity.EntityDimensions base = NmsEntityTypeFields.dimensions(self.getType());
        if (d[0] == base.width() && d[1] == base.height() && d[2] == base.eyeHeight()) return base;
        if (base.width() > 0.0F && base.height() > 0.0F) {
            net.minecraft.world.entity.EntityDimensions s = base.scale(d[0] / base.width(), d[1] / base.height());
            if (s.width() == d[0] && s.height() == d[1] && s.eyeHeight() == d[2]) return s;
        }
        net.minecraft.world.entity.EntityDimensions n = base.fixed()
                ? net.minecraft.world.entity.EntityDimensions.fixed(d[0], d[1])
                : net.minecraft.world.entity.EntityDimensions.scalable(d[0], d[1]);
        return n.withEyeHeight(d[2]);
    }

    /** {@code dimensions} 쓰기: 몸 크기는 서버가 정하는 값이라 지금 값과 같은 크기만 받는다(다른 값은 UnsupportedNmsCall — 크기는 자세·크기 칸으로). */
    public static void dimensions(net.minecraft.world.entity.Entity self, net.minecraft.world.entity.EntityDimensions value) {
        float[] d = self.furnaceDimsField();
        if (value != null && value.width() == d[0] && value.height() == d[1] && value.eyeHeight() == d[2]) return;
        throw new UnsupportedNmsCall("Entity#dimensions", "the body size follows the server entity and cannot be assigned - change pose or size instead");
    }

    /** Paper {@code LivingEntity.shieldBlockingDelay}: 방패를 든 뒤 막기 시작까지 틱(서버 값 그대로, 플레이어도 같다). */
    public static int shieldBlockingDelay(net.minecraft.world.entity.LivingEntity self) { return (Integer) self.furnaceField("LivingEntity#shieldBlockingDelay", EntityField.SHIELD_DELAY); }

    public static void shieldBlockingDelay(net.minecraft.world.entity.LivingEntity self, int value) { self.furnaceSetField("LivingEntity#shieldBlockingDelay", EntityField.SHIELD_DELAY, value); }

    /** 바닐라 {@code Entity.eyeHeight}: 지금 몸 크기의 눈높이. 자세·크기가 정하는 값이라 같은 값만 쓸 수 있다. */
    public static float eyeHeight(net.minecraft.world.entity.Entity self) { return (Float) self.furnaceField("Entity#eyeHeight", EntityField.EYE_HEIGHT); }

    public static void eyeHeight(net.minecraft.world.entity.Entity self, float value) {
        if (value == eyeHeight(self)) return;
        throw new UnsupportedNmsCall("Entity#eyeHeight", "the eye height follows the pose and size of the server entity and cannot be assigned");
    }

    /**
     * Paper {@code Entity.inBlockState}: 발이 있는 칸의 블록 상태(서버가 틱마다 다시 구하는 캐시). 읽으면 지금 값, 쓰기는 캐시를 비우는 null 이나 같은 값만 받는다
     * (바닐라 몸통은 이동 때 null 로 비운다 — 서버는 스스로 비운다). 접속한 플레이어는 서버 틱이 구한 값, 첫 틱 전이면 UnsupportedNmsCall.
     */
    public static net.minecraft.world.level.block.state.BlockState inBlockState(net.minecraft.world.entity.Entity self) {
        int id = (Integer) self.furnaceField("Entity#inBlockState", EntityField.IN_BLOCK_STATE);
        if (id < 0) throw new UnsupportedNmsCall("Entity#inBlockState", "the server has not worked out the block this player stands in yet (it does on the first tick)");
        return net.minecraft.world.level.block.Block.stateById(id);
    }

    public static void inBlockState(net.minecraft.world.entity.Entity self, net.minecraft.world.level.block.state.BlockState value) {
        if (value == null || value.equals(inBlockState(self))) return;
        throw new UnsupportedNmsCall("Entity#inBlockState", "the block an entity stands in is worked out by the server and cannot be assigned");
    }
    /** Paper {@code Entity.maxAirTicks}: 최대 공기(안 바꿨으면 종류 기본값, 서버 값 그대로). */
    public static int maxAirTicks(net.minecraft.world.entity.Entity self) { return (Integer) self.furnaceField("Entity#maxAirTicks", EntityField.MAX_AIR); }

    /** {@code maxAirTicks} 쓰기(Paper 대입): 서버 엔티티는 그 값으로 바꾼다(NBT Bukkit.MaxAirSupply 로도 저장). 플레이어도 같다(서버 PlayerVitals). */
    public static void maxAirTicks(net.minecraft.world.entity.Entity self, int value) { self.furnaceSetField("Entity#maxAirTicks", EntityField.MAX_AIR, value); }

    /** 바닐라 {@code Entity.mainSupportingBlockPos}: 발이 얹힌 블록 칸(없으면 비어 있음). 서버 이동 계산의 값이다. */
    public static java.util.Optional<net.minecraft.core.BlockPos> mainSupportingBlockPos(net.minecraft.world.entity.Entity self) {
        int[] p = (int[]) self.furnaceField("Entity#mainSupportingBlockPos", EntityField.SUPPORTING_BLOCK);
        return p == null ? java.util.Optional.empty() : java.util.Optional.of(new net.minecraft.core.BlockPos(p[0], p[1], p[2]));
    }

    /** Paper {@code Entity.lastLavaContact}: 마지막으로 닿은 용암 칸(용암 밖이면 null). 서버 값이다. */
    public static net.minecraft.core.BlockPos lastLavaContact(net.minecraft.world.entity.Entity self) {
        int[] p = (int[]) self.furnaceField("Entity#lastLavaContact", EntityField.LAST_LAVA_CONTACT);
        return p == null ? null : new net.minecraft.core.BlockPos(p[0], p[1], p[2]);
    }

    /** Paper {@code LivingEntity.frictionState}: 서버 생물·플레이어의 마찰 상태(Paper 의 TriState). */
    public static net.kyori.adventure.util.TriState frictionState(net.minecraft.world.entity.LivingEntity self) {
        return net.kyori.adventure.util.TriState.values()[(Integer) self.furnaceField("LivingEntity#frictionState", EntityField.FRICTION_STATE)];
    }

    public static void frictionState(net.minecraft.world.entity.LivingEntity self, net.kyori.adventure.util.TriState value) {
        self.furnaceSetField("LivingEntity#frictionState", EntityField.FRICTION_STATE, value.ordinal());
    }

    /** Paper {@code LivingEntity.lastClimbablePos}: 서버 생물이 마지막으로 사다리·덩굴에 닿은 칸(없으면 빈 값). */
    public static java.util.Optional<net.minecraft.core.BlockPos> lastClimbablePos(net.minecraft.world.entity.LivingEntity self) {
        int[] p = (int[]) self.furnaceField("LivingEntity#lastClimbablePos", EntityField.LAST_CLIMBABLE_POS);
        return p == null ? java.util.Optional.empty() : java.util.Optional.of(new net.minecraft.core.BlockPos(p[0], p[1], p[2]));
    }

    /** {@code lastClimbablePos} 쓰기(Paper 대입): 서버 값만 바꾼다(빈 값이면 비움). */
    public static void lastClimbablePos(net.minecraft.world.entity.LivingEntity self, java.util.Optional<net.minecraft.core.BlockPos> value) {
        net.minecraft.core.BlockPos b = value == null ? null : value.orElse(null);
        self.furnaceSetField("LivingEntity#lastClimbablePos", EntityField.LAST_CLIMBABLE_POS, b == null ? new int[0] : new int[] {b.getX(), b.getY(), b.getZ()});
    }

    /** {@code lastLavaContact} 쓰기(Paper 대입): 서버 값을 그 칸으로 바꾼다(null 이면 비움). */
    public static void lastLavaContact(net.minecraft.world.entity.Entity self, net.minecraft.core.BlockPos value) {
        self.furnaceSetField("Entity#lastLavaContact", EntityField.LAST_LAVA_CONTACT, value == null ? new int[0] : new int[] {value.getX(), value.getY(), value.getZ()});
    }

    /** {@code mainSupportingBlockPos} 쓰기: 서버 이동 계산이 정하는 값이라 같은 값만 받는다(다른 값은 UnsupportedNmsCall). */
    public static void mainSupportingBlockPos(net.minecraft.world.entity.Entity self, java.util.Optional<net.minecraft.core.BlockPos> value) {
        if (value != null && value.equals(mainSupportingBlockPos(self))) return;
        throw new UnsupportedNmsCall("Entity#mainSupportingBlockPos", "the supporting block follows the server movement and cannot be assigned");
    }

    /**
     * 바닐라 {@code Entity.fluidHeight}: 걸친 유체(물·용암)의 높이 표. 서버 값을 읽는 때마다 새로 만든 <b>수정 불가</b> 표 —
     * 값을 넣거나 비우는 것은 서버 유체 계산이 하는 일이라 UnsupportedOperationException(바닐라 refresh 는 호출 안 된다).
     */
    public static it.unimi.dsi.fastutil.objects.Object2DoubleMap fluidHeight(net.minecraft.world.entity.Entity self) {
        double[] h = (double[]) self.furnaceField("Entity#fluidHeight", EntityField.FLUID_HEIGHT);
        var m = new it.unimi.dsi.fastutil.objects.Object2DoubleArrayMap<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>>(2);
        m.put(net.minecraft.tags.FluidTags.WATER, h[0]);
        m.put(net.minecraft.tags.FluidTags.LAVA, h[1]);
        return it.unimi.dsi.fastutil.objects.Object2DoubleMaps.unmodifiable(m);
    }

    /** {@code fluidHeight} 쓰기: 서버가 정하는 값이라 같은 표만 받는다(다른 값은 UnsupportedNmsCall). */
    public static void fluidHeight(net.minecraft.world.entity.Entity self, it.unimi.dsi.fastutil.objects.Object2DoubleMap value) {
        if (value != null && value.equals(fluidHeight(self))) return;
        throw new UnsupportedNmsCall("Entity#fluidHeight", "the fluid heights follow the server fluid calculation and cannot be assigned");
    }

    /**
     * 바닐라 {@code Entity.fluidOnEyes}: 눈이 든 유체 태그 집합(물·용암 중 하나이거나 비어 있다). 서버 값을 읽는 때마다 새로 만든 <b>수정 불가</b> 집합 —
     * 눈 유체는 서버 유체 계산이 정한다.
     */
    public static java.util.Set fluidOnEyes(net.minecraft.world.entity.Entity self) {
        boolean[] f = (boolean[]) self.furnaceField("Entity#fluidOnEyes", EntityField.FLUID_ON_EYES);
        var set = new java.util.HashSet<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>>(2);
        if (f[0]) set.add(net.minecraft.tags.FluidTags.WATER);
        if (f[1]) set.add(net.minecraft.tags.FluidTags.LAVA);
        return java.util.Collections.unmodifiableSet(set);
    }

    /** Paper {@code Entity.collisionLoadChunks}: 충돌 때 청크를 불러오는가 — Furnace 는 불러오지 않으므로 늘 거짓. */
    public static boolean collisionLoadChunks(net.minecraft.world.entity.Entity self) { return false; }

    /** {@code collisionLoadChunks} 쓰기: 거짓만 받는다(참은 청크 불러오기 충돌이 없어 UnsupportedNmsCall). */
    public static void collisionLoadChunks(net.minecraft.world.entity.Entity self, boolean value) {
        if (value) throw new UnsupportedNmsCall("Entity#collisionLoadChunks", "loading chunks on collision is not supported");
    }

    /** 바닐라 {@code BlockAttachedEntity.pos}: 걸이 엔티티(액자·그림)가 걸린 블록 칸. 서버 값(월드 밖은 불러온 태그를 재생한 값). */
    public static net.minecraft.core.BlockPos attachedPos(net.minecraft.world.entity.decoration.BlockAttachedEntity self) {
        int[] p = (int[]) self.furnaceField("BlockAttachedEntity#pos", EntityField.ATTACHED_POS);
        return new net.minecraft.core.BlockPos(p[0], p[1], p[2]);
    }

    /** {@code pos} 쓰기: 걸린 칸은 서버가 정하는 값이라 같은 칸만 받는다(다른 값은 UnsupportedNmsCall). */
    public static void attachedPos(net.minecraft.world.entity.decoration.BlockAttachedEntity self, net.minecraft.core.BlockPos value) {
        if (value != null && value.equals(attachedPos(self))) return;
        throw new UnsupportedNmsCall("BlockAttachedEntity#pos", "the attached block follows the server entity and cannot be assigned");
    }

    /** 바닐라 {@code LivingEntity.swingingArm}: 마지막으로 휘두른 손(서버 값). */
    public static net.minecraft.world.InteractionHand swingingArm(net.minecraft.world.entity.LivingEntity self) {
        int h = (Integer) self.furnaceField("LivingEntity#swingingArm", EntityField.SWINGING_ARM);
        return h == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND;
    }

    /** {@code swingingArm} 쓰기: 휘두른 손은 swing 이 정하는 값이라 같은 손만 받는다(다른 값은 UnsupportedNmsCall). */
    public static void swingingArm(net.minecraft.world.entity.LivingEntity self, net.minecraft.world.InteractionHand value) {
        if (value == swingingArm(self)) return;
        throw new UnsupportedNmsCall("LivingEntity#swingingArm", "the swinging arm follows the swing and cannot be assigned - use swing(hand)");
    }

    /** Paper {@code Player.affectsSpawning}: 서버 플레이어의 값(스폰·사라짐 판정이 본다). */
    public static boolean affectsSpawning(net.minecraft.world.entity.player.Player self) { return (Boolean) self.furnaceField("Player#affectsSpawning", EntityField.AFFECTS_SPAWNING); }

    public static void affectsSpawning(net.minecraft.world.entity.player.Player self, boolean value) { self.furnaceSetField("Player#affectsSpawning", EntityField.AFFECTS_SPAWNING, value); }

    /** Paper {@code Player.experienceLevel}: 서버 플레이어의 경험치 레벨(월드 밖 플레이어는 껍데기 자신의 값은 없어 UnsupportedNmsCall). */
    public static int experienceLevel(net.minecraft.world.entity.player.Player self) { return (Integer) self.furnaceField("Player#experienceLevel", EntityField.EXPERIENCE_LEVEL); }

    /** {@code experienceLevel} 쓰기: 필드만 바꾼다(진행도·총량·패킷은 그대로 — 바닐라 필드 대입과 같다). */
    public static void experienceLevel(net.minecraft.world.entity.player.Player self, int value) { self.furnaceSetField("Player#experienceLevel", EntityField.EXPERIENCE_LEVEL, value); }

    /** Paper {@code Entity.removalReason}: 서버 엔티티의 제거 이유(살아 있으면 null) — 같은 이름의 바닐라 상수로. */
    public static net.minecraft.world.entity.Entity.RemovalReason entityRemovalReason(net.minecraft.world.entity.Entity self) {
        var gone = self.furnaceGone();   // 이 객체로 지웠으면 서버 엔티티는 이미 없다
        if (gone != null) return gone;
        return namedEnum(self, "Entity#removalReason", net.minecraft.world.entity.Entity.RemovalReason.class);
    }

    public static void entityRemovalReason(net.minecraft.world.entity.Entity self, net.minecraft.world.entity.Entity.RemovalReason value) {
        setNamedEnum(self, "Entity#removalReason", value);
    }

    /** Paper {@code Player.sleepCounter}(protected int): 서버 플레이어의 자는 틱 수. */
    public static int sleepCounter(net.minecraft.world.entity.player.Player self) { return (Integer) self.furnaceField("Player#sleepCounter", EntityField.SLEEP_COUNTER); }

    public static void sleepCounter(net.minecraft.world.entity.player.Player self, int value) { self.furnaceSetField("Player#sleepCounter", EntityField.SLEEP_COUNTER, value); }

    /** Paper {@code Player.totalExperience}. */
    public static int totalExperience(net.minecraft.world.entity.player.Player self) { return (Integer) self.furnaceField("Player#totalExperience", EntityField.EXPERIENCE_TOTAL); }

    public static void totalExperience(net.minecraft.world.entity.player.Player self, int value) { self.furnaceSetField("Player#totalExperience", EntityField.EXPERIENCE_TOTAL, value); }

    /** Paper {@code Player.experienceProgress}. */
    public static float experienceProgress(net.minecraft.world.entity.player.Player self) { return (Float) self.furnaceField("Player#experienceProgress", EntityField.EXPERIENCE_PROGRESS); }

    public static void experienceProgress(net.minecraft.world.entity.player.Player self, float value) { self.furnaceSetField("Player#experienceProgress", EntityField.EXPERIENCE_PROGRESS, value); }

    /**
     * Paper {@code Entity.projectileSource}: 이 엔티티를 쏜 쪽의 Bukkit 보기. 쓴 값이 있으면 그것이고(null 도 쓴 값 — Paper 처럼), 쓴 적이 없으면 투사체의 서버 주인에서
     * 얻는다(Paper 의 {@code Projectile.setOwner}·{@code refreshProjectileSource} 가 하는 일: 주인의 Bukkit 엔티티가 ProjectileSource 면 그것, 아니면 null).
     */
    public static org.bukkit.projectiles.ProjectileSource projectileSource(net.minecraft.world.entity.Entity self) {
        Object v = self.furnaceProjectileSourceRaw();
        if (v != net.minecraft.world.entity.Entity.FURNACE_UNSET) return (org.bukkit.projectiles.ProjectileSource) v;
        if (self instanceof net.minecraft.world.entity.projectile.Projectile p) {
            net.minecraft.world.entity.Entity owner = cachedOwner(p);
            if (owner != null && owner.getBukkitEntity() instanceof org.bukkit.projectiles.ProjectileSource ps) return ps;
        }
        return null;
    }

    /** {@code projectileSource} 쓰기: Paper 쪽 상태라 쓴 값을 그대로 기억한다(서버 주인은 바뀌지 않는다 — 주인은 setOwner 가 정한다). */
    public static void projectileSource(net.minecraft.world.entity.Entity self, org.bukkit.projectiles.ProjectileSource value) { self.furnaceSetProjectileSourceRaw(value); }

    /**
     * Paper {@code Entity.forceDrops}: 살아 있는 엔티티가 spawnAtLocation 을 부를 때 전리품을 {@code LivingEntity.drops} 에 모으지 않고 곧장 떨어뜨리게 하는 Paper 쪽 상태(서버에 같은 개념 없음).
     * 엔티티마다 제 값이고, 이 값을 읽는 것은 Paper 의 spawnAtLocation 몸통(껍데기)이다.
     */
    public static boolean forceDrops(net.minecraft.world.entity.Entity self) { return self.furnaceForceDropsField(); }

    /** {@code forceDrops} 쓰기. */
    public static void forceDrops(net.minecraft.world.entity.Entity self, boolean value) { self.furnaceSetForceDropsField(value); }

    /** Paper {@code PoiManager.world}: 이 저장소가 속한 레벨. */
    public static net.minecraft.server.level.ServerLevel poiWorld(net.minecraft.world.entity.ai.village.poi.PoiManager self) { return self.furnaceLevel(); }

    /** Paper {@code LivingEntity.drops}: 죽음 전리품을 가로채 모으는 목록. 엔티티마다 같은 목록 객체(서버와 무관한 Paper 쪽 상태). */
    public static java.util.ArrayList drops(net.minecraft.world.entity.LivingEntity self) { return self.furnaceDropsField(); }

    /** {@code drops} 쓰기: 목록 통째 바꾸기. */
    public static void drops(net.minecraft.world.entity.LivingEntity self, java.util.ArrayList value) { self.furnaceSetDropsField(value); }

    /** Paper {@code LivingEntity.clearEquipmentSlots}(protected, 기본 true): 죽을 때 장비 칸을 비울지 — 서버와 무관한 Paper 쪽 상태. */
    public static boolean clearEquipmentSlots(net.minecraft.world.entity.LivingEntity self) { return self.furnaceClearEquipmentSlotsField(); }

    public static void clearEquipmentSlots(net.minecraft.world.entity.LivingEntity self, boolean value) { self.furnaceSetClearEquipmentSlotsField(value); }

    /** Paper {@code LivingEntity.clearedEquipmentSlots}: 죽음 전리품이 비운 장비 칸(엔티티마다 같은 집합 객체). */
    public static java.util.Set clearedEquipmentSlots(net.minecraft.world.entity.LivingEntity self) { return self.furnaceClearedEquipmentSlotsField(); }

    public static void clearedEquipmentSlots(net.minecraft.world.entity.LivingEntity self, java.util.Set value) { self.furnaceSetClearedEquipmentSlotsField(value); }

    /** 바닐라 {@code Entity.type}: 엔티티 종류(만들 때 정해져 안 바뀐다 — 손 getType 과 같은 값). */
    public static net.minecraft.world.entity.EntityType<?> type(net.minecraft.world.entity.Entity self) { return self.getType(); }

    /** 바닐라 {@code Entity.vehicle}: 탄 탈것(없으면 null). */
    public static net.minecraft.world.entity.Entity vehicle(net.minecraft.world.entity.Entity self) { return self.getVehicle(); }

    /** 바닐라 {@code Entity.passengers}: 지금 바로 탄 승객의 변경 불가 목록(읽을 때마다 새 사본). */
    public static com.google.common.collect.ImmutableList passengers(net.minecraft.world.entity.Entity self) { return self.furnacePassengersField(); }

    /** {@code Entity.passengers} 쓰기: 월드 밖 탈것만({@code Entity#furnaceSetPassengersField}). */
    public static void passengers(net.minecraft.world.entity.Entity self, com.google.common.collect.ImmutableList value) {
        self.furnaceSetPassengersField(value);
    }

    /** 바닐라 {@code Player.abilities}: 서버 값을 비춘 능력 보기(손 getAbilities 와 같은 객체). 접속한 플레이어(서버 플레이어)만. */
    public static net.minecraft.world.entity.player.Abilities abilities(net.minecraft.world.entity.player.Player self) {
        if (self instanceof net.minecraft.server.level.ServerPlayer sp) return sp.getAbilities();
        throw new UnsupportedNmsCall("Player.abilities", "only server players have abilities here");
    }

    public static Object named(net.minecraft.world.entity.Entity self, String key) {
        return self.furnaceNamedField(key, key);
    }

    /** 명세 {@code 열거형 필드 => server} 줄의 읽기: 서버 상수 이름 → 같은 이름의 바닐라 상수(null 이면 null). */
    public static <E extends Enum<E>> E namedEnum(net.minecraft.world.entity.Entity self, String key, Class<E> type) {
        Object v = self.furnaceNamedField(key, key);
        return v == null ? null : Enum.valueOf(type, (String) v);
    }

    /** 명세 {@code 열거형 필드 => server ... write} 줄의 쓰기: 바닐라 상수 → 이름. */
    public static void setNamedEnum(net.minecraft.world.entity.Entity self, String key, Enum<?> value) {
        self.furnaceSetNamedField(key, key, value == null ? null : value.name());
    }

    /** NmsEntityServerFields 의 BlockPos 필드 읽기(null 이면 null). */
    public static net.minecraft.core.BlockPos namedBlockPos(net.minecraft.world.entity.Entity self, String key) {
        var p = (org.domi.furnace.api.world.BlockPos) self.furnaceNamedField(key, key);
        return p == null ? null : new net.minecraft.core.BlockPos(p.x(), p.y(), p.z());
    }

    /** NmsEntityServerFields 의 BlockPos 필드 쓰기. */
    public static void setNamedBlockPos(net.minecraft.world.entity.Entity self, String key, net.minecraft.core.BlockPos value) {
        self.furnaceSetNamedField(key, key, value == null ? null : new org.domi.furnace.api.world.BlockPos(value.getX(), value.getY(), value.getZ()));
    }

    /** NmsEntityServerFields 의 Vec3 필드 읽기. */
    public static net.minecraft.world.phys.Vec3 namedVec3(net.minecraft.world.entity.Entity self, String key) {
        double[] v = (double[]) self.furnaceNamedField(key, key);
        return v == null ? null : new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]);
    }

    /** NmsEntityServerFields 의 Vec3 필드 쓰기. */
    public static void setNamedVec3(net.minecraft.world.entity.Entity self, String key, net.minecraft.world.phys.Vec3 value) {
        self.furnaceSetNamedField(key, key, new double[] {value.x, value.y, value.z});
    }

    /** NmsEntityServerFields 의 Direction 필드 읽기: 서버는 방향을 바닐라 3D 번호(0~5, 없으면 -1)로 든다. */
    public static net.minecraft.core.Direction namedDirection(net.minecraft.world.entity.Entity self, String key) {
        int d = (Integer) self.furnaceNamedField(key, key);
        return d < 0 ? null : net.minecraft.core.Direction.from3DDataValue(d);
    }

    public static void setNamedDirection(net.minecraft.world.entity.Entity self, String key, net.minecraft.core.Direction value) {
        self.furnaceSetNamedField(key, key, value == null ? -1 : value.get3DDataValue());
    }

    /**
     * NmsEntityServerFields 의 DamageSource 필드 읽기: 서버 피해 원인(종류·원인·직접·위치)으로 만든 새 객체, 없으면 null. 월드 밖 엔티티는 넣은 값이 없다(null).
     * 차이: Paper 는 맞을 때의 그 객체를 돌려준다(== 비교는 다르다).
     */
    public static net.minecraft.world.damagesource.DamageSource namedDamageSource(net.minecraft.world.entity.Entity self, String key) {
        var h = (org.domi.furnace.api.internal.EntityOverrides.Hurt) self.furnaceNamedField(key, key);
        return h == null ? null : NmsEntityOverrides.sourceOf(h);
    }

    /** NmsEntityServerFields 의 DamageSource 필드 쓰기: 원인·직접 엔티티는 이 region 이 보는 것만(아니면 UnsupportedNmsCall). */
    public static void setNamedDamageSource(net.minecraft.world.entity.Entity self, String key, net.minecraft.world.damagesource.DamageSource value) {
        var h = value == null ? null : NmsEntityOverrides.hurtOf(value, 0.0F);
        if (h != null && (value.getEntity() != null && h.causing() == null || value.getDirectEntity() != null && h.direct() == null)) {
            throw new UnsupportedNmsCall(key, "the damage source names an entity that is not in a world");
        }
        self.furnaceSetNamedField(key, key, h);
    }

    /**
     * NmsEntityServerFields 의 목표 필드 읽기: 몹이 쥔 서버 목표의 shim(같은 서버 목표는 같은 객체, 없으면 null). 월드 밖 몹은 선택기에 든 목표만
     * (선택기 밖의 목표는 넣을 때 짝지을 수 없어 UnsupportedNmsCall).
     */
    public static <G extends net.minecraft.world.entity.ai.goal.Goal> G namedGoal(net.minecraft.world.entity.Mob self, String key, Class<G> type) {
        Object v = NmsGoals.onMob(self, key, g -> {
            Object server = g.heldGoal(key);
            return server == null ? null : NmsGoals.goalView(self, g, server);
        }, box -> box.locked(key, g -> {
            Object server = g.heldGoal(key);
            if (server == null) return null;
            NmsGoals.sandboxList(self, box, g, false);
            NmsGoals.sandboxList(self, box, g, true);
            if (g.view(server) instanceof net.minecraft.world.entity.ai.goal.Goal made) return made;
            throw new UnsupportedNmsCall(key, "the mob is not in a world yet and this goal is not in its selectors");
        }));
        if (v != null && !type.isInstance(v)) throw new UnsupportedNmsCall(key, "the server goal is a " + v.getClass().getName());
        return type.cast(v);
    }

    /** NmsEntityServerFields 의 목표 필드 쓰기: 이 몹으로 만든 목표만(월드 밖 몹은 UnsupportedNmsCall). */
    public static void setNamedGoal(net.minecraft.world.entity.Mob self, String key, net.minecraft.world.entity.ai.goal.Goal value) {
        NmsGoals.on(self, key, g -> {
            try {
                g.holdGoal(key, value == null ? null : NmsGoals.serverGoal(self, g, value));
            } catch (IllegalArgumentException refused) {
                throw new UnsupportedNmsCall(key, refused.getMessage());
            }
            return null;
        });
    }

    /**
     * NmsEntityServerFields 의 엔티티 필드 읽기: 서버 값의 UUID 를 이 월드에서 찾은 엔티티(없으면 null). 월드 밖 엔티티는 넣은 객체 그대로.
     * 가리키던 엔티티가 이 월드에 더는 없으면 UnsupportedNmsCall(Paper 는 지워진 객체도 돌려준다 — 서버는 그 객체를 내보내지 않는다).
     */
    public static <E extends net.minecraft.world.entity.Entity> E namedEntity(net.minecraft.world.entity.Entity self, String key, Class<E> type) {
        net.minecraft.world.entity.Entity[] held = new net.minecraft.world.entity.Entity[1];
        if (self.furnaceDetachedRef(key, held)) return type.cast(held[0]);
        Object id = self.furnaceNamedField(key, key);
        if (id == null) return null;
        var e = self.furnaceByUuid((java.util.UUID) id, key);
        if (!type.isInstance(e)) throw new UnsupportedNmsCall(key, "the entity " + id + " is no longer in this level");
        return type.cast(e);
    }

    /** NmsEntityServerFields 의 엔티티 필드 쓰기: 이 region 이 보는 엔티티만(아니면 UnsupportedNmsCall). 바닐라 대입처럼 값만 바꾼다. */
    public static void setNamedEntity(net.minecraft.world.entity.Entity self, String key, net.minecraft.world.entity.Entity value) {
        self.furnaceSetNamedField(key, key, value == null ? null : value.getUUID());
        self.furnaceRememberDetachedRef(key, value);
    }

    /** 명세 {@code 필드 => server ... write} 줄의 쓰기. */
    public static void setNamed(net.minecraft.world.entity.Entity self, String key, Object value) {
        self.furnaceSetNamedField(key, key, value);
    }
    // 드래곤·위더(2026-12-22, docs/compat/dragon-wither-2026-12-22.md)

    /** 호환 모듈 전용({@code Entity.furnaceArrayField}): 배열 내용의 사본. */
    public static Object copyOf(Object array) {
        if (array instanceof float[] f) return f.clone();
        if (array instanceof double[] d) return d.clone();
        double[][] rows = ((double[][]) array).clone();
        for (int i = 0; i < rows.length; i++) rows[i] = rows[i].clone();
        return rows;
    }

    /** 바닐라 {@code MinecartFurnace.push}: 서버 xPush·zPush(y 는 늘 0). */
    public static net.minecraft.world.phys.Vec3 minecartFurnacePush(net.minecraft.world.entity.vehicle.MinecartFurnace self) {
        return new net.minecraft.world.phys.Vec3((Double) named(self, "MinecartFurnace#xPush"), 0.0, (Double) named(self, "MinecartFurnace#zPush"));
    }

    public static void minecartFurnacePush(net.minecraft.world.entity.vehicle.MinecartFurnace self, net.minecraft.world.phys.Vec3 value) {
        setNamed(self, "MinecartFurnace#xPush", value.x);
        setNamed(self, "MinecartFurnace#zPush", value.z);
    }

    /** 바닐라 {@code Squid.movementVector}: 서버 tx·ty·tz. */
    public static net.minecraft.world.phys.Vec3 squidMovementVector(net.minecraft.world.entity.animal.Squid self) {
        return new net.minecraft.world.phys.Vec3((Float) named(self, "Squid#tx"), (Float) named(self, "Squid#ty"), (Float) named(self, "Squid#tz"));
    }

    public static void squidMovementVector(net.minecraft.world.entity.animal.Squid self, net.minecraft.world.phys.Vec3 value) {
        setNamed(self, "Squid#tx", (float) value.x);
        setNamed(self, "Squid#ty", (float) value.y);
        setNamed(self, "Squid#tz", (float) value.z);
    }

    /** {@code EnderDragon.subEntities}: getSubEntities 와 같은 배열. */
    public static net.minecraft.world.entity.boss.EnderDragonPart[] enderDragonSubEntities(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities(); }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonHead(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[0]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonNeck(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[1]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonBody(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[2]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonTail1(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[3]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonTail2(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[4]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonTail3(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[5]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonWing1(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[6]; }

    public static net.minecraft.world.entity.boss.EnderDragonPart enderDragonWing2(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return self.getSubEntities()[7]; }

    /** {@code WitherBoss} 옆 머리 둘의 각도 — 서버 배열 그 자체. */
    /** 말의 주인(서버 이름은 ownerUUID). */
    public static java.util.UUID abstractHorseOwner(net.minecraft.world.entity.animal.horse.AbstractHorse self) {
        return (java.util.UUID) self.furnaceNamedField("AbstractHorse#owner", "AbstractHorse#ownerUUID");
    }

    public static void abstractHorseOwner(net.minecraft.world.entity.animal.horse.AbstractHorse self, java.util.UUID v) {
        self.furnaceSetNamedField("AbstractHorse#owner", "AbstractHorse#ownerUUID", v);
    }

    /** 몸통 갑옷 한 칸짜리 용기 — Paper 의 익명 클래스 그대로(말의 getBodyArmorItem·setBodyArmorItem 을 부른다). 말마다 하나. */
    public static net.minecraft.world.Container abstractHorseBodyArmorAccess(net.minecraft.world.entity.animal.horse.AbstractHorse self) {
        return self.furnacePaperValue("AbstractHorse#bodyArmorAccess", () -> {
            try {
                var c = Class.forName("net.minecraft.world.entity.animal.horse.AbstractHorse$1", true, net.minecraft.world.entity.Entity.class.getClassLoader())
                        .getDeclaredConstructor(net.minecraft.world.entity.animal.horse.AbstractHorse.class);
                c.setAccessible(true);
                return (net.minecraft.world.Container) c.newInstance(self);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("AbstractHorse#bodyArmorAccess", "the Paper container class is not available: " + e);
            }
        });
    }

    /** 배가 부서질 때 떨어뜨릴 아이템(서버 배의 아이템 이름). */
    public static java.util.function.Supplier<net.minecraft.world.item.Item> boatDropItem(net.minecraft.world.entity.vehicle.AbstractBoat self) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.ResourceLocation.parse((String) named(self, "Boat#dropItem")));
        return () -> item;
    }

    public static void boatDropItem(net.minecraft.world.entity.vehicle.AbstractBoat self, java.util.function.Supplier<net.minecraft.world.item.Item> value) {
        setNamed(self, "Boat#dropItem", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(value.get()).toString());
    }

    /** 배의 두 노가 돌아간 각도(서버 배열). */
    public static float[] boatPaddlePositions(net.minecraft.world.entity.vehicle.AbstractBoat self) { return (float[]) self.furnaceArrayField("Boat#paddlePositions", "Boat#paddlePositions"); }

    public static float[] witherBossXRotHeads(net.minecraft.world.entity.boss.wither.WitherBoss self) { return (float[]) self.furnaceArrayField("WitherBoss#xRotHeads", "WitherBoss#xRotHeads"); }

    public static float[] witherBossYRotHeads(net.minecraft.world.entity.boss.wither.WitherBoss self) { return (float[]) self.furnaceArrayField("WitherBoss#yRotHeads", "WitherBoss#yRotHeads"); }

    public static float[] witherBossXRotOHeads(net.minecraft.world.entity.boss.wither.WitherBoss self) { return (float[]) self.furnaceArrayField("WitherBoss#xRotOHeads", "WitherBoss#xRotOHeads"); }

    public static float[] witherBossYRotOHeads(net.minecraft.world.entity.boss.wither.WitherBoss self) { return (float[]) self.furnaceArrayField("WitherBoss#yRotOHeads", "WitherBoss#yRotOHeads"); }

    // 같은 이름 서버 필드 직접 연결(필드 짝 증명 대상 아님)
    public static boolean itemEntityCanMobPickup(net.minecraft.world.entity.item.ItemEntity self) { return (Boolean) named(self, "ItemEntity#canMobPickup"); }

    public static void itemEntityCanMobPickup(net.minecraft.world.entity.item.ItemEntity self, boolean value) { setNamed(self, "ItemEntity#canMobPickup", value); }

    public static boolean abstractHurtingProjectileIsIncendiary(net.minecraft.world.entity.projectile.AbstractHurtingProjectile self) { return (Boolean) named(self, "AbstractHurtingProjectile#isIncendiary"); }

    public static void abstractHurtingProjectileIsIncendiary(net.minecraft.world.entity.projectile.AbstractHurtingProjectile self, boolean value) { setNamed(self, "AbstractHurtingProjectile#isIncendiary", value); }

    public static float abstractHurtingProjectileBukkitYield(net.minecraft.world.entity.projectile.AbstractHurtingProjectile self) { return (Float) named(self, "AbstractHurtingProjectile#bukkitYield"); }

    public static void abstractHurtingProjectileBukkitYield(net.minecraft.world.entity.projectile.AbstractHurtingProjectile self, float value) { setNamed(self, "AbstractHurtingProjectile#bukkitYield", value); }

    public static boolean allayForceDancing(net.minecraft.world.entity.animal.allay.Allay self) { return (Boolean) named(self, "Allay#forceDancing"); }

    public static void allayForceDancing(net.minecraft.world.entity.animal.allay.Allay self, boolean value) { setNamed(self, "Allay#forceDancing", value); }

    public static int experienceOrbValue(net.minecraft.world.entity.ExperienceOrb self) { return (Integer) named(self, "ExperienceOrb#value"); }

    public static void experienceOrbValue(net.minecraft.world.entity.ExperienceOrb self, int value) { setNamed(self, "ExperienceOrb#value", value); }

    public static float enderDragonYRotA(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return (Float) named(self, "EnderDragon#yRotA"); }

    public static void enderDragonYRotA(net.minecraft.world.entity.boss.enderdragon.EnderDragon self, float value) { setNamed(self, "EnderDragon#yRotA", value); }

    public static float enderDragonSittingDamageReceived(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return (Float) named(self, "EnderDragon#sittingDamageReceived"); }

    public static void enderDragonSittingDamageReceived(net.minecraft.world.entity.boss.enderdragon.EnderDragon self, float value) { setNamed(self, "EnderDragon#sittingDamageReceived", value); }

    public static boolean fallingBlockEntityForceTickAfterTeleportToDuplicate(net.minecraft.world.entity.item.FallingBlockEntity self) { return (Boolean) named(self, "FallingBlockEntity#forceTickAfterTeleportToDuplicate"); }

    public static void fallingBlockEntityForceTickAfterTeleportToDuplicate(net.minecraft.world.entity.item.FallingBlockEntity self, boolean value) { setNamed(self, "FallingBlockEntity#forceTickAfterTeleportToDuplicate", value); }

    /** Paper {@code AbstractMinecart.maxSpeed}: 정하지 않았으면 null — 서버는 바닐라 값 0.4 를 든다. */
    public static Double abstractMinecartMaxSpeed(net.minecraft.world.entity.vehicle.AbstractMinecart self) {
        Double v = (Double) named(self, "AbstractMinecart#maxSpeed");
        return v == 0.4 ? null : v;
    }

    public static void abstractMinecartMaxSpeed(net.minecraft.world.entity.vehicle.AbstractMinecart self, Double value) { setNamed(self, "AbstractMinecart#maxSpeed", value == null ? 0.4 : value); }

    public static boolean parrotPartyParrot(net.minecraft.world.entity.animal.Parrot self) { return (Boolean) named(self, "Parrot#partyParrot"); }

    public static void parrotPartyParrot(net.minecraft.world.entity.animal.Parrot self, boolean value) { setNamed(self, "Parrot#partyParrot", value); }

    public static int witchUsingTime(net.minecraft.world.entity.monster.Witch self) { return (Integer) named(self, "Witch#usingTime"); }

    public static void witchUsingTime(net.minecraft.world.entity.monster.Witch self, int value) { setNamed(self, "Witch#usingTime", value); }

    /** Paper {@code Entity.pluginRemoved}: 플러그인이 {@code Entity#remove} 로 지웠는가. */
    public static boolean pluginRemoved(net.minecraft.world.entity.Entity self) { return (Boolean) named(self, "Entity#pluginRemoved"); }

    public static void pluginRemoved(net.minecraft.world.entity.Entity self, boolean value) { setNamed(self, "Entity#pluginRemoved", value); }

    public static boolean entityPersist(net.minecraft.world.entity.Entity self) { return (Boolean) named(self, "Entity#persist"); }

    public static void entityPersist(net.minecraft.world.entity.Entity self, boolean value) { setNamed(self, "Entity#persist", value); }

    public static long entityActivatedTick(net.minecraft.world.entity.Entity self) { return (Long) named(self, "Entity#activatedTick"); }

    public static void entityActivatedTick(net.minecraft.world.entity.Entity self, long value) { setNamed(self, "Entity#activatedTick", value); }

    public static boolean livingEntityDiscardFriction(net.minecraft.world.entity.LivingEntity self) { return (Boolean) named(self, "LivingEntity#discardFriction"); }

    public static void livingEntityDiscardFriction(net.minecraft.world.entity.LivingEntity self, boolean value) { setNamed(self, "LivingEntity#discardFriction", value); }

    /** {@code ArmorStand.handItems}(final): 손 2칸 — 몹과 같은 묶인 목록. */
    public static net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> armorStandHandItems(net.minecraft.world.entity.decoration.ArmorStand self) { return self.furnaceEquipmentField(0); }

    /** {@code ArmorStand.armorItems}(final): 방어구 4칸(발·다리·가슴·머리). */
    public static net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> armorStandArmorItems(net.minecraft.world.entity.decoration.ArmorStand self) { return self.furnaceEquipmentField(1); }

    /** Paper {@code ArmorStand.noTickPoseDirty}: 틱을 끈 거치대의 자세를 나중에 보내려는 표시 — 여기서는 자세가 곧 동기화 칸이라 밀린 자세가 없다(늘 거짓, 쓰기는 할 일 없음). */
    public static boolean armorStandNoTickPoseDirty(net.minecraft.world.entity.decoration.ArmorStand self) { return false; }

    public static void armorStandNoTickPoseDirty(net.minecraft.world.entity.decoration.ArmorStand self, boolean value) {}

    // 자세 필드 6개: 바닐라는 필드와 동기화 칸을 늘 함께 바꾸고 틱에서 칸 → 필드로 맞춘다 — 동기화 칸을 그대로 읽고 쓴다
    /** 바닐라 {@code Entity.entityData}(protected final) — 플러그인 하위 클래스(인형 플레이어)가 읽는다. */
    public static net.minecraft.network.syncher.SynchedEntityData entityData(net.minecraft.world.entity.Entity self) { return self.getEntityData(); }

    public static net.minecraft.core.Rotations armorStandHeadPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_HEAD_POSE); }

    public static void armorStandHeadPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_HEAD_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static net.minecraft.core.Rotations armorStandBodyPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_BODY_POSE); }

    public static void armorStandBodyPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_BODY_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static net.minecraft.core.Rotations armorStandLeftArmPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_LEFT_ARM_POSE); }

    public static void armorStandLeftArmPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_LEFT_ARM_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static net.minecraft.core.Rotations armorStandRightArmPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_RIGHT_ARM_POSE); }

    public static void armorStandRightArmPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_RIGHT_ARM_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static net.minecraft.core.Rotations armorStandLeftLegPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_LEFT_LEG_POSE); }

    public static void armorStandLeftLegPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_LEFT_LEG_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static net.minecraft.core.Rotations armorStandRightLegPose(net.minecraft.world.entity.decoration.ArmorStand self) { return self.getEntityData().get(net.minecraft.world.entity.decoration.ArmorStand.DATA_RIGHT_LEG_POSE); }

    public static void armorStandRightLegPose(net.minecraft.world.entity.decoration.ArmorStand self, net.minecraft.core.Rotations value) { self.getEntityData().set(net.minecraft.world.entity.decoration.ArmorStand.DATA_RIGHT_LEG_POSE, java.util.Objects.requireNonNull(value, "value")); }

    public static boolean armorStandCanTick(net.minecraft.world.entity.decoration.ArmorStand self) { return (Boolean) named(self, "ArmorStand#canTick"); }

    public static void armorStandCanTick(net.minecraft.world.entity.decoration.ArmorStand self, boolean value) { setNamed(self, "ArmorStand#canTick", value); }

    public static boolean armorStandCanMove(net.minecraft.world.entity.decoration.ArmorStand self) { return (Boolean) named(self, "ArmorStand#canMove"); }

    public static void armorStandCanMove(net.minecraft.world.entity.decoration.ArmorStand self, boolean value) { setNamed(self, "ArmorStand#canMove", value); }

    public static long armorStandLastHit(net.minecraft.world.entity.decoration.ArmorStand self) { return (Long) named(self, "ArmorStand#lastHit"); }

    public static void armorStandLastHit(net.minecraft.world.entity.decoration.ArmorStand self, long value) { setNamed(self, "ArmorStand#lastHit", value); }
    // 필드 짝 증명이 못 잡는 같은 이름 서버 필드: 서버 NamedFields 로 직접 연결
    public static boolean ageableMobAgeLocked(net.minecraft.world.entity.AgeableMob self) { return (Boolean) named(self, "AgeableMob#ageLocked"); }

    public static void ageableMobAgeLocked(net.minecraft.world.entity.AgeableMob self, boolean value) { setNamed(self, "AgeableMob#ageLocked", value); }

    public static boolean tadpoleAgeLocked(net.minecraft.world.entity.animal.frog.Tadpole self) { return (Boolean) named(self, "Tadpole#ageLocked"); }

    public static void tadpoleAgeLocked(net.minecraft.world.entity.animal.frog.Tadpole self, boolean value) { setNamed(self, "Tadpole#ageLocked", value); }

    public static int abstractHorseMaxDomestication(net.minecraft.world.entity.animal.horse.AbstractHorse self) { return (Integer) named(self, "AbstractHorse#maxDomestication"); }

    public static void abstractHorseMaxDomestication(net.minecraft.world.entity.animal.horse.AbstractHorse self, int value) { setNamed(self, "AbstractHorse#maxDomestication", value); }

    public static int pufferfishDeflateTimer(net.minecraft.world.entity.animal.Pufferfish self) { return (Integer) named(self, "Pufferfish#deflateTimer"); }

    public static void pufferfishDeflateTimer(net.minecraft.world.entity.animal.Pufferfish self, int value) { setNamed(self, "Pufferfish#deflateTimer", value); }

    public static boolean witherBossCanPortal(net.minecraft.world.entity.boss.wither.WitherBoss self) { return (Boolean) named(self, "WitherBoss#canPortal"); }

    public static void witherBossCanPortal(net.minecraft.world.entity.boss.wither.WitherBoss self, boolean value) { setNamed(self, "WitherBoss#canPortal", value); }

    public static boolean llamaDidSpit(net.minecraft.world.entity.animal.horse.Llama self) { return (Boolean) named(self, "Llama#didSpit"); }

    public static void llamaDidSpit(net.minecraft.world.entity.animal.horse.Llama self, boolean value) { setNamed(self, "Llama#didSpit", value); }

    public static int ironGolemOfferFlowerTick(net.minecraft.world.entity.animal.IronGolem self) { return (Integer) named(self, "IronGolem#offerFlowerTick"); }

    public static void ironGolemOfferFlowerTick(net.minecraft.world.entity.animal.IronGolem self, int value) { setNamed(self, "IronGolem#offerFlowerTick", value); }

    public static int ironGolemAttackAnimationTick(net.minecraft.world.entity.animal.IronGolem self) { return (Integer) named(self, "IronGolem#attackAnimationTick"); }

    public static void ironGolemAttackAnimationTick(net.minecraft.world.entity.animal.IronGolem self, int value) { setNamed(self, "IronGolem#attackAnimationTick", value); }

    public static int skeletonConversionTime(net.minecraft.world.entity.monster.Skeleton self) { return (Integer) named(self, "Skeleton#conversionTime"); }

    public static void skeletonConversionTime(net.minecraft.world.entity.monster.Skeleton self, int value) { setNamed(self, "Skeleton#conversionTime", value); }

    /** {@code AbstractMinecart.behavior}: 수레마다 하나인 움직임 부품. */
    public static net.minecraft.world.entity.vehicle.MinecartBehavior minecartBehavior(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return self.furnaceBehavior(); }

    public static double abstractMinecartDerailedX(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#derailedX"); }

    public static void abstractMinecartDerailedX(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#derailedX", value); }

    public static double abstractMinecartDerailedY(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#derailedY"); }

    public static void abstractMinecartDerailedY(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#derailedY", value); }

    public static double abstractMinecartDerailedZ(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#derailedZ"); }

    public static void abstractMinecartDerailedZ(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#derailedZ", value); }

    public static double abstractMinecartFlyingX(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#flyingX"); }

    public static void abstractMinecartFlyingX(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#flyingX", value); }

    public static double abstractMinecartFlyingY(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#flyingY"); }

    public static void abstractMinecartFlyingY(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#flyingY", value); }

    public static double abstractMinecartFlyingZ(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Double) named(self, "AbstractMinecart#flyingZ"); }

    public static void abstractMinecartFlyingZ(net.minecraft.world.entity.vehicle.AbstractMinecart self, double value) { setNamed(self, "AbstractMinecart#flyingZ", value); }

    public static boolean abstractMinecartSlowWhenEmpty(net.minecraft.world.entity.vehicle.AbstractMinecart self) { return (Boolean) named(self, "AbstractMinecart#slowWhenEmpty"); }

    public static void abstractMinecartSlowWhenEmpty(net.minecraft.world.entity.vehicle.AbstractMinecart self, boolean value) { setNamed(self, "AbstractMinecart#slowWhenEmpty", value); }

    public static boolean mobAware(net.minecraft.world.entity.Mob self) { return (Boolean) named(self, "Mob#aware"); }

    public static void mobAware(net.minecraft.world.entity.Mob self, boolean value) { setNamed(self, "Mob#aware", value); }

    public static java.util.UUID experienceOrbTriggerEntityId(net.minecraft.world.entity.ExperienceOrb self) { return (java.util.UUID) named(self, "ExperienceOrb#triggerEntityId"); }

    public static void experienceOrbTriggerEntityId(net.minecraft.world.entity.ExperienceOrb self, java.util.UUID value) { setNamed(self, "ExperienceOrb#triggerEntityId", value); }

    /** Paper {@code ExperienceOrb.spawnReason}: 서버는 같은 이름의 상수 문자열로 든다(NBT Paper.SpawnReason 과 같은 꼴). */
    public static org.bukkit.entity.ExperienceOrb.SpawnReason experienceOrbSpawnReason(net.minecraft.world.entity.ExperienceOrb self) {
        Object v = named(self, "ExperienceOrb#spawnReason");
        return v == null ? null : org.bukkit.entity.ExperienceOrb.SpawnReason.valueOf((String) v);
    }

    public static void experienceOrbSpawnReason(net.minecraft.world.entity.ExperienceOrb self, org.bukkit.entity.ExperienceOrb.SpawnReason value) {
        setNamed(self, "ExperienceOrb#spawnReason", value == null ? null : value.name());
    }

    public static int fireworkRocketEntityLife(net.minecraft.world.entity.projectile.FireworkRocketEntity self) { return (Integer) named(self, "FireworkRocketEntity#life"); }

    public static void fireworkRocketEntityLife(net.minecraft.world.entity.projectile.FireworkRocketEntity self, int value) { setNamed(self, "FireworkRocketEntity#life", value); }

    /** Paper {@code AbstractArrow.lastState}: 박힌 블록 상태(아직 박힌 적 없으면 null). */
    public static net.minecraft.world.level.block.state.BlockState abstractArrowLastState(net.minecraft.world.entity.projectile.AbstractArrow self) {
        int id = (Integer) named(self, "AbstractArrow#lastState");
        return id < 0 ? null : net.minecraft.world.level.block.Block.stateById(id);
    }

    public static void abstractArrowLastState(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.world.level.block.state.BlockState v) {
        setNamed(self, "AbstractArrow#lastState", v == null ? -1 : net.minecraft.world.level.block.Block.getId(v));
    }

    /** Paper {@code FallingBlockEntity.blockState}: 서버는 블록 상태 번호로 든다(필드 대입처럼 값만 — 보는 사람에게 다시 보내지 않는다). */
    public static net.minecraft.world.level.block.state.BlockState fallingBlockEntityBlockState(net.minecraft.world.entity.item.FallingBlockEntity self) {
        return net.minecraft.world.level.block.Block.stateById((Integer) named(self, "FallingBlockEntity#blockState"));
    }

    public static void fallingBlockEntityBlockState(net.minecraft.world.entity.item.FallingBlockEntity self, net.minecraft.world.level.block.state.BlockState value) {
        setNamed(self, "FallingBlockEntity#blockState", net.minecraft.world.level.block.Block.getId(java.util.Objects.requireNonNull(value, "blockState")));
    }

    // 낚시찌 Paper 조절 값·입질 타이머: 서버 낚시찌의 같은 이름 필드(lureSpeed 는 바닐라처럼 final — 읽기만)
    public static boolean fishingHookApplyLure(net.minecraft.world.entity.projectile.FishingHook self) { return (Boolean) named(self, "FishingHook#applyLure"); }

    public static void fishingHookApplyLure(net.minecraft.world.entity.projectile.FishingHook self, boolean value) { setNamed(self, "FishingHook#applyLure", value); }

    public static int fishingHookLureSpeed(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#lureSpeed"); }

    public static void fishingHookLureSpeed(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#lureSpeed", value); }

    /** {@code ItemEntity.frictionState}: 서버는 번호로 든다(0 NOT_SET, 1 FALSE, 2 TRUE). */
    public static net.kyori.adventure.util.TriState itemFriction(net.minecraft.world.entity.item.ItemEntity self) {
        return net.kyori.adventure.util.TriState.values()[(Integer) named(self, "ItemEntity#frictionState")];
    }

    public static void itemFriction(net.minecraft.world.entity.item.ItemEntity self, net.kyori.adventure.util.TriState value) { setNamed(self, "ItemEntity#frictionState", value.ordinal()); }

    private static final class DisplaySize {
        static final net.minecraft.network.syncher.EntityDataAccessor<Float> WIDTH = NmsEntityData.accessor(net.minecraft.world.entity.Display.class, "DATA_WIDTH_ID"),
                HEIGHT = NmsEntityData.accessor(net.minecraft.world.entity.Display.class, "DATA_HEIGHT_ID");
    }

    /** {@code MinecartSpawner.spawner}(final): {@code getSpawner()} 와 같은 보기. */
    public static net.minecraft.world.level.BaseSpawner cartSpawner(net.minecraft.world.entity.vehicle.MinecartSpawner self) { return self.getSpawner(); }

    /** {@code MinecartSpawner.ticker}(final): 수레 자리에서 스포너를 한 틱 돌린다. */
    public static Runnable cartSpawnerTicker(net.minecraft.world.entity.vehicle.MinecartSpawner self) {
        return self.furnacePaperValue("MinecartSpawner#ticker", () -> () -> self.getSpawner().serverTick((net.minecraft.server.level.ServerLevel) self.level(), self.blockPosition()));
    }

    public static float fishingHookMaxLureAngle(net.minecraft.world.entity.projectile.FishingHook self) { return (Float) named(self, "FishingHook#maxLureAngle"); }

    public static void fishingHookMaxLureAngle(net.minecraft.world.entity.projectile.FishingHook self, float value) { setNamed(self, "FishingHook#maxLureAngle", value); }

    public static int fishingHookMaxLureTime(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#maxLureTime"); }

    public static void fishingHookMaxLureTime(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#maxLureTime", value); }

    public static int fishingHookMaxWaitTime(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#maxWaitTime"); }

    public static void fishingHookMaxWaitTime(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#maxWaitTime", value); }

    public static float fishingHookMinLureAngle(net.minecraft.world.entity.projectile.FishingHook self) { return (Float) named(self, "FishingHook#minLureAngle"); }

    public static void fishingHookMinLureAngle(net.minecraft.world.entity.projectile.FishingHook self, float value) { setNamed(self, "FishingHook#minLureAngle", value); }

    public static int fishingHookMinLureTime(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#minLureTime"); }

    public static void fishingHookMinLureTime(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#minLureTime", value); }

    public static int fishingHookMinWaitTime(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#minWaitTime"); }

    public static void fishingHookMinWaitTime(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#minWaitTime", value); }

    public static boolean fishingHookRainInfluenced(net.minecraft.world.entity.projectile.FishingHook self) { return (Boolean) named(self, "FishingHook#rainInfluenced"); }

    public static void fishingHookRainInfluenced(net.minecraft.world.entity.projectile.FishingHook self, boolean value) { setNamed(self, "FishingHook#rainInfluenced", value); }

    public static boolean fishingHookSkyInfluenced(net.minecraft.world.entity.projectile.FishingHook self) { return (Boolean) named(self, "FishingHook#skyInfluenced"); }

    public static void fishingHookSkyInfluenced(net.minecraft.world.entity.projectile.FishingHook self, boolean value) { setNamed(self, "FishingHook#skyInfluenced", value); }

    public static int fishingHookTimeUntilHooked(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#timeUntilHooked"); }

    public static void fishingHookTimeUntilHooked(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#timeUntilHooked", value); }

    public static int fishingHookTimeUntilLured(net.minecraft.world.entity.projectile.FishingHook self) { return (Integer) named(self, "FishingHook#timeUntilLured"); }

    public static void fishingHookTimeUntilLured(net.minecraft.world.entity.projectile.FishingHook self, int value) { setNamed(self, "FishingHook#timeUntilLured", value); }

    /** Paper {@code FishingHook.hookedIn}: 걸린 엔티티(서버 값의 UUID 를 레벨에서 찾는다 — 없거나 월드 밖이면 null). */
    public static net.minecraft.world.entity.Entity fishingHookHookedIn(net.minecraft.world.entity.projectile.FishingHook self) {
        net.minecraft.world.entity.Entity[] held = new net.minecraft.world.entity.Entity[1];
        if (self.furnaceDetachedRef("FishingHook#hookedIn", held)) return held[0];   // 월드 밖: 넣은 객체 그대로(Paper 필드)
        java.util.UUID id = (java.util.UUID) self.furnaceField("FishingHook#hookedIn", EntityField.HOOKED_IN);
        if (id == null) return null;
        return self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getEntity(id) : null;
    }

    /** {@code hookedIn} 쓰기: 바닐라 대입처럼 서버 값만 바꾼다(서버가 그 region 에서 못 찾는 엔티티는 null 이 된다). null 은 비움. 월드 밖이면 객체도 기억한다. */
    public static void fishingHookHookedIn(net.minecraft.world.entity.projectile.FishingHook self, net.minecraft.world.entity.Entity value) {
        self.furnaceSetField("FishingHook#hookedIn", EntityField.HOOKED_IN, value == null ? new java.util.UUID(0L, 0L) : value.getUUID());
        self.furnaceRememberDetachedRef("FishingHook#hookedIn", value);
    }

    /** Paper {@code FireworkRocketEntity.attachedToEntity}: 붙은 생물(서버 값의 UUID 를 레벨에서 찾는다 — 없으면 null). */
    public static net.minecraft.world.entity.LivingEntity fireworkRocketEntityAttachedToEntity(net.minecraft.world.entity.projectile.FireworkRocketEntity self) {
        net.minecraft.world.entity.Entity[] held = new net.minecraft.world.entity.Entity[1];
        if (self.furnaceDetachedRef("FireworkRocketEntity#attachedToEntity", held)) return (net.minecraft.world.entity.LivingEntity) held[0];
        java.util.UUID id = (java.util.UUID) self.furnaceField("FireworkRocketEntity#attachedToEntity", EntityField.FIREWORK_ATTACHED_TO);
        if (id == null) return null;
        return self.level() instanceof net.minecraft.server.level.ServerLevel l && l.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity le ? le : null;
    }

    /** {@code attachedToEntity} 쓰기: 바닐라 대입처럼 서버 값만(동기화 값은 Paper 몸통이 따로 쓴다). null 은 뗌. */
    public static void fireworkRocketEntityAttachedToEntity(net.minecraft.world.entity.projectile.FireworkRocketEntity self, net.minecraft.world.entity.LivingEntity value) {
        self.furnaceSetField("FireworkRocketEntity#attachedToEntity", EntityField.FIREWORK_ATTACHED_TO, value == null ? new java.util.UUID(0L, 0L) : value.getUUID());
        self.furnaceRememberDetachedRef("FireworkRocketEntity#attachedToEntity", value);
    }

    public static boolean patrolling(net.minecraft.world.entity.monster.PatrollingMonster self) { return (Boolean) named(self, "Raider#patrolling"); }

    public static void patrolling(net.minecraft.world.entity.monster.PatrollingMonster self, boolean value) { setNamed(self, "Raider#patrolling", value); }

    public static boolean patrolLeader(net.minecraft.world.entity.monster.PatrollingMonster self) { return (Boolean) named(self, "Raider#patrolLeader"); }

    public static void patrolLeader(net.minecraft.world.entity.monster.PatrollingMonster self, boolean value) { setNamed(self, "Raider#patrolLeader", value); }

    /** Paper {@code PatrollingMonster.patrolTarget}: 순찰 목표 칸(없으면 null). */
    public static net.minecraft.core.BlockPos patrolTarget(net.minecraft.world.entity.monster.PatrollingMonster self) {
        int[] p = (int[]) self.furnaceField("PatrollingMonster#patrolTarget", EntityField.PATROL_TARGET);
        return p == null ? null : new net.minecraft.core.BlockPos(p[0], p[1], p[2]);
    }

    public static void patrolTarget(net.minecraft.world.entity.monster.PatrollingMonster self, net.minecraft.core.BlockPos value) {
        self.furnaceSetField("PatrollingMonster#patrolTarget", EntityField.PATROL_TARGET, value == null ? new int[0] : new int[] {value.getX(), value.getY(), value.getZ()});
    }

    /** Paper {@code PathfinderMob.movingTarget}: 칸 찾아가기 목표(MoveToBlockGoal)가 정한 칸(없으면 null). */
    public static net.minecraft.core.BlockPos movingTarget(net.minecraft.world.entity.PathfinderMob self) {
        int[] p = (int[]) self.furnaceField("PathfinderMob#movingTarget", EntityField.MOVING_TARGET);
        return p == null ? null : new net.minecraft.core.BlockPos(p[0], p[1], p[2]);
    }

    public static void movingTarget(net.minecraft.world.entity.PathfinderMob self, net.minecraft.core.BlockPos value) {
        self.furnaceSetField("PathfinderMob#movingTarget", EntityField.MOVING_TARGET, value == null ? new int[0] : new int[] {value.getX(), value.getY(), value.getZ()});
    }

    /**
     * Paper {@code Mob.goalFloat}: 설정 {@code spawner-nerfed-mobs-should-jump} 가 켜졌을 때만 뜨기 목표 생성자가 넣고, 의식 없는(aware=false) 몹의 틱이 쓴다.
     * Furnace 에는 그 설정이 없어(늘 꺼짐) Paper 의 꺼진 값인 null 이다. 넣는 것은 서버 틱이 읽지 않으므로 던진다.
     */
    public static net.minecraft.world.entity.ai.goal.FloatGoal goalFloat(net.minecraft.world.entity.Mob self) { return null; }

    public static void goalFloat(net.minecraft.world.entity.Mob self, net.minecraft.world.entity.ai.goal.FloatGoal value) {
        if (value != null) throw new UnsupportedNmsCall("Mob#goalFloat", "spawner-nerfed-mobs-should-jump is not a Furnace setting - unaware mobs do not run a float goal");
    }

    // ------------------------------------------------------------------ 서버 플레이어 값(2026-12-22, 서버 PlayerNamedFields 표)

    /** {@code Player.lastLevelUpTime}: 마지막 레벨업 소리의 tickCount. */
    public static int lastLevelUpTime(net.minecraft.world.entity.player.Player self) { return (Integer) named(self, "Player#lastLevelUpTime"); }

    public static void lastLevelUpTime(net.minecraft.world.entity.player.Player self, int value) { setNamed(self, "Player#lastLevelUpTime", value); }

    /** {@code Player.enchantmentSeed}: 마법 부여대 씨앗. */
    public static int enchantmentSeed(net.minecraft.world.entity.player.Player self) { return (Integer) named(self, "Player#enchantmentSeed"); }

    public static void enchantmentSeed(net.minecraft.world.entity.player.Player self, int value) { setNamed(self, "Player#enchantmentSeed", value); }

    /** {@code PrimedTnt.usedPortal}: 포털로 건너온 TNT(터질 때 네더 포털을 부수지 않는다). */
    public static boolean tntUsedPortal(net.minecraft.world.entity.item.PrimedTnt self) { return (Boolean) named(self, "PrimedTnt#usedPortal"); }

    public static void tntUsedPortal(net.minecraft.world.entity.item.PrimedTnt self, boolean value) { setNamed(self, "PrimedTnt#usedPortal", value); }

    /** {@code Player.timeEntitySatOnShoulder}: 어깨에 앉힌 게임 시각. */
    public static long timeEntitySatOnShoulder(net.minecraft.world.entity.player.Player self) { return (Long) named(self, "Player#timeEntitySatOnShoulder"); }

    public static void timeEntitySatOnShoulder(net.minecraft.world.entity.player.Player self, long value) { setNamed(self, "Player#timeEntitySatOnShoulder", value); }

    /** {@code Player.hurtDir}: 마지막 피격 방향(도). */
    public static float hurtDir(net.minecraft.world.entity.player.Player self) { return (Float) named(self, "Player#hurtDir"); }

    public static void hurtDir(net.minecraft.world.entity.player.Player self, float value) { setNamed(self, "Player#hurtDir", value); }

    /** {@code Player.fauxSleeping}: Paper 잠 무시. */
    public static boolean fauxSleeping(net.minecraft.world.entity.player.Player self) { return (Boolean) named(self, "Player#fauxSleeping"); }

    public static void fauxSleeping(net.minecraft.world.entity.player.Player self, boolean value) { setNamed(self, "Player#fauxSleeping", value); }

    /** {@code Player.takeXpDelay}: 경험치 줍기 대기. */
    public static int takeXpDelay(net.minecraft.world.entity.player.Player self) { return (Integer) named(self, "Player#takeXpDelay"); }

    public static void takeXpDelay(net.minecraft.world.entity.player.Player self, int value) { setNamed(self, "Player#takeXpDelay", value); }

    /** {@code Player.ignoreFallDamageFromCurrentImpulse}: 돌풍 낙하 무시. */
    public static boolean ignoreFallDamageFromCurrentImpulse(net.minecraft.world.entity.player.Player self) { return (Boolean) named(self, "Player#ignoreFallDamageFromCurrentImpulse"); }

    public static void ignoreFallDamageFromCurrentImpulse(net.minecraft.world.entity.player.Player self, boolean value) { setNamed(self, "Player#ignoreFallDamageFromCurrentImpulse", value); }

    /** {@code Player.currentImpulseContextResetGraceTime}: 돌풍 문맥 유예 틱. */
    public static int currentImpulseContextResetGraceTime(net.minecraft.world.entity.player.Player self) { return (Integer) named(self, "Player#currentImpulseContextResetGraceTime"); }

    public static void currentImpulseContextResetGraceTime(net.minecraft.world.entity.player.Player self, int value) { setNamed(self, "Player#currentImpulseContextResetGraceTime", value); }

    /** {@code Player.lastDeathLocation}: 마지막으로 죽은 자리(없으면 빈 값). */
    public static java.util.Optional<net.minecraft.core.GlobalPos> lastDeathLocation(net.minecraft.world.entity.player.Player self) {
        return java.util.Optional.ofNullable((org.domi.furnace.api.world.GlobalPos) named(self, "Player#lastDeathLocation")).map(net.minecraft.core.GlobalPos::fromFurnace);
    }

    public static void lastDeathLocation(net.minecraft.world.entity.player.Player self, java.util.Optional<net.minecraft.core.GlobalPos> value) {
        setNamed(self, "Player#lastDeathLocation", value.map(net.minecraft.core.GlobalPos::furnace).orElse(null));
    }

    /** {@code ServerPlayer.enteredNetherPosition}: 네더에 들어갈 때의 오버월드 자리(없으면 null). */
    public static net.minecraft.world.phys.Vec3 enteredNetherPosition(net.minecraft.server.level.ServerPlayer self) {
        return vec((double[]) named(self, "ServerPlayer#enteredNetherPosition"));
    }

    public static void enteredNetherPosition(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.phys.Vec3 value) {
        setNamed(self, "ServerPlayer#enteredNetherPosition", value == null ? null : new double[] {value.x, value.y, value.z});
    }

    // 플레이어 자체 값(2026-12-22): 서버의 PlayerNamedFields 표
    /** {@code ServerPlayer.lastClientInput}: 클라이언트가 마지막으로 알린 누른 키(서버는 비트로 든다). */
    public static net.minecraft.world.entity.player.Input lastClientInput(net.minecraft.server.level.ServerPlayer self) {
        int k = (Integer) named(self, "ServerPlayer#lastClientInput");
        return new net.minecraft.world.entity.player.Input((k & 1) != 0, (k & 2) != 0, (k & 4) != 0, (k & 8) != 0, (k & 16) != 0, (k & 32) != 0, (k & 64) != 0);
    }

    public static void lastClientInput(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.entity.player.Input v) {
        setNamed(self, "ServerPlayer#lastClientInput", (v.forward() ? 1 : 0) | (v.backward() ? 2 : 0) | (v.left() ? 4 : 0) | (v.right() ? 8 : 0)
                | (v.jump() ? 16 : 0) | (v.shift() ? 32 : 0) | (v.sprint() ? 64 : 0));
    }

    /** {@code ServerPlayer.enderPearls}: 던져 놓은 진주 집합의 살아 있는 보기. */
    public static java.util.Set<net.minecraft.world.entity.projectile.ThrownEnderpearl> enderPearls(net.minecraft.server.level.ServerPlayer self) { return new NmsEnderPearlsView(self); }

    /** Paper {@code AbstractMinecart.frictionState}. */
    public static net.kyori.adventure.util.TriState minecartFrictionState(net.minecraft.world.entity.vehicle.AbstractMinecart self) {
        return net.kyori.adventure.util.TriState.values()[(Integer) named(self, "AbstractMinecart#frictionState")];
    }

    public static void minecartFrictionState(net.minecraft.world.entity.vehicle.AbstractMinecart self, net.kyori.adventure.util.TriState value) {
        setNamed(self, "AbstractMinecart#frictionState", value.ordinal());
    }

    public static boolean wasUnderwater(net.minecraft.world.entity.player.Player self) { return (Boolean) named(self, "Player#wasUnderwater"); }

    public static void wasUnderwater(net.minecraft.world.entity.player.Player self, boolean value) { setNamed(self, "Player#wasUnderwater", value); }

    public static boolean reducedDebugInfo(net.minecraft.world.entity.player.Player self) { return (Boolean) named(self, "Player#reducedDebugInfo"); }

    public static void reducedDebugInfo(net.minecraft.world.entity.player.Player self, boolean value) { setNamed(self, "Player#reducedDebugInfo", value); }

    /** {@code Player.flyingFallDamage}: 서버는 정하지 않음을 null 로 든다. */
    public static net.kyori.adventure.util.TriState flyingFallDamage(net.minecraft.world.entity.player.Player self) {
        return net.kyori.adventure.util.TriState.byBoolean((Boolean) named(self, "Player#flyingFallDamage"));
    }

    public static void flyingFallDamage(net.minecraft.world.entity.player.Player self, net.kyori.adventure.util.TriState value) { setNamed(self, "Player#flyingFallDamage", value.toBoolean()); }

    /** {@code Player.currentExplosionCause}: 서버 값의 UUID 를 레벨에서 찾는다(없거나 월드 밖이면 null). */
    public static net.minecraft.world.entity.Entity currentExplosionCause(net.minecraft.world.entity.player.Player self) {
        net.minecraft.world.entity.Entity[] held = new net.minecraft.world.entity.Entity[1];
        if (self.furnaceDetachedRef("Player#currentExplosionCause", held)) return held[0];
        return named(self, "Player#currentExplosionCause") instanceof java.util.UUID id && self.level() instanceof net.minecraft.server.level.ServerLevel l ? l.getEntity(id) : null;
    }

    public static void currentExplosionCause(net.minecraft.world.entity.player.Player self, net.minecraft.world.entity.Entity value) {
        setNamed(self, "Player#currentExplosionCause", value == null ? null : value.getUUID());
        self.furnaceRememberDetachedRef("Player#currentExplosionCause", value);
    }

    public static net.minecraft.world.phys.Vec3 currentImpulseImpactPos(net.minecraft.world.entity.player.Player self) { return vec((double[]) named(self, "Player#currentImpulseImpactPos")); }

    public static void currentImpulseImpactPos(net.minecraft.world.entity.player.Player self, net.minecraft.world.phys.Vec3 value) { setNamed(self, "Player#currentImpulseImpactPos", doubles(value)); }

    public static net.minecraft.world.phys.Vec3 lastKnownClientMovement(net.minecraft.server.level.ServerPlayer self) { return vec((double[]) named(self, "ServerPlayer#lastKnownClientMovement")); }

    public static void lastKnownClientMovement(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.phys.Vec3 value) { setNamed(self, "ServerPlayer#lastKnownClientMovement", doubles(value)); }

    public static net.minecraft.world.phys.Vec3 levitationStartPos(net.minecraft.server.level.ServerPlayer self) { return vec((double[]) named(self, "ServerPlayer#levitationStartPos")); }

    public static void levitationStartPos(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.phys.Vec3 value) { setNamed(self, "ServerPlayer#levitationStartPos", doubles(value)); }

    public static net.minecraft.world.phys.Vec3 startingToFallPosition(net.minecraft.server.level.ServerPlayer self) { return vec((double[]) named(self, "ServerPlayer#startingToFallPosition")); }

    public static void startingToFallPosition(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.phys.Vec3 value) { setNamed(self, "ServerPlayer#startingToFallPosition", doubles(value)); }

    public static net.minecraft.world.phys.Vec3 enteredLavaOnVehiclePosition(net.minecraft.server.level.ServerPlayer self) { return vec((double[]) named(self, "ServerPlayer#enteredLavaOnVehiclePosition")); }

    public static void enteredLavaOnVehiclePosition(net.minecraft.server.level.ServerPlayer self, net.minecraft.world.phys.Vec3 value) { setNamed(self, "ServerPlayer#enteredLavaOnVehiclePosition", doubles(value)); }

    private static double[] doubles(net.minecraft.world.phys.Vec3 v) { return v == null ? null : new double[] {v.x, v.y, v.z}; }

    private static net.minecraft.world.phys.Vec3 vec(double[] v) { return v == null ? null : new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]); }

    /** {@code LivingEntity.attackStrengthTicker}: 플레이어만 바닐라가 올리고 지운다. 다른 생물은 아무도 바꾸지 않는 칸이라 쓴 값 그대로(처음 0). */
    public static int attackStrengthTicker(net.minecraft.world.entity.LivingEntity self) {
        if (self instanceof net.minecraft.world.entity.player.Player) return (Integer) named(self, "LivingEntity#attackStrengthTicker");
        return self.furnacePaperValue("LivingEntity#attackStrengthTicker") instanceof Integer i ? i : 0;
    }

    public static void attackStrengthTicker(net.minecraft.world.entity.LivingEntity self, int value) {
        if (self instanceof net.minecraft.world.entity.player.Player) setNamed(self, "LivingEntity#attackStrengthTicker", value);
        else self.furnaceSetPaperValue("LivingEntity#attackStrengthTicker", value);
    }

    /** {@code Entity.stuckSpeedMultiplier}: 다음 이동에 걸리는 느려짐(거미줄 등). 접속한 플레이어는 서버가 들지 않아 UnsupportedNmsCall. */
    public static net.minecraft.world.phys.Vec3 stuckSpeedMultiplier(net.minecraft.world.entity.Entity self) { return vec((double[]) named(self, "Entity#stuckSpeedMultiplier")); }

    public static void stuckSpeedMultiplier(net.minecraft.world.entity.Entity self, net.minecraft.world.phys.Vec3 value) {
        setNamed(self, "Entity#stuckSpeedMultiplier", new double[] {value.x, value.y, value.z});
    }

    /** {@code Villager#refreshBrain(level)}: 서버 주민의 두뇌를 다시 만든다. */
    @org.domi.furnace.compat.nms.link.LinkTarget(check = "api", mutates = true)
    public static void refreshVillagerBrain(Object self, net.minecraft.server.level.ServerLevel level) {
        ((net.minecraft.world.entity.Entity) self).furnaceMobCall("Villager#refreshBrain", "refreshBrain", 0, false, false);
    }
}
