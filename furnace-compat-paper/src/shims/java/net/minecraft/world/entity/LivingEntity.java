package net.minecraft.world.entity;

import org.bukkit.craftbukkit.entity.CraftLivingEntity;

/** 살아 있는 엔티티 shim(Mojang 이름, H6 최소 표면). 체력 읽기·쓰기는 Furnace 엔티티 API 로 간다. */
class LivingEntity {

    @Override
    public CraftLivingEntity getBukkitEntity() { return (CraftLivingEntity) super.getBukkitEntity(); }

    public float getHealth() { return (float) getBukkitEntity().getHealth(); }

    public float getMaxHealth() { return (float) getBukkitEntity().getMaxHealth(); }

    /** 걷기 애니메이션 상태(한 번 만든다 — 바닐라 {@code walkAnimation} 필드처럼 같은 객체). */
    private volatile net.minecraft.world.entity.WalkAnimationState furnaceWalk;

    /**
     * 호환 모듈 전용(필드 리다이렉트 {@code walkAnimation}): 서버 생물의 걷기 애니메이션 상태에 묶인 보기. 접속한 플레이어는 서버가 이 상태를 한 번도 갱신하지 않으므로
     * (바닐라 ServerPlayer 도 같다) 바닐라 그대로의 제 객체다. 월드 밖 생물은 보기의 호출이 UnsupportedNmsCall.
     */
    public net.minecraft.world.entity.WalkAnimationState furnaceWalkField() {
        var w = furnaceWalk;
        if (w == null) {
            synchronized (this) {
                w = furnaceWalk;
                if (w == null) furnaceWalk = w = furnaceIsConnectedPlayer() ? new net.minecraft.world.entity.WalkAnimationState() : new org.domi.furnace.compat.nms.NmsLinkedWalkAnimation(this);
            }
        }
        return w;
    }

    /** 바닐라 {@code calculateEntityAnimation}: 서버 생물이 지난 틱 이후 움직인 거리로 걷기 애니메이션을 갱신한다(접속한 플레이어는 서버 플레이어 모션의 틱 시작 자리와의 거리). */
    public void calculateEntityAnimation(boolean flying) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#calculateEntityAnimation");
        if (furnaceIsConnectedPlayer()) {
            // 접속한 플레이어: 서버 플레이어 모션의 틱 시작 자리(xo·yo·zo)와 지금 자리의 거리로 제 상태를 갱신한다(바닐라 식 그대로)
            double dx = getX() - (Double) furnaceField("LivingEntity#calculateEntityAnimation", org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_X);
            double dy = flying ? getY() - (Double) furnaceField("LivingEntity#calculateEntityAnimation", org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_Y) : 0.0;
            double dz = getZ() - (Double) furnaceField("LivingEntity#calculateEntityAnimation", org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_Z);
            updateWalkAnimation((float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            return;
        }
        furnaceWalkEdit("LivingEntity#calculateEntityAnimation", "calc", flying ? 1.0F : 0.0F, 0.0F);
    }

    /** 바닐라 {@code updateWalkAnimation}: 서버 생물은 그 종류의 식(낙타·개구리 포함)으로, 접속한 플레이어는 기본 식(min(거리×4, 1), 0.4)으로 제 상태를 갱신한다. */
    protected void updateWalkAnimation(float distance) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#updateWalkAnimation");
        if (furnaceIsConnectedPlayer()) furnaceWalkField().update(Math.min(distance * 4.0F, 1.0F), 0.4F, 1.0F);
        else furnaceWalkEdit("LivingEntity#updateWalkAnimation", "updateWalk", distance, 0.0F);
    }

    /**
     * 바닐라처럼 0 과 최대 체력 사이로 자른다(NaN 은 Paper 처럼 최대 체력). Bukkit 의 {@code setHealth(0)} 과 달리 0 이어도 {@link #die} 를 부르지 않는다 —
     * 월드에 있는 엔티티는 값만 바뀌고, 죽음 처리는 부르는 쪽이 {@code die} 로 한다(바닐라 {@code handleEntityEvent(3)} 이 그렇게 한다).
     */
    public void setHealth(float health) {
        float max = getMaxHealth();
        if (Float.isNaN(health)) health = max;
        if (health <= 0.0F && furnaceHandleOrNull() != null && !furnaceOutsideWorld()) {
            org.domi.furnace.compat.nms.NmsEntityFields.setNamed(this, "LivingEntity#health", 0.0F);
            return;
        }
        getBukkitEntity().setHealth(Math.max(0f, Math.min(health, max)));
    }

    /**
     * 바닐라 {@code LivingEntity#getAttribute(Holder)}: 이 엔티티의 그 속성(가지지 않으면 null). 서버의 그 엔티티 속성을 보는 shim 이다 —
     * 주인 스레드면 곧바로 읽고 쓰고, 다른 스레드의 쓰기는 주인 스레드로 넘긴다(NMS shim 3번 묶음, {@link net.minecraft.world.entity.ai.attributes.AttributeInstance}).
     */
    public net.minecraft.world.entity.ai.attributes.AttributeInstance getAttribute(
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        // 월드에 넣기 전 엔티티(플러그인 하위 클래스 생성자 등)는 세션 위 기록 상태를 본다 — Paper 처럼 속성을 읽고 쓰고, 쓰기는 넣을 때 재생된다
        if (getBukkitEntity().furnaceHandle() instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stateNow().orElse(null) instanceof org.domi.furnace.api.entity.LivingEntityState st)
            return net.minecraft.world.entity.ai.attributes.AttributeInstance.furnaceOfDetached(this, st, attribute);
        return net.minecraft.world.entity.ai.attributes.AttributeInstance.furnaceOf(this,
                (org.domi.furnace.api.entity.LivingEntity) getBukkitEntity().furnaceHandle(), attribute);
    }

    /** 바닐라 getAttributes: 이 엔티티의 속성 모음(서버의 그 엔티티 속성을 보는 보기). */
    public net.minecraft.world.entity.ai.attributes.AttributeMap getAttributes() {
        return net.minecraft.world.entity.ai.attributes.AttributeMap.furnaceOf(this);
    }

    private java.util.Map<net.minecraft.world.item.enchantment.Enchantment, java.util.Set<net.minecraft.world.item.enchantment.effects.EnchantmentLocationBasedEffect>>[] furnaceActiveEnchantments;

    /** 바닐라 activeLocationDependentEnchantments: 그 칸의, 위치에 따라 켜져 있는 마법 부여 효과(서버가 돌리는 영혼 가속·차가운 걸음은 신발 칸). */
    public java.util.Map<net.minecraft.world.item.enchantment.Enchantment, java.util.Set<net.minecraft.world.item.enchantment.effects.EnchantmentLocationBasedEffect>> activeLocationDependentEnchantments(EquipmentSlot slot) {
        if (furnaceActiveEnchantments == null) furnaceActiveEnchantments = org.domi.furnace.compat.nms.NmsLocationEnchantments.slots();
        return furnaceActiveEnchantments[slot.ordinal()] = org.domi.furnace.compat.nms.NmsLocationEnchantments.refresh(this, slot, furnaceActiveEnchantments[slot.ordinal()]);
    }

    /** 바닐라: 그 속성의 값. 가지지 않으면 IllegalArgumentException("Can't find attribute " + 이름) — 바닐라 AttributeSupplier 와 같다. */
    public double getAttributeValue(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return need(attribute).getValue();
    }

    /** 바닐라: 그 속성의 기본값(수정자를 뺀 값). 가지지 않으면 {@link #getAttributeValue} 와 같은 예외. */
    public double getAttributeBaseValue(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return need(attribute).getBaseValue();
    }

    private net.minecraft.world.entity.ai.attributes.AttributeInstance need(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        var i = getAttribute(attribute);
        if (i == null) throw new IllegalArgumentException("Can't find attribute " + attribute.getRegisteredName());
        return i;
    }

    private org.domi.furnace.api.entity.LivingEntity furnaceLiving() { return (org.domi.furnace.api.entity.LivingEntity) getBukkitEntity().furnaceHandle(); }

    // ---- 상태 효과(NmsEffects: 몹은 소유 스레드, 플레이어는 PlayerVitals). 읽은 MobEffectInstance 는 사본이다.

    /** 바닐라 getEffect: 그 효과의 사본(없으면 null). 숨은 효과는 담기지 않는다. */
    public net.minecraft.world.effect.MobEffectInstance getEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.get(furnaceLiving(), effect);
    }

    public boolean hasEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) { return getEffect(effect) != null; }

    /** 바닐라 getActiveEffects: 걸린 효과들의 사본(걸린 순서). */
    public java.util.Collection<net.minecraft.world.effect.MobEffectInstance> getActiveEffects() { return org.domi.furnace.compat.nms.NmsMobEffectOps.list(furnaceLiving()); }

    public java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, net.minecraft.world.effect.MobEffectInstance> getActiveEffectsMap() {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.map(furnaceLiving());
    }

    /** 바닐라 addEffect: 서버가 바닐라 규칙(더 센 쪽·숨은 효과)으로 건다. 소유 스레드가 아닌 쓰기는 넘기고 true 를 돌려준다. */
    public final boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect) { return org.domi.furnace.compat.nms.NmsMobEffectOps.add(furnaceLiving(), effect); }

    /** 바닐라 addEffect(효과, 준 엔티티): 준 엔티티는 효과 변경 발전 과제의 출처로만 쓰여 지금은 무시한다. */
    public boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect, Entity source) { return addEffect(effect); }

    public boolean removeEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.remove(furnaceLiving(), effect);
    }

    public boolean removeAllEffects() { return org.domi.furnace.compat.nms.NmsMobEffectOps.removeAll(furnaceLiving()); }

    /** Paper addEffect(효과, 원인): 그 원인으로 EntityPotionEffectEvent 를 낸다. 소유 스레드가 아닌 쓰기는 넘기고 true. */
    public boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.add(furnaceLiving(), effect, org.domi.furnace.compat.nms.NmsMobEffectOps.cause(cause));
    }

    /** Paper addEffect(효과, 준 엔티티, 원인): 준 엔티티는 {@link #addEffect(net.minecraft.world.effect.MobEffectInstance, Entity)} 처럼 무시한다. */
    public boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect, Entity source, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        return addEffect(effect, cause);
    }

    /** Paper removeEffect(종류, 원인). */
    public boolean removeEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.remove(furnaceLiving(), effect, org.domi.furnace.compat.nms.NmsMobEffectOps.cause(cause));
    }

    /** Paper removeAllEffects(원인): 하나라도 있었으면 true. */
    public boolean removeAllEffects(org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        return org.domi.furnace.compat.nms.NmsMobEffectOps.removeAll(furnaceLiving(), org.domi.furnace.compat.nms.NmsMobEffectOps.cause(cause));
    }

    /**
     * 바닐라 {@code LivingEntity#getItemInHand}: 그 손의 스택 객체 — {@link #getItemBySlot} 의 주 손·보조 손 칸과 같다(몹은 손 목록, 그 밖의 월드의 생물은
     * 서버 장비 칸에 묶인 보기). 접속한 플레이어는 ServerPlayer 가 덮는다.
     */
    public net.minecraft.world.item.ItemStack getItemInHand(net.minecraft.world.InteractionHand hand) {
        return getItemBySlot(hand == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
    }

    /**
     * 바닐라 {@code LivingEntity#getItemBySlot}: 그 장비 칸의 스택. 몹은 {@code handItems}·{@code armorItems}·{@code bodyArmorItem} 과 같은 칸의 살아 있는
     * 보기(월드 밖이면 제 칸, 월드 안이면 서버 칸에 되쓴다). 몹이 아닌 월드의 생물(갑옷 거치대 등)도 서버 장비 칸에 묶인 보기다. 플레이어는 ServerPlayer 가 덮는다.
     */
    public net.minecraft.world.item.ItemStack getItemBySlot(EquipmentSlot slot) {
        if (this instanceof Mob m) {
            // switch 를 쓰지 않는다: enum switch 는 합성 클래스 LivingEntity$1 을 만들어 Paper 의 LivingEntity$1(익명 Function)과 서명 관문에서 부딪친다
            if (slot == EquipmentSlot.BODY) return m.furnaceBodyArmorRead();
            return m.furnaceEquipmentField(slot.getType() == EquipmentSlot.Type.HAND ? 0 : 1).get(slot.getIndex());
        }
        if (this instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return slot == EquipmentSlot.BODY ? net.minecraft.world.item.ItemStack.EMPTY : furnaceEquipmentField(slot.getType() == EquipmentSlot.Type.HAND ? 0 : 1).get(slot.getIndex());
        }
        if (furnaceHandleOrNull() == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LivingEntity#getItemBySlot", "this living entity is not in a world yet");
        }
        String name = slot.name().toLowerCase(java.util.Locale.ROOT);
        return net.minecraft.world.item.ItemStack.liveContainerSlot((expect, next) -> furnaceEquipmentCall("LivingEntity#setItemSlot", st -> {
            if (!st.equipment(name).equals(expect)) return false;
            st.setEquipment(name, next, true);
            return true;
        }), furnaceEquipmentCall("LivingEntity#getItemBySlot", st -> st.equipment(name)));
    }

    /** 바닐라 {@code LivingEntity#getMainHandItem}: 주 손의 스택({@link #getItemInHand} 와 같은 범위 — 접속한 플레이어는 손 칸의 살아 있는 보기). */
    public net.minecraft.world.item.ItemStack getMainHandItem() { return getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND); }

    /** 바닐라 {@code LivingEntity#getOffhandItem}: 보조 손의 스택({@link #getItemInHand} 와 같은 범위). */
    public net.minecraft.world.item.ItemStack getOffhandItem() { return getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND); }

    /** 바닐라 {@code LivingEntity#setItemInHand}: 그 객체를 손에 둔다(몹은 손 목록의 그 칸, 그 밖의 월드의 생물은 서버 장비 칸). 접속한 플레이어는 ServerPlayer 가 덮는다. */
    public void setItemInHand(net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
        java.util.Objects.requireNonNull(stack, "stack");
        boolean main = hand == net.minecraft.world.InteractionHand.MAIN_HAND;
        if (this instanceof Mob || this instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            furnaceEquipmentField(0).set(main ? 0 : 1, stack);
            return;
        }
        if (furnaceHandleOrNull() == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LivingEntity#setItemInHand", "this living entity is not in a world yet");
        }
        String name = main ? "mainhand" : "offhand";
        furnaceEquipmentCall("LivingEntity#setItemInHand", st -> {
            st.setEquipment(name, stack.furnaceValue(), true);
            return true;
        });
    }

    /** 장비 목록 보기(0 손 2칸·1 방어구 4칸·2 동물 갑옷 — 한 번 만든다, 바닐라처럼 같은 객체). 몹·갑옷 거치대만 쓴다. */
    private volatile org.domi.furnace.compat.nms.NmsLinkedEquipment furnaceHandItemsView, furnaceArmorItemsView, furnaceBodyItemView;

    /** 호환 모듈 전용(필드 리다이렉트 {@code handItems}·{@code armorItems}·{@code bodyArmorItem}): 서버 엔티티의 장비 칸에 묶인 목록(which — 0 손·1 방어구·2 동물 갑옷). */
    public org.domi.furnace.compat.nms.NmsLinkedEquipment furnaceEquipmentField(int which) {
        var v = which == 0 ? furnaceHandItemsView : which == 1 ? furnaceArmorItemsView : furnaceBodyItemView;
        if (v != null) return v;
        synchronized (this) {
            v = which == 0 ? furnaceHandItemsView : which == 1 ? furnaceArmorItemsView : furnaceBodyItemView;
            if (v != null) return v;
            if (which == 0) return furnaceHandItemsView = new org.domi.furnace.compat.nms.NmsLinkedEquipment(this, org.domi.furnace.compat.nms.NmsLinkedEquipment.HANDS);
            if (which == 1) return furnaceArmorItemsView = new org.domi.furnace.compat.nms.NmsLinkedEquipment(this, org.domi.furnace.compat.nms.NmsLinkedEquipment.ARMOR);
            return furnaceBodyItemView = new org.domi.furnace.compat.nms.NmsLinkedEquipment(this, org.domi.furnace.compat.nms.NmsLinkedEquipment.BODY);
        }
    }

    /** 호환 모듈 전용: 월드에 넣기 직전, 장비 목록에 놓은 뒤 고친 스택을 월드 밖 상태에 기록한다. */
    public void furnaceFlushEquipment() {
        for (var v : new org.domi.furnace.compat.nms.NmsLinkedEquipment[] {furnaceHandItemsView, furnaceArmorItemsView, furnaceBodyItemView}) if (v != null) v.flush();
    }

    /** 바닐라 LivingEntity: 지워지지 않았고 체력이 0 보다 크다. */
    @Override
    public boolean isAlive() { return !isRemoved() && getHealth() > 0f; }

    /** 바닐라 isFallFlying: 공유 플래그 7(겉날개로 나는 중). */
    public boolean isFallFlying() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "LivingEntity#isFallFlying"); return (furnaceLook("LivingEntity#isFallFlying").sharedFlags() & 1 << 7) != 0; }

    // ------------------------------------------------------------------ 아이템 사용·맞은 흔들림(FancyNpcs)

    /** 생물 깃발(DATA_LIVING_ENTITY_FLAGS): 월드 밖 엔티티는 재생한 칸, 월드의 엔티티는 서버 값. */
    private byte furnaceLivingFlags(String what) {
        if (furnaceNotInWorld()) return (Byte) getEntityData().get(DATA_LIVING_ENTITY_FLAGS);
        return furnaceLook(what).livingFlags();
    }

    /** 바닐라 isUsingItem: 생물 깃발 1. */
    public boolean isUsingItem() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "LivingEntity#isUsingItem");
        return (furnaceLivingFlags("LivingEntity#isUsingItem") & 1) != 0;
    }

    /** 바닐라 getUsedItemHand: 생물 깃발 2 면 다른 손(쓰기를 멈춰도 바닐라처럼 남는다). */
    public net.minecraft.world.InteractionHand getUsedItemHand() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "LivingEntity#getUsedItemHand");
        return (furnaceLivingFlags("LivingEntity#getUsedItemHand") & 2) != 0 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
    }

    /** 바닐라 startUsingItem(hand) = Paper startUsingItem(hand, false). */
    public void startUsingItem(net.minecraft.world.InteractionHand hand) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#startUsingItem");
        startUsingItem(hand, false);
    }

    /** Paper startUsingItem(hand, forceUpdate): 서버 엔티티가 같은 규칙으로 쓰기 시작한다(월드 밖이면 넣을 때 차례대로 재생). */
    public void startUsingItem(net.minecraft.world.InteractionHand hand, boolean forceUpdate) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#startUsingItem");
        furnaceLivingEdit("LivingEntity#startUsingItem", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StartUsingItem(
                hand == net.minecraft.world.InteractionHand.OFF_HAND ? 1 : 0, forceUpdate));
    }

    /** 바닐라 stopUsingItem. */
    public void stopUsingItem() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#stopUsingItem");
        furnaceLivingEdit("LivingEntity#stopUsingItem", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopUsingItem());
    }

    /** 바닐라 animateHurt(yaw): 서버 엔티티의 hurtDuration·hurtTime 을 10 으로(yaw 는 바닐라도 쓰지 않는다). */
    public void animateHurt(float yaw) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#animateHurt");
        furnaceLivingEdit("LivingEntity#animateHurt", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.AnimateHurt());
    }

    /** 월드 밖이면 조작으로 기록하고(칸을 다시 채운다), 월드의 엔티티면 주인 스레드에서 서버 엔티티에 한다. */
    private <T extends org.domi.furnace.api.internal.ChunkInternals.EntityEdit & org.domi.furnace.api.internal.ChunkInternals.EntityOp> void furnaceLivingEdit(String what, T op) {
        if (furnaceNotInWorld()) furnaceDetachedOp(what, op);
        else furnaceEditOf(what, op);
    }

    // ------------------------------------------------------------------ Paper drops(죽음 전리품 가로채기 목록)

    /** Paper {@code LivingEntity.drops}: dropAllDeathLoot 가 모으는 임시 목록(서버와 무관한 Paper 쪽 상태라 엔티티마다 제 목록을 쥔다). */
    private volatile java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity> furnaceDrops = new java.util.ArrayList<>();

    /** Paper {@code LivingEntity.clearEquipmentSlots}(기본 true)·{@code clearedEquipmentSlots}(빈 집합)의 저장 칸 — 서버와 무관한 Paper 쪽 상태. */
    private volatile boolean furnaceClearEquipmentSlots = true;
    private volatile java.util.Set<net.minecraft.world.entity.EquipmentSlot> furnaceClearedEquipmentSlots = new java.util.HashSet<>();

    public boolean furnaceClearEquipmentSlotsField() { return furnaceClearEquipmentSlots; }

    public void furnaceSetClearEquipmentSlotsField(boolean value) { furnaceClearEquipmentSlots = value; }

    public java.util.Set<net.minecraft.world.entity.EquipmentSlot> furnaceClearedEquipmentSlotsField() { return furnaceClearedEquipmentSlots; }

    public void furnaceSetClearedEquipmentSlotsField(java.util.Set<net.minecraft.world.entity.EquipmentSlot> value) { furnaceClearedEquipmentSlots = value; }

    /** 호환 모듈 전용({@code drops} 필드 읽기): 이 엔티티의 같은 목록 객체. */
    public java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity> furnaceDropsField() { return furnaceDrops; }

    /** 호환 모듈 전용({@code drops} 필드 쓰기): 목록 통째 바꾸기. */
    public void furnaceSetDropsField(java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity> value) { furnaceDrops = value; }

    // ------------------------------------------------------------------ 두뇌(2026-12-05)

    private volatile net.minecraft.world.entity.ai.Brain<?> furnaceBrain;

    /**
     * 바닐라 {@code LivingEntity#getBrain}: 몹은 서버 몹 두뇌에 잇는 보기(기억·활동이 서버 값 — {@link org.domi.furnace.compat.nms.NmsLinkedBrain}),
     * 몹이 아닌 생물·플레이어는 바닐라처럼 기억·센서 없는 빈 두뇌. 엔티티마다 같은 객체.
     */
    public net.minecraft.world.entity.ai.Brain<?> getBrain() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "LivingEntity#getBrain");
        return furnaceBrainField();
    }

    /**
     * 바닐라 {@code getLastHurtByMob} — 서버 {@code LivingEntity.lastHurtByMob} 이 가리키는 엔티티(같은 월드에서 UUID 로 찾는다).
     * 그 엔티티가 이 월드에 더는 없으면 UnsupportedNmsCall(바닐라는 지워진 객체도 그대로 돌려준다 — 서버는 그 객체를 내보내지 않는다).
     */
    public LivingEntity getLastHurtByMob() {
        String what = "LivingEntity#getLastHurtByMob";
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, what);
        return furnaceLivingField(what, "LivingEntity#lastHurtByMob");
    }

    /**
     * 호환 모듈 전용: 서버 엔티티의 엔티티 참조 필드(예 {@code Mob#target}) — 같은 월드에서 UUID 로 찾은 바닐라 엔티티(없으면 null).
     * 그 엔티티가 이 월드에 더는 없으면 UnsupportedNmsCall(바닐라는 지워진 객체도 돌려준다 — 서버는 그 객체를 내보내지 않는다).
     */
    protected LivingEntity furnaceLivingField(String what, String key) {
        Object id = furnaceNamedField(what, key);
        if (id == null) return null;
        if (!(level() instanceof net.minecraft.server.level.ServerLevel l)) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(what, "the entity is not in a server level");
        if (!(l.getEntity((java.util.UUID) id) instanceof LivingEntity le)) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(what, "the entity " + id + " is no longer a living entity in this level");
        return le;
    }

    /** 호환 모듈 전용: 필드 리다이렉트 {@code LivingEntity.brain} 의 값({@link #getBrain} 과 같은 객체, 검사는 접근자가). */
    public net.minecraft.world.entity.ai.Brain<?> furnaceBrainField() {
        var b = furnaceBrain;
        if (b == null) {
            synchronized (this) {
                b = furnaceBrain;
                if (b == null) furnaceBrain = b = this instanceof Mob ? new org.domi.furnace.compat.nms.NmsLinkedBrain(this) : org.domi.furnace.compat.nms.NmsLinkedBrain.empty();
            }
        }
        return b;
    }

    /** 바닐라 {@code aiStep()}: 서버 생물의 같은 가상 메서드 한 번(이동·밀기·AI). 종류별 재정의는 서버 쪽이 고른다. 월드 밖과 접속한 플레이어는 UnsupportedNmsCall. */
    public void aiStep() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#aiStep");
        furnaceVirtualCall("aiStep");
    }

    /** 바닐라 {@code tickEffects()}: 서버 생물의 효과 틱 한 번({@link #aiStep} 과 같은 규칙). */
    protected void tickEffects() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#tickEffects");
        furnaceVirtualCall("tickEffects");
    }

    /**
     * 바닐라 {@code refreshDirtyAttributes()}: 줄어든 최대 체력·최대 흡수로 넘친 값을 자른다. 바닐라는 바뀐 속성 표를 돌며 자르는데,
     * 체력·흡수를 쓰는 자리가 늘 최대로 자르므로 넘친 값은 속성이 바뀐 뒤에만 있다 — 넘쳤는지만 봐도 결과가 같다.
     */
    private void refreshDirtyAttributes() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#refreshDirtyAttributes");
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
        float absorption = (float) getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION);   // getMaxAbsorption
        if (getBukkitEntity().getAbsorptionAmount() > absorption) getBukkitEntity().setAbsorptionAmount(absorption);
    }

    /**
     * Paper addEffect(효과, 준 엔티티, 원인, fireEvent): fireEvent 가 참이면 3개짜리와 같다. 거짓이면 이벤트 없이 거는데, 월드 밖과 접속한 플레이어는
     * UnsupportedNmsCall 이다. 준 엔티티는 {@link #addEffect(net.minecraft.world.effect.MobEffectInstance, Entity)} 처럼 무시한다.
     */
    public boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect, Entity source, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause, boolean fireEvent) {
        if (fireEvent) return addEffect(effect, source, cause);
        return org.domi.furnace.compat.nms.NmsMobEffectOps.addSilently(this, effect, cause);
    }

    /** 바닐라 forceAddEffect(효과, 준 엔티티): 견주지 않고 갈아 끼운다. 접속한 플레이어는 UnsupportedNmsCall. */
    public void forceAddEffect(net.minecraft.world.effect.MobEffectInstance effect, Entity source) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#forceAddEffect");
        org.domi.furnace.compat.nms.NmsMobEffectOps.force(this, effect);
    }

    /** Paper removeEffectNoUpdate(종류, 원인): 이벤트를 내고 목록에서만 뺀다. 없거나 취소되면 null. 월드 밖과 접속한 플레이어는 UnsupportedNmsCall. */
    public net.minecraft.world.effect.MobEffectInstance removeEffectNoUpdate(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
            org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#removeEffectNoUpdate");
        return org.domi.furnace.compat.nms.NmsMobEffectOps.removeNoUpdate(this, effect, cause);
    }

    /** 바닐라 {@code jumpFromGround()}: 서버 생물의 뛰기 한 번({@link #aiStep} 과 같은 규칙). */
    public void jumpFromGround() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#jumpFromGround");
        furnaceVirtualCall("jumpFromGround");
    }

    /**
     * 바닐라 {@code die(DamageSource)}: 서버 생물의 죽음 처리 한 번(체력은 그대로 — Paper 와 같다). 종류별 재정의는 서버 쪽 가상 호출이 고르고, 접속한 플레이어는
     * ServerPlayer 의 죽음(사망 화면·메시지·떨구기)이다. 월드 밖은 UnsupportedNmsCall.
     */
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "LivingEntity#die");
        furnaceDie(org.domi.furnace.compat.nms.NmsEntityOverrides.hurtOf(source, 0.0F));
    }
}
