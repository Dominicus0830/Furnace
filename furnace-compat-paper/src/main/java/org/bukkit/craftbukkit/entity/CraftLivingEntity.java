package org.bukkit.craftbukkit.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.entity.EntityCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.compat.paper.EntityStates;
import org.domi.furnace.compat.paper.UnsupportedFeature;

public class CraftLivingEntity extends CraftEntity implements LivingEntity {

    /** 호환 모듈 전용(Compat 캐시가 만든다). */
    public CraftLivingEntity(org.domi.furnace.api.entity.LivingEntity handle) { super(handle); }

    /** Paper {@code CraftLivingEntity(server, entity)}. */
    public CraftLivingEntity(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.LivingEntity entity) { super(server, entity); }

    @Override
    public <T extends org.bukkit.entity.Projectile> T launchProjectile(Class<? extends T> projectile, org.bukkit.util.Vector velocity,
                                                                       java.util.function.Consumer<? super T> function) {
        String kind = org.domi.furnace.compat.paper.ProjectileKinds.of(projectile);
        if (velocity != null) velocity.checkFinite();
        double[] v = velocity == null ? null : new double[] {velocity.getX(), velocity.getY(), velocity.getZ()};
        var world = ((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle();
        var made = kind == null ? null : world.launchProjectileNow(furnaceHandle(), kind, v, function == null ? null : e -> {
            @SuppressWarnings("unchecked")
            T before = (T) org.domi.furnace.compat.paper.Compat.entity(e);
            function.accept(before);
        });
        com.google.common.base.Preconditions.checkArgument(made != null, "Projectile (%s) not supported", projectile.getName());
        @SuppressWarnings("unchecked")
        T out = (T) org.domi.furnace.compat.paper.Compat.entity(made);
        return out;
    }

    private org.domi.furnace.api.entity.LivingEntity living() { return (org.domi.furnace.api.entity.LivingEntity) furnaceHandle(); }

    @Override
    public net.minecraft.world.entity.LivingEntity getHandle() { return (net.minecraft.world.entity.LivingEntity) super.getHandle(); }


    /** 몹은 소유 스레드면 지금 체력(setHealth 직후 곧바로 바뀐 값), 아니면 핸들 시점 값. 플레이어 핸들은 그 자체가 지금 값이다. */
    @Override
    public double getHealth() {
        var h = living();
        if (EntityStates.live(h)) {
            try {
                Float now = EntityStates.read(h, LivingEntityState.class, LivingEntityState::health, null, "LivingEntity#getHealth");   // T-078: 핸들 시점 값을 미리 읽지 않는다
                if (now != null) return now;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
                // 핸들 시점 값으로
            }
        }
        return h.health();
    }

    @Override
    public double getMaxHealth() {
        var h = living();
        if (EntityStates.live(h)) {
            try {
                Float now = EntityStates.read(h, LivingEntityState.class, LivingEntityState::maxHealth, null, "LivingEntity#getMaxHealth");   // T-078: 핸들 시점 값을 미리 읽지 않는다
                if (now != null) return now;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
                // 핸들 시점 값으로
            }
        }
        return h.maxHealth();
    }

    @Override
    public void setHealth(double health) {
        if (health < 0 || health > getMaxHealth()) throw new IllegalArgumentException("Health must be between 0 and " + getMaxHealth() + ", but was " + health);
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) {
            living().updateHealth((float) health);   // 플레이어는 상태 손잡이가 없다 — 핸들이 곧바로 적용한다
            return;
        }
        // 소유 스레드면 곧바로(바로 뒤의 getHealth 가 바뀐 값을 본다), 아니면 소유 스레드로 예약
        EntityStates.write(furnaceHandle(), LivingEntityState.class, s -> s.setHealth((float) health), "LivingEntity#setHealth");
    }

    // ---- 상태 효과

    static MobEffect toFurnace(PotionEffect e) {
        return new MobEffect(e.getType().getKey().toString(), e.getDuration(), e.getAmplifier(), e.isAmbient(), e.hasParticles(), e.hasIcon());
    }

    /** 플레이어의 지금 효과 중 그 종류(없으면 null) — 플레이어 효과 목록은 어느 스레드에서나 읽힌다. */
    private static MobEffect playerEffect(org.domi.furnace.api.entity.Player p, String key) {
        for (MobEffect m : p.effects()) if (m.type().equals(key)) return m;
        return null;
    }

    public static PotionEffect toBukkit(MobEffect e) {
        PotionEffectType t = PotionEffectType.fromKey(e.type());
        if (t == null) throw new UnsupportedFeature("PotionEffectType " + e.type(), "kind is not in the Bukkit effect list (data pack or plugin effect)");
        return new PotionEffect(t, e.duration(), e.amplifier(), e.ambient(), e.particles(), e.icon());
    }

    /** Paper 처럼 결과와 상관없이 true. 소유 스레드가 아니면 소유 스레드로 예약한다. */
    @Override
    public boolean addPotionEffect(PotionEffect effect) {
        if (effect == null) throw new IllegalArgumentException("effect cannot be null");
        MobEffect m = toFurnace(effect);
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) p.addEffect(m);   // 플레이어: 소유 스레드면 곧바로, 아니면 그 스레드로
        else EntityStates.write(furnaceHandle(), LivingEntityState.class, s -> s.addEffect(m), "LivingEntity#addPotionEffect");
        return true;
    }

    @Override
    @Deprecated
    public boolean addPotionEffect(PotionEffect effect, boolean force) { return addPotionEffect(effect); }

    @Override
    public boolean addPotionEffects(Collection<PotionEffect> effects) {
        boolean ok = true;
        for (PotionEffect e : effects) ok &= addPotionEffect(e);
        return ok;
    }

    @Override
    public boolean hasPotionEffect(PotionEffectType type) {
        String k = type.getKey().toString();
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) return playerEffect(p, k) != null;
        return EntityStates.read(furnaceHandle(), LivingEntityState.class, s -> s.effect(k).isPresent(), false, "LivingEntity#hasPotionEffect");
    }

    @Override
    public PotionEffect getPotionEffect(PotionEffectType type) {
        String k = type.getKey().toString();
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) {
            MobEffect m = playerEffect(p, k);
            return m == null ? null : toBukkit(m);
        }
        return EntityStates.read(furnaceHandle(), LivingEntityState.class, s -> s.effect(k).map(CraftLivingEntity::toBukkit).orElse(null), null,
                "LivingEntity#getPotionEffect");
    }

    @Override
    public void removePotionEffect(PotionEffectType type) {
        String k = type.getKey().toString();
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) p.removeEffect(k);
        else EntityStates.write(furnaceHandle(), LivingEntityState.class, s -> s.removeEffect(k), "LivingEntity#removePotionEffect");
    }

    @Override
    public Collection<PotionEffect> getActivePotionEffects() {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) {
            List<PotionEffect> out = new ArrayList<>();
            for (MobEffect m : p.effects()) out.add(toBukkit(m));
            return out;
        }
        return EntityStates.read(furnaceHandle(), LivingEntityState.class, s -> {
            List<PotionEffect> out = new ArrayList<>();
            for (MobEffect m : s.effects()) out.add(toBukkit(m));
            return out;
        }, new ArrayList<>(), "LivingEntity#getActivePotionEffects");
    }

    @Override
    public boolean clearActivePotionEffects() {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) {
            // 소유 스레드면 곧바로 걷은 결과, 아니면 그 스레드로 넘기고 지금 걸린 효과가 있었는지(이벤트로 취소될 몫은 모른다)
            boolean had = !p.effects().isEmpty();
            var f = p.clearEffects();
            return f.isDone() && !f.isCompletedExceptionally() ? f.join() > 0 : had;
        }
        return EntityStates.change(furnaceHandle(), LivingEntityState.class, s -> s.clearEffects() > 0, false, "LivingEntity#clearActivePotionEffects");
    }

    // ---- AI·밀림

    /** 몹이 아니면 아무 일도 없다(Paper 와 같다). */
    @Override
    public void setAI(boolean ai) {
        if (!(furnaceHandle() instanceof org.domi.furnace.api.entity.Mob mob)) return;
        try {
            mob.aiNow().ifPresent(a -> a.setNoAi(!ai));
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            mob.editAi(a -> {
                a.setNoAi(!ai);
                return null;
            });
        }
    }

    @Override
    public boolean hasAI() {
        if (!(furnaceHandle() instanceof org.domi.furnace.api.entity.Mob mob)) return false;
        return mob.aiNow().map(a -> !a.isNoAi()).orElse(false);
    }

    @Override
    public void setCollidable(boolean collidable) {
        EntityStates.write(furnaceHandle(), LivingEntityState.class, s -> s.setCollidable(collidable), "LivingEntity#setCollidable");
    }

    @Override
    public boolean isCollidable() { return EntityStates.read(furnaceHandle(), LivingEntityState.class, LivingEntityState::isCollidable, true, "LivingEntity#isCollidable"); }

    // ---- 시선 엔티티(Paper CraftLivingEntity.rayTraceEntity — 서버 쪽 판정은 World#targetEntityNow)

    /** Paper: 엔티티를 먼저 찾고, 블록을 무시하지 않으면 블록 맞은 점이 엔티티보다 같거나 가까울 때 null(못 맞춘 블록 광선은 끝점까지의 거리). */
    private org.domi.furnace.api.world.EntityRayHit rayTraceEntity(int maxDistance, boolean ignoreBlocks) {
        var world = org.domi.furnace.compat.paper.Compat.world(furnaceHandle().location().world());
        var hit = ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().targetEntityNow(furnaceHandle(), maxDistance);
        if (hit.isEmpty()) return null;
        var h = hit.get();
        if (!ignoreBlocks) {
            var eye = getEyeLocation();
            var blocks = rayTraceBlocks(maxDistance, org.bukkit.FluidCollisionMode.NEVER);
            double blockSq = blocks != null ? eye.toVector().distanceSquared(blocks.getHitPosition()) : (double) maxDistance * maxDistance;
            double entitySq = eye.toVector().distanceSquared(new org.bukkit.util.Vector(h.x(), h.y(), h.z()));
            if (blockSq <= entitySq) return null;
        }
        return h;
    }

    @Override
    public org.bukkit.entity.Entity getTargetEntity(int maxDistance, boolean ignoreBlocks) {
        var h = rayTraceEntity(maxDistance, ignoreBlocks);
        return h == null ? null : org.domi.furnace.compat.paper.Compat.entity(h.entity());
    }

    @Override
    public com.destroystokyo.paper.entity.TargetEntityInfo getTargetEntityInfo(int maxDistance, boolean ignoreBlocks) {
        var h = rayTraceEntity(maxDistance, ignoreBlocks);
        return h == null ? null : new com.destroystokyo.paper.entity.TargetEntityInfo(org.domi.furnace.compat.paper.Compat.entity(h.entity()), new org.bukkit.util.Vector(h.x(), h.y(), h.z()));
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(int maxDistance, boolean ignoreBlocks) {
        var h = rayTraceEntity(maxDistance, ignoreBlocks);
        return h == null ? null : new org.bukkit.util.RayTraceResult(new org.bukkit.util.Vector(h.x(), h.y(), h.z()), org.domi.furnace.compat.paper.Compat.entity(h.entity()));
    }

    @Override
    public <T> T getMemory(org.bukkit.entity.memory.MemoryKey<T> memoryKey) { return org.domi.furnace.compat.paper.CompatMemories.get(furnaceHandle(), memoryKey); }

    @Override
    public <T> void setMemory(org.bukkit.entity.memory.MemoryKey<T> memoryKey, T memoryValue) { org.domi.furnace.compat.paper.CompatMemories.set(furnaceHandle(), memoryKey, memoryValue); }

    // ---- 소리(Paper: 바닐라 getHurtSound(generic)·getDeathSound·getFallSounds). 플레이어는 상태 손잡이가 없어 바닐라 Player 의 소리 이름을 쓴다.

    private static org.bukkit.Sound soundOf(String name) { return name == null ? null : org.bukkit.Sound.byKey(org.bukkit.NamespacedKey.fromString(name)); }

    @Override
    public org.bukkit.Sound getHurtSound() {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return soundOf("minecraft:entity.player.hurt");
        return soundOf(EntityStates.read(furnaceHandle(), LivingEntityState.class, LivingEntityState::hurtSound, null, "LivingEntity#getHurtSound"));
    }

    @Override
    public org.bukkit.Sound getDeathSound() {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return soundOf("minecraft:entity.player.death");
        return soundOf(EntityStates.read(furnaceHandle(), LivingEntityState.class, LivingEntityState::deathSound, null, "LivingEntity#getDeathSound"));
    }

    private org.bukkit.Sound fall(boolean big) {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return soundOf(big ? "minecraft:entity.player.big_fall" : "minecraft:entity.player.small_fall");
        return soundOf(EntityStates.read(furnaceHandle(), LivingEntityState.class, s -> s.fallSound(big), null, "LivingEntity#getFallDamageSound"));
    }

    // Paper LivingEntity#getDrinkingSound0·getEatingSound0: 종류별 재정의(떠돌이 상인·여우·스니퍼·염소·아르마딜로) 뒤 아이템의 소리.
    @Override
    public org.bukkit.Sound getDrinkingSound(org.bukkit.inventory.ItemStack itemStack) {
        com.google.common.base.Preconditions.checkArgument(itemStack != null, "itemStack must not be null");
        if (getType() == org.bukkit.entity.EntityType.WANDERING_TRADER) {
            return itemStack.getType() == org.bukkit.Material.MILK_BUCKET ? org.bukkit.Sound.ENTITY_WANDERING_TRADER_DRINK_MILK : org.bukkit.Sound.ENTITY_WANDERING_TRADER_DRINK_POTION;
        }
        return itemStack.getType() == org.bukkit.Material.HONEY_BOTTLE ? org.bukkit.Sound.ITEM_HONEY_BOTTLE_DRINK : org.bukkit.Sound.ENTITY_GENERIC_DRINK;
    }

    @Override
    public org.bukkit.Sound getEatingSound(org.bukkit.inventory.ItemStack itemStack) {
        com.google.common.base.Preconditions.checkArgument(itemStack != null, "itemStack must not be null");
        org.bukkit.entity.EntityType type = getType();
        if (type == org.bukkit.entity.EntityType.FOX) return org.bukkit.Sound.ENTITY_FOX_EAT;
        if (type == org.bukkit.entity.EntityType.SNIFFER) return org.bukkit.Sound.ENTITY_SNIFFER_EAT;
        if (type == org.bukkit.entity.EntityType.ARMADILLO) return org.bukkit.Sound.ENTITY_ARMADILLO_EAT;
        if (this instanceof org.bukkit.entity.Goat goat) return goat.isScreaming() ? org.bukkit.Sound.ENTITY_GOAT_SCREAMING_EAT : org.bukkit.Sound.ENTITY_GOAT_EAT;
        return itemStack.getType() == org.bukkit.Material.HONEY_BOTTLE ? org.bukkit.Sound.ITEM_HONEY_BOTTLE_DRINK : org.bukkit.Sound.ENTITY_GENERIC_EAT;
    }

    // Paper damageItemStack: CraftItemStack 은 그 자리에서 깎고, 일반 ItemStack 은 원본을 두고 깎은 새 것을 돌려준다.
    @Override
    public org.bukkit.inventory.ItemStack damageItemStack(org.bukkit.inventory.ItemStack stack, int amount) {
        var in = org.domi.furnace.compat.paper.CompatItems.toFurnace(stack);
        if (in.isEmpty()) return stack;
        var at = getLocation();   // 다른 region 스레드에서 불러도 주인 region 에서 깎고 결과를 기다린다
        var out = org.domi.furnace.compat.nms.NmsOwner.call(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), at.getBlockX(), at.getBlockY(), at.getBlockZ(), "LivingEntity#damageItemStack",
                () -> lv(v -> v.damageItemStack(in, amount), in, "LivingEntity#damageItemStack"));
        var result = org.domi.furnace.compat.paper.CompatItems.copyOf(out);
        if (!(stack instanceof org.bukkit.craftbukkit.inventory.CraftItemStack)) return result;
        if (!out.isEmpty()) stack.setItemMeta(result.getItemMeta());
        stack.setAmount(out.isEmpty() ? 0 : out.amount());
        return stack;
    }

    @Override
    public void damageItemStack(org.bukkit.inventory.EquipmentSlot slot, int amount) {
        String name = switch (slot.name()) { case "HAND" -> "mainhand"; case "OFF_HAND" -> "offhand"; default -> slot.name().toLowerCase(java.util.Locale.ROOT); };
        lvWrite(s -> s.damageEquipment(name, amount), "LivingEntity#damageItemStack");
    }

    @Override
    public org.bukkit.Sound getFallDamageSound(int fallHeight) { return fall(fallHeight > 4); }

    @Override
    public org.bukkit.Sound getFallDamageSoundSmall() { return fall(false); }

    @Override
    public org.bukkit.Sound getFallDamageSoundBig() { return fall(true); }

    /** Paper: getHandle().canUseSlot(CraftEquipmentSlot.getNMS(slot)). 플레이어는 상태 손잡이가 없어 바닐라 Player.canUseSlot(body 만 불가)을 그대로 쓴다. */
    @Override
    public boolean canUseEquipmentSlot(org.bukkit.inventory.EquipmentSlot slot) {
        java.util.Objects.requireNonNull(slot, "slot");
        String name = switch (slot) {
            case HAND -> "mainhand";
            case OFF_HAND -> "offhand";
            case FEET -> "feet";
            case LEGS -> "legs";
            case CHEST -> "chest";
            case HEAD -> "head";
            case BODY -> "body";
        };
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return slot != org.bukkit.inventory.EquipmentSlot.BODY;
        return EntityStates.read(furnaceHandle(), LivingEntityState.class, st -> st.canUseSlot(name), false, "LivingEntity#canUseEquipmentSlot");
    }

    // ---- 눈 높이(Paper CraftLivingEntity — 지금 자세의 눈높이)

    @Override
    public double getEyeHeight() { return getHandle().getEyeHeight(); }

    /** Paper 도 ignorePose 를 보지 않는다. */
    @Override
    public double getEyeHeight(boolean ignorePose) { return getEyeHeight(); }

    @Override
    public org.bukkit.Location getEyeLocation() {
        org.bukkit.Location loc = getLocation();
        loc.setY(loc.getY() + getEyeHeight());
        return loc;
    }

    /** Paper: 만들 때 한 번 만든 장비 손잡이(사람 엔티티는 CraftHumanEntity 가 인벤토리를 돌려준다). */
    private org.bukkit.craftbukkit.inventory.CraftEntityEquipment equipment;

    @Override
    public org.bukkit.inventory.EntityEquipment getEquipment() {
        var e = equipment;
        if (e == null) equipment = e = new org.bukkit.craftbukkit.inventory.CraftEntityEquipment(this);
        return e;
    }

    // ---- 속성(Paper CraftAttributeMap: 없는 속성이면 null)

    @Override
    public org.bukkit.attribute.AttributeInstance getAttribute(org.bukkit.attribute.Attribute attribute) {
        if (attribute == null) throw new IllegalArgumentException("attribute");
        var h = (org.domi.furnace.api.entity.LivingEntity) furnaceHandle();
        return org.bukkit.craftbukkit.attribute.CraftAttributeInstance.has(h, attribute)
                ? org.bukkit.craftbukkit.attribute.CraftAttributeInstance.of(h, attribute) : null;
    }

    @Override
    public void registerAttribute(org.bukkit.attribute.Attribute attribute) {
        if (attribute == null) throw new IllegalArgumentException("attribute");
        var a = org.domi.furnace.compat.paper.BukkitAttributes.api(attribute);
        var h = (org.domi.furnace.api.entity.LivingEntity) furnaceHandle();
        if (h instanceof org.domi.furnace.api.entity.Player) {
            h.registerAttribute(a);   // 소유 스레드면 바로, 아니면 소유 스레드에서
            return;
        }
        EntityStates.write(h, LivingEntityState.class, s -> s.registerAttribute(a), "LivingEntity#registerAttribute");
    }

    /** Paper: 몹이고 PersistenceRequired 가 아닐 때만 true(플레이어·갑옷 거치대 등은 false). */
    @Override
    public boolean getRemoveWhenFarAway() {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return false;
        return EntityStates.read(furnaceHandle(), LivingEntityState.class, LivingEntityState::removeWhenFarAway, false, "LivingEntity#getRemoveWhenFarAway");
    }

    /** Paper: 몹이면 PersistenceRequired = !remove, 아니면 아무 일도 없다. */
    @Override
    public void setRemoveWhenFarAway(boolean remove) {
        if (furnaceHandle() instanceof org.domi.furnace.api.entity.Player) return;
        EntityStates.write(furnaceHandle(), LivingEntityState.class, s -> s.setRemoveWhenFarAway(remove), "LivingEntity#setRemoveWhenFarAway");
    }

    // ---- Paper 생물 값(플레이어는 핸들이 곧 값, 그 밖은 소유 스레드의 상태 손잡이)

    private <T> T lv(java.util.function.Function<org.domi.furnace.api.entity.LivingValues, T> f, T dflt, String what) {
        var h = furnaceHandle();
        if (h instanceof org.domi.furnace.api.entity.Player p) return f.apply(p);
        return EntityStates.read(h, LivingEntityState.class, f, dflt, what);
    }

    private void lvWrite(java.util.function.Consumer<org.domi.furnace.api.entity.LivingValues> f, String what) {
        var h = furnaceHandle();
        if (h instanceof org.domi.furnace.api.entity.Player p) f.accept(p);
        else EntityStates.write(h, LivingEntityState.class, f, what);
    }

    @Override
    public int getRemainingAir() { return lv(org.domi.furnace.api.entity.LivingValues::air, 0, "LivingEntity#getRemainingAir"); }

    @Override
    public void setRemainingAir(int ticks) { lvWrite(s -> s.setAir(ticks), "LivingEntity#setRemainingAir"); }

    @Override
    public void knockback(double strength, double directionX, double directionZ) {
        com.google.common.base.Preconditions.checkArgument(strength > 0, "Knockback strength must be > 0");
        lvWrite(s -> s.knockback(strength, directionX, directionZ), "LivingEntity#knockback");
    }

    @Override
    public int getMaximumAir() { return lv(org.domi.furnace.api.entity.LivingValues::maxAir, 300, "LivingEntity#getMaximumAir"); }

    @Override
    public void setMaximumAir(int ticks) { lvWrite(s -> s.setMaxAir(ticks), "LivingEntity#setMaximumAir"); }

    @Override
    public int getNoDamageTicks() { return lv(org.domi.furnace.api.entity.LivingValues::noDamageTicks, 0, "LivingEntity#getNoDamageTicks"); }

    @Override
    public void setNoDamageTicks(int ticks) { lvWrite(s -> s.setNoDamageTicks(ticks), "LivingEntity#setNoDamageTicks"); }

    @Override
    public int getMaximumNoDamageTicks() { return lv(org.domi.furnace.api.entity.LivingValues::maxNoDamageTicks, 20, "LivingEntity#getMaximumNoDamageTicks"); }

    @Override
    public void setMaximumNoDamageTicks(int ticks) { lvWrite(s -> s.setMaxNoDamageTicks(ticks), "LivingEntity#setMaximumNoDamageTicks"); }

    @Override
    public double getLastDamage() { return lv(org.domi.furnace.api.entity.LivingValues::lastDamage, 0.0F, "LivingEntity#getLastDamage"); }

    @Override
    public void setLastDamage(double damage) { lvWrite(s -> s.setLastDamage((float) damage), "LivingEntity#setLastDamage"); }

    @Override
    public org.bukkit.entity.Player getKiller() {
        java.util.Optional<java.util.UUID> k = lv(org.domi.furnace.api.entity.LivingValues::killer, java.util.Optional.empty(), "LivingEntity#getKiller");
        return k.map(org.bukkit.Bukkit::getPlayer).orElse(null);
    }

    @Override
    public void setKiller(org.bukkit.entity.Player killer) {
        java.util.UUID id = killer == null ? null : killer.getUniqueId();
        lvWrite(s -> s.setKiller(id), "LivingEntity#setKiller");
    }

    @Override
    public boolean isGliding() { return lv(org.domi.furnace.api.entity.LivingValues::gliding, false, "LivingEntity#isGliding"); }

    @Override
    public void setGliding(boolean gliding) { lvWrite(s -> s.setGliding(gliding), "LivingEntity#setGliding"); }

    @Override
    public boolean isSwimming() { return lv(org.domi.furnace.api.entity.LivingValues::swimming, false, "LivingEntity#isSwimming"); }

    @Override
    public void setSwimming(boolean swimming) { lvWrite(s -> s.setSwimming(swimming), "LivingEntity#setSwimming"); }

    @Override
    public boolean isSleeping() { return lv(org.domi.furnace.api.entity.LivingValues::sleeping, false, "LivingEntity#isSleeping"); }

    @Override
    public boolean isHandRaised() { return lv(org.domi.furnace.api.entity.LivingValues::usingItem, false, "LivingEntity#isHandRaised"); }

    @Override
    public boolean isClimbing() { return lv(org.domi.furnace.api.entity.LivingValues::climbing, false, "LivingEntity#isClimbing"); }

    @Override
    public boolean isJumping() { return lv(org.domi.furnace.api.entity.LivingValues::jumping, false, "LivingEntity#isJumping"); }

    @Override
    public void setJumping(boolean jumping) { lvWrite(s -> s.setJumping(jumping), "LivingEntity#setJumping"); }

    @Override
    public boolean getCanPickupItems() { return lv(org.domi.furnace.api.entity.LivingValues::canPickupItems, false, "LivingEntity#getCanPickupItems"); }

    @Override
    public void setCanPickupItems(boolean pickup) { lvWrite(s -> s.setCanPickupItems(pickup), "LivingEntity#setCanPickupItems"); }

    @Override
    public boolean canBreatheUnderwater() { return lv(org.domi.furnace.api.entity.LivingValues::canBreatheUnderwater, false, "LivingEntity#canBreatheUnderwater"); }

    @Override
    public net.kyori.adventure.util.TriState getFrictionState() { return net.kyori.adventure.util.TriState.values()[lv(org.domi.furnace.api.entity.LivingValues::frictionState, 0, "LivingEntity#getFrictionState")]; }

    @Override
    public void setFrictionState(net.kyori.adventure.util.TriState state) {
        java.util.Objects.requireNonNull(state, "state may not be null");
        lvWrite(s -> s.setFrictionState(state.ordinal()), "LivingEntity#setFrictionState");
    }

    @Override
    public int getShieldBlockingDelay() { return lv(org.domi.furnace.api.entity.LivingValues::shieldBlockingDelay, 5, "LivingEntity#getShieldBlockingDelay"); }

    @Override
    public void setShieldBlockingDelay(int delay) { lvWrite(s -> s.setShieldBlockingDelay(delay), "LivingEntity#setShieldBlockingDelay"); }

    // ---- 몸에 박힌 화살·벌침(Paper CraftLivingEntity)

    @Override
    public int getArrowCooldown() { return lv(org.domi.furnace.api.entity.LivingValues::removeArrowTime, 0, "LivingEntity#getArrowCooldown"); }

    @Override
    public void setArrowCooldown(int ticks) { lvWrite(s -> s.setRemoveArrowTime(ticks), "LivingEntity#setArrowCooldown"); }

    @Override
    public int getArrowsInBody() { return lv(org.domi.furnace.api.entity.LivingValues::arrowCount, 0, "LivingEntity#getArrowsInBody"); }

    @Override
    public int getArrowsStuck() { return getArrowsInBody(); }

    @Override
    public void setArrowsStuck(int arrows) { lvWrite(s -> s.changeArrowCount(arrows), "LivingEntity#setArrowsStuck"); }

    @Override
    public void setArrowsInBody(int count, boolean fireEvent) {
        com.google.common.base.Preconditions.checkArgument(count >= 0, "New arrow amount must be >= 0");
        lvWrite(s -> {
            if (fireEvent) s.changeArrowCount(count);
            else s.setArrowCount(count);
        }, "LivingEntity#setArrowsInBody");
    }

    @Override
    public int getNextArrowRemoval() { return getArrowCooldown(); }

    @Override
    public void setNextArrowRemoval(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "New amount of ticks before next arrow removal must be >= 0");
        setArrowCooldown(ticks);
    }

    @Override
    public int getBeeStingersInBody() { return lv(org.domi.furnace.api.entity.LivingValues::stingerCount, 0, "LivingEntity#getBeeStingersInBody"); }

    @Override
    public void setBeeStingersInBody(int count) {
        com.google.common.base.Preconditions.checkArgument(count >= 0, "New bee stinger amount must be >= 0");
        lvWrite(s -> s.setStingerCount(count), "LivingEntity#setBeeStingersInBody");
    }

    @Override
    public int getBeeStingerCooldown() { return lv(org.domi.furnace.api.entity.LivingValues::removeStingerTime, 0, "LivingEntity#getBeeStingerCooldown"); }

    @Override
    public void setBeeStingerCooldown(int ticks) { lvWrite(s -> s.setRemoveStingerTime(ticks), "LivingEntity#setBeeStingerCooldown"); }

    @Override
    public int getNextBeeStingerRemoval() { return getBeeStingerCooldown(); }

    @Override
    public void setNextBeeStingerRemoval(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "New amount of ticks before next bee stinger removal must be >= 0");
        setBeeStingerCooldown(ticks);
    }

    // ---- 행동 시간·몸 방향·이동 입력·급류(Paper CraftLivingEntity)

    @Override
    public int getNoActionTicks() { return lv(org.domi.furnace.api.entity.LivingValues::noActionTime, 0, "LivingEntity#getNoActionTicks"); }

    @Override
    public void setNoActionTicks(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "ticks must be >= 0");
        lvWrite(s -> s.setNoActionTime(ticks), "LivingEntity#setNoActionTicks");
    }

    @Override
    public float getBodyYaw() { return lv(org.domi.furnace.api.entity.LivingValues::bodyYaw, 0.0F, "LivingEntity#getBodyYaw"); }

    @Override
    public void setBodyYaw(float bodyYaw) { lvWrite(s -> s.setBodyYaw(bodyYaw), "LivingEntity#setBodyYaw"); }

    @Override
    public float getForwardsMovement() { return lv(org.domi.furnace.api.entity.LivingValues::forwardsMovement, 0.0F, "LivingEntity#getForwardsMovement"); }

    @Override
    public float getSidewaysMovement() { return lv(org.domi.furnace.api.entity.LivingValues::sidewaysMovement, 0.0F, "LivingEntity#getSidewaysMovement"); }

    @Override
    public float getUpwardsMovement() { return lv(org.domi.furnace.api.entity.LivingValues::upwardsMovement, 0.0F, "LivingEntity#getUpwardsMovement"); }

    @Override
    public boolean isRiptiding() { return lv(org.domi.furnace.api.entity.LivingValues::riptiding, false, "LivingEntity#isRiptiding"); }

    @Override
    public void setRiptiding(boolean riptiding) { lvWrite(s -> s.setRiptiding(riptiding), "LivingEntity#setRiptiding"); }

    @Override
    public boolean isLeashed() { return false; }

    @Override
    public boolean setLeashHolder(org.bukkit.entity.Entity holder) { return false; }

    @Override
    public org.bukkit.entity.Entity getLeashHolder() throws IllegalStateException { throw new IllegalStateException("Entity not leashed"); }

    // ---- 쓰는 중인 아이템(Paper CraftLivingEntity)

    @Override
    public boolean hasActiveItem() { return isHandRaised(); }

    private int usingHand() { return lv(org.domi.furnace.api.entity.LivingValues::usingHand, -1, "LivingEntity#getActiveItem"); }

    @Override
    public org.bukkit.inventory.ItemStack getActiveItem() {
        int hand = usingHand();
        if (hand < 0) return new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR);
        var eq = getEquipment();
        return hand == 0 ? eq.getItemInMainHand() : eq.getItemInOffHand();
    }

    @Override
    public org.bukkit.inventory.EquipmentSlot getActiveItemHand() {
        return usingHand() == 1 ? org.bukkit.inventory.EquipmentSlot.OFF_HAND : org.bukkit.inventory.EquipmentSlot.HAND;
    }

    @Override
    public int getActiveItemUsedTime() {
        return isHandRaised() ? lv(org.domi.furnace.api.entity.LivingValues::useItemDuration, 0, "LivingEntity#getActiveItemUsedTime")
                - lv(org.domi.furnace.api.entity.LivingValues::useItemRemaining, 0, "LivingEntity#getActiveItemUsedTime") : 0;
    }

    @Override
    public int getActiveItemRemainingTime() { return lv(org.domi.furnace.api.entity.LivingValues::useItemRemaining, 0, "LivingEntity#getActiveItemRemainingTime"); }

    @Override
    public void setActiveItemRemainingTime(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "ticks must be >= 0");
        com.google.common.base.Preconditions.checkArgument(ticks <= lv(org.domi.furnace.api.entity.LivingValues::useItemDuration, 0, "LivingEntity#setActiveItemRemainingTime"),
                "ticks must be <= item use duration");
        lvWrite(s -> s.setUseItemRemaining(ticks), "LivingEntity#setActiveItemRemainingTime");
    }

    @Override
    public void clearActiveItem() { lvWrite(org.domi.furnace.api.entity.LivingValues::stopUsingItem, "LivingEntity#clearActiveItem"); }

    @Override
    public void startUsingItem(org.bukkit.inventory.EquipmentSlot hand) {
        com.google.common.base.Preconditions.checkArgument(hand != null, "hand must not be null");
        switch (hand) {
            case HAND -> lvWrite(s -> s.startUsingItem(0), "LivingEntity#startUsingItem");
            case OFF_HAND -> lvWrite(s -> s.startUsingItem(1), "LivingEntity#startUsingItem");
            default -> throw new IllegalArgumentException("hand may only be HAND or OFF_HAND");
        }
    }

    @Override
    public void completeUsingActiveItem() { lvWrite(org.domi.furnace.api.entity.LivingValues::completeUsingItem, "LivingEntity#completeUsingActiveItem"); }

    @Override
    @Deprecated
    public org.bukkit.inventory.ItemStack getItemInUse() {
        org.bukkit.inventory.ItemStack s = getActiveItem();
        return s.getType().isAir() ? null : s;
    }

    @Override
    @Deprecated
    public int getItemInUseTicks() { return getActiveItemRemainingTime(); }

    @Override
    @Deprecated
    public void setItemInUseTicks(int ticks) { lvWrite(s -> s.setUseItemRemaining(ticks), "LivingEntity#setItemInUseTicks"); }

    // ---- 시선(Paper CraftLivingEntity)

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(double maxDistance) { return rayTraceBlocks(maxDistance, org.bukkit.FluidCollisionMode.NEVER); }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(double maxDistance, org.bukkit.FluidCollisionMode fluidCollisionMode) {
        org.bukkit.Location eye = getEyeLocation();
        return getWorld().rayTraceBlocks(eye, eye.getDirection(), maxDistance, fluidCollisionMode, false);
    }

    private java.util.List<org.bukkit.block.Block> lineOfSight(java.util.Set<org.bukkit.Material> transparent, int maxDistance, int maxLength) {
        if (maxDistance > 120) maxDistance = 120;
        java.util.ArrayList<org.bukkit.block.Block> blocks = new java.util.ArrayList<>();
        java.util.Iterator<org.bukkit.block.Block> itr = new org.bukkit.util.BlockIterator(this, maxDistance);
        while (itr.hasNext()) {
            org.bukkit.block.Block block = itr.next();
            blocks.add(block);
            if (maxLength != 0 && blocks.size() > maxLength) blocks.remove(0);
            org.bukkit.Material material = block.getType();
            if (transparent == null) {
                if (!material.isAir()) break;
            } else if (!transparent.contains(material)) {
                break;
            }
        }
        return blocks;
    }

    @Override
    public java.util.List<org.bukkit.block.Block> getLineOfSight(java.util.Set<org.bukkit.Material> transparent, int maxDistance) { return lineOfSight(transparent, maxDistance, 0); }

    @Override
    public org.bukkit.block.Block getTargetBlock(java.util.Set<org.bukkit.Material> transparent, int maxDistance) { return lineOfSight(transparent, maxDistance, 1).get(0); }

    @Override
    public java.util.List<org.bukkit.block.Block> getLastTwoTargetBlocks(java.util.Set<org.bukkit.Material> transparent, int maxDistance) { return lineOfSight(transparent, maxDistance, 2); }

    @Override
    @Deprecated
    public EntityCategory getCategory() { throw new UnsupportedOperationException("Method no longer applicable. Use Tags instead."); }

    @Override
    public org.bukkit.block.Block getTargetBlockExact(int maxDistance) { return getTargetBlockExact(maxDistance, org.bukkit.FluidCollisionMode.NEVER); }

    @Override
    public org.bukkit.block.Block getTargetBlockExact(int maxDistance, org.bukkit.FluidCollisionMode fluidCollisionMode) {
        org.bukkit.util.RayTraceResult r = rayTraceBlocks(maxDistance, fluidCollisionMode);
        return r != null ? r.getHitBlock() : null;
    }

    @Override
    public org.bukkit.block.Block getTargetBlock(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode) {
        return getTargetBlockExact(maxDistance, fluidMode.bukkit);
    }

    @Override
    public org.bukkit.block.BlockFace getTargetBlockFace(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode) {
        return getTargetBlockFace(maxDistance, fluidMode.bukkit);
    }

    @Override
    public org.bukkit.block.BlockFace getTargetBlockFace(int maxDistance, org.bukkit.FluidCollisionMode fluidMode) {
        org.bukkit.util.RayTraceResult r = rayTraceBlocks(maxDistance, fluidMode);
        return r != null ? r.getHitBlockFace() : null;
    }

    @Override
    public com.destroystokyo.paper.block.TargetBlockInfo getTargetBlockInfo(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode) {
        org.bukkit.util.RayTraceResult r = rayTraceBlocks(maxDistance, fluidMode.bukkit);
        return r != null && r.getHitBlock() != null ? new com.destroystokyo.paper.block.TargetBlockInfo(r.getHitBlock(), r.getHitBlockFace()) : null;
    }

    @Override
    public boolean hasLineOfSight(org.bukkit.entity.Entity other) {
        if (other == null) throw new NullPointerException("other");
        org.bukkit.Location to = other.getLocation();
        to.setY(to.getY() + ((CraftEntity) other).getHandle().getEyeHeight());
        return hasLineOfSight(to);
    }

    /** 바닐라 hasLineOfSight: 다른 월드·128 블록 넘음 → false, 아니면 눈에서 그 점까지 충돌 모양 광선(유체 무시)이 빗나가야 참. */
    @Override
    public boolean hasLineOfSight(org.bukkit.Location location) {
        if (location.getWorld() != getWorld()) return false;
        org.bukkit.Location eye = getEyeLocation();
        org.bukkit.util.Vector dir = location.toVector().subtract(eye.toVector());
        double d = dir.length();
        if (d > 128.0) return false;
        if (d == 0.0) return true;
        return getWorld().rayTraceBlocks(eye, dir, d, org.bukkit.FluidCollisionMode.NEVER, true) == null;
    }

    // ---- 피해·흡수·최대 체력(Paper CraftLivingEntity)

    @Override
    public void damage(double amount) { hurt(amount, "generic", null); }

    /** Paper: 사람이면 playerAttack, 생물이면 mobAttack, 아니면 generic(원인 없음). */
    @Override
    public void damage(double amount, org.bukkit.entity.Entity source) {
        if (source instanceof org.bukkit.entity.HumanEntity) hurt(amount, "player_attack", source.getUniqueId());
        else if (source instanceof org.bukkit.entity.LivingEntity) hurt(amount, "mob_attack", source.getUniqueId());
        else hurt(amount, "generic", null);
    }

    /** Paper: CraftDamageSource 만 받는다. 원인·직접 엔티티는 uuid 로, 위치는 명시한 것만 넘긴다. */
    @Override
    public void damage(double amount, org.bukkit.damage.DamageSource damageSource) {
        com.google.common.base.Preconditions.checkArgument(damageSource != null, "damageSource cannot be null");
        var src = (org.bukkit.craftbukkit.damage.CraftDamageSource) damageSource;
        var causing = src.getCausingEntity() == null ? null : src.getCausingEntity().getUniqueId();
        var direct = src.getDirectEntity() == null ? null : src.getDirectEntity().getUniqueId();
        var at = src.getDamageLocation();
        double[] pos = at == null ? null : new double[] {at.getX(), at.getY(), at.getZ()};
        String type = src.getDamageType().getKey().getKey();
        lvWrite(s -> s.hurtSource(type, (float) amount, causing, direct, pos), "Damageable#damage");
    }

    private void hurt(double amount, String type, java.util.UUID attacker) {
        lvWrite(s -> s.hurt(type, (float) amount, attacker), "Damageable#damage");
    }

    /** Paper: getHandle().heal((float) amount, reason). */
    @Override
    public void heal(double amount, org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason reason) {
        var r = reason == null ? null : org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.valueOf(reason.name());   // Paper 도 null 을 그대로 넘긴다
        lvWrite(s -> s.heal((float) amount, r), "Damageable#heal");
    }

    @Override
    public double getAbsorptionAmount() { return lv(org.domi.furnace.api.entity.LivingValues::absorption, 0.0F, "Damageable#getAbsorptionAmount"); }

    @Override
    public void setAbsorptionAmount(double amount) {
        if (!(amount >= 0 && Double.isFinite(amount))) throw new IllegalArgumentException("amount < 0 or non-finite");
        lvWrite(s -> s.setAbsorption((float) amount), "Damageable#setAbsorptionAmount");
    }

    @Override
    public void setMaxHealth(double amount) {
        if (!(amount > 0)) throw new IllegalArgumentException("Max health amount (" + amount + ") must be greater than 0");
        getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).setBaseValue(amount);
        if (getHealth() > amount) setHealth(amount);
    }

    /** Paper: 속성 자체의 기본값(20 — 종류별 기본값이 아니다). */
    @Override
    public void resetMaxHealth() { setMaxHealth(org.domi.furnace.api.entity.attribute.Attribute.MAX_HEALTH.defaultValue()); }

    // ---- 휘두르기·흔들림·공격

    @Override
    public void swingMainHand() { lvWrite(s -> s.swing(false), "LivingEntity#swingMainHand"); }

    @Override
    public void swingOffHand() { lvWrite(s -> s.swing(true), "LivingEntity#swingOffHand"); }

    @Override
    public void playHurtAnimation(float yaw) { lvWrite(s -> s.playHurtAnimation(yaw), "LivingEntity#playHurtAnimation"); }

    @Override
    public void attack(org.bukkit.entity.Entity target) {
        if (target == null) throw new IllegalArgumentException("target == null");
        java.util.UUID id = target.getUniqueId();
        lvWrite(s -> s.attack(id), "LivingEntity#attack");
    }

    @Override
    public float getHurtDirection() { return lv(org.domi.furnace.api.entity.LivingValues::hurtDirection, 0.0F, "LivingEntity#getHurtDirection"); }

    @Override
    @Deprecated
    public void setHurtDirection(float hurtDirection) { throw new UnsupportedOperationException("Cannot set the hurt direction on a non player"); }

    @Override
    public java.util.Set<java.util.UUID> getCollidableExemptions() {
        return new org.domi.furnace.compat.paper.CollisionExemptionSet(furnaceHandle());
    }

    /** 바닐라 LivingEntity.entityEventForEquipmentBreak. */
    private static byte breakEvent(org.bukkit.inventory.EquipmentSlot slot) {
        return switch (slot.name()) {
            case "HAND" -> 47;
            case "OFF_HAND" -> 48;
            case "HEAD" -> 49;
            case "CHEST" -> 50;
            case "LEGS" -> 51;
            case "FEET" -> 52;
            default -> 65;   // BODY
        };
    }

    @Override
    public void broadcastSlotBreak(org.bukkit.inventory.EquipmentSlot slot) {
        byte event = breakEvent(slot);
        lvWrite(s -> s.playEntityEvent(event), "LivingEntity#broadcastSlotBreak");
    }

    @Override
    public void broadcastSlotBreak(org.bukkit.inventory.EquipmentSlot slot, java.util.Collection<org.bukkit.entity.Player> players) {
        if (players.isEmpty()) return;
        var packet = new org.domi.furnace.api.packet.clientbound.ClientboundEntityEventPacket(getEntityId(), breakEvent(slot));
        for (org.bukkit.entity.Player p : players) if (p.isOnline()) ((CraftPlayer) p).furnaceHandle().sendPacket(packet);
    }

    @Override
    public void playPickupItemAnimation(org.bukkit.entity.Item item, int quantity) {
        int taker = getEntityId();
        org.domi.furnace.compat.paper.EntityStates.write(((CraftEntity) item).furnaceHandle(), org.domi.furnace.api.entity.EntityState.class, s -> s.playTakenBy(taker, quantity),
                "LivingEntity#playPickupItemAnimation");
    }
}
