// 바닐라 ItemEntity: 땅에 떨어진 아이템. 중력 0.04·공기 저항 0.98·디딘 블록 미끄러움, 물·용암에서 뜨기, 블록에 끼면 빈 쪽으로
// 밀려나기, 가까운 같은 아이템과 합치기(움직였으면 2틱·아니면 40틱마다), 6000틱 뒤 사라짐, 체력 5(불·선인장·폭발), 플레이어 줍기.
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.item.ItemEntity")
public final class ItemEntity extends Entity {
    /** ItemEntity.ignoreExplosion: 블록 같은 엔티티를 건드리지 않는 폭발은 지나간다. */
    @Override public boolean ignoreExplosion(org.domi.furnace.server.block.Explosion explosion) { return !explosion.shouldAffectBlocklikeEntities(); }

    @Override public boolean isAttackable() { return false; }


    public static final int DATA_ITEM = EntityDataIds.ItemEntity_DATA_ITEM;

    private static final int INFINITE_PICKUP_DELAY = 32767, INFINITE_LIFETIME = -32768;

    /** 바닐라 Age 칸에 안 들어가는 나이(items.despawn-ticks 를 길게 잡은 서버). */
    private static final String LONG_AGE = "Furnace.Age";

    private int age;
    /** Paper {@code ItemEntity.despawnRate}(spigot item-despawn-rate, 기본 6000): 사라지는 나이. */
    private int despawnRate = -1;   // Paper 생성자 값. setItem 이 곧바로 설정(생성자·적재 모두 setItem 을 지난다)

    /** despawnRate 를 정할 때 본 설정 한 벌 — 설정을 다시 읽거나 다른 월드로 가면 달라져 다시 정한다(플러그인이 직접 쓴 값은 그때까지 남는다). */
    private org.domi.furnace.server.config.game.GameValues despawnRules;

    /** furnace.yml items.despawn-ticks(월드별·아이템별, 기본 6000 = spigot item-despawn-rate). -1 이면 사라지지 않는다. */
    private void applyDespawnRules(org.domi.furnace.server.config.game.GameValues g, ItemStack stack) {
        despawnRules = g;
        int rate = g.i(org.domi.furnace.server.config.game.GameKeys.ITEM_DESPAWN, stack.itemId());
        despawnRate = rate < 0 ? Integer.MAX_VALUE : rate;
    }

    private void checkDespawn(org.domi.furnace.server.config.game.GameValues g) {
        if (g != despawnRules) applyDespawnRules(g, getItem());
        if (age >= despawnRate) despawnOrReset();
    }

    private int pickupDelay;
    private int health = 5;
    /** Paper 필드: 몹이 주울 수 있는가(Mob.aiStep 이 본다). */
    public boolean canMobPickup = true;

    /** Paper Frictional.frictionState(0 NOT_SET, 1 FALSE, 2 TRUE) — 저장 키 Paper.FrictionState. */
    public int frictionState;
    private UUID thrower;
    private UUID target;
    public float bobOffs;

    public ItemEntity(ChunkLevel level, int id) {
        super(EntityType.ITEM, level, id);
        this.bobOffs = random.nextFloat() * (float) Math.PI * 2.0F;
        setYRot(random.nextFloat() * 360.0F);
    }

    /** ItemEntity(level, x, y, z, stack): 속도는 레벨 난수로(x·z ±0.1, y 0.2). */
    public ItemEntity(ChunkLevel level, int id, double x, double y, double z, ItemStack stack) {
        this(level, id, x, y, z, stack, level.random().nextDouble() * 0.2 - 0.1, 0.2, level.random().nextDouble() * 0.2 - 0.1);
    }

    public ItemEntity(ChunkLevel level, int id, double x, double y, double z, ItemStack stack, double vx, double vy, double vz) {
        this(level, id);
        setPos(x, y, z);
        setDeltaMovement(vx, vy, vz);
        setItem(stack);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_ITEM, SetEntityData.SERIALIZER_ITEM, ItemStack.EMPTY);
    }

    /** 바닐라 ItemEntity.getName: 커스텀 이름, 없으면 든 아이템의 이름(ItemStack.getItemName — item_name 까지 본다). */
    @Override public org.domi.furnace.api.text.Text getName() {
        var n = getCustomName();
        return n != null ? n : org.domi.furnace.server.item.ItemNames.name(getItem());
    }

    public ItemStack getItem() { return (ItemStack) entityData.get(DATA_ITEM); }

    /** dampensVibrations: 아이템이 #dampens_vibrations(양털 등)면. */
    @Override
    public boolean dampensVibrations() { return org.domi.furnace.server.item.ItemTags.is(getItem(), "minecraft:dampens_vibrations"); }

    public void setItem(ItemStack stack) {
        entityData.set(DATA_ITEM, stack);
        applyDespawnRules(level.game(), stack);
        if (org.domi.furnace.server.item.ProfileFill.needsFill(stack)) org.domi.furnace.server.item.ProfileFill.onStore(stack, this::fillProfile);
    }

    /** 확인 안 된 머리의 스킨 채우기(PlayerHeadItem.verifyComponentsAfterLoad)가 끝났을 때: 이 엔티티를 가진 region 스레드에서 지금 아이템에 fn 을 적용한다. */
    private void fillProfile(java.util.function.UnaryOperator<ItemStack> fn) { fillProfileSafely(fn, 100); }

    /** 지연 실행기 스레드에서 도는 재시도가 던져도 아무도 못 받으므로 여기서 삼키고 DEBUG 로만 남긴다. */
    private void fillProfileSafely(java.util.function.UnaryOperator<ItemStack> fn, int tries) {
        try {
            fillProfile(fn, tries);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(ItemEntity.class).debug("head profile fill on dropped item failed", e);
        }
    }

    private void fillProfile(java.util.function.UnaryOperator<ItemStack> fn, int tries) {
        if (isRemoved()) return;
        // 읽는 사이 다른 region 으로 넘어갔거나 아직 청크에 올라오기 전일 수 있다 — 도착한 region 이 실제로 이 엔티티를 가졌을 때만 쓰고, 아니면 지금 위치로 다시(EntityOps.runOnOwner 와 같다)
        level.runAtEntityOwner(x(), z(), lvl -> {
            try {
                if (lvl.entities().contains(this)) {
                    ItemStack next = fn.apply(getItem());
                    if (next != null) entityData.setQuiet(DATA_ITEM, next);   // 바닐라는 스택을 제자리에서 고쳐(dirty 없이) 메타데이터 패킷이 나가지 않는다(shrinkInPlace 와 같다)
                } else if (!isRemoved() && tries > 0) {
                    // 다른 스레드에서 만들어져 조금 늦게 청크에 오르는 엔티티가 시도를 다 쓰지 않게 50ms(한 틱) 간격으로(최대 약 5초)
                    java.util.concurrent.CompletableFuture.delayedExecutor(50, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() -> fillProfileSafely(fn, tries - 1));
                }
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(ItemEntity.class).debug("head profile fill on dropped item failed", e);
            }
        });
    }

    /** 바닐라는 스택을 제자리에서 줄인다(dirty 없이) — 클라이언트는 다음 갱신 전까지 옛 개수를 본다. */
    private void shrinkInPlace(ItemStack now) { entityData.setQuiet(DATA_ITEM, now); }

    @Override
    protected double defaultGravity() { return 0.04; }

    /** 타 없어질 때는 늘, 그 전에는 10틱마다. */
    @Override
    protected boolean shouldPlayLavaHurtSound() { return health <= 0 || tickCount % 10 == 0; }

    @Override
    public boolean fireImmune() { return !ItemTools.canBeHurtBy(getItem(), "in_fire") || super.fireImmune(); }

    /** 아이템은 0.999999 아래 블록의 미끄러움을 본다. */
    @Override
    public Pos getBlockPosBelowThatAffectsMyMovement() { return getOnPos(0.999999F); }

    @Override
    public void tick() {
        if (getItem().isEmpty()) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        super.tick();
        if (pickupDelay > 0 && pickupDelay != INFINITE_PICKUP_DELAY) pickupDelay--;
        xo = x();
        yo = y();
        zo = z();
        double pvx = vx(), pvy = vy(), pvz = vz();
        if (isInWater() && fluidHeight(true) > 0.1F) {
            setUnderwaterMovement();
        } else if (isInLava() && fluidHeight(false) > 0.1F) {
            setUnderLavaMovement();
        } else {
            applyGravity();
        }
        noPhysics = !level.noCollision(this, boundingBox().deflate(1.0E-7));
        if (noPhysics) moveTowardsClosestSpace(x(), (boundingBox().minY() + boundingBox().maxY()) / 2.0, z());
        if (!onGround() || vx() * vx() + vz() * vz() > 1.0E-5F || (tickCount + id()) % 4 == 0) {
            move(MOVER_SELF, vx(), vy(), vz());
            applyEffectsFromBlocks();
            float f = 0.98F;
            if (frictionState == 1) f = 1.0F;
            else if (onGround()) f = frictionBelow() * 0.98F;
            setDeltaMovement(vx() * f, vy() * 0.98, vz() * f);
            if (onGround() && vy() < 0.0) setDeltaMovement(vx(), vy() * -0.5, vz());
        }
        boolean moved = floor(xo) != floor(x()) || floor(yo) != floor(y()) || floor(zo) != floor(z());
        int interval = moved ? 2 : 40;
        if (tickCount % interval == 0 && isMergable()) mergeWithNeighbours();
        if (age != INFINITE_LIFETIME) age++;
        hasImpulse |= updateInWaterStateAndDoFluidPushing();
        double ddx = vx() - pvx, ddy = vy() - pvy, ddz = vz() - pvz;
        if (ddx * ddx + ddy * ddy + ddz * ddz > 0.01) hasImpulse = true;
        checkDespawn(level.game());
    }

    /** Spigot·Paper ItemEntity.inactiveTick: 줍기 지연·나이만 세고 다 되면 사라진다. */
    @Override
    public void inactiveTick() {
        if (pickupDelay > 0 && pickupDelay != INFINITE_PICKUP_DELAY) pickupDelay--;
        if (age != INFINITE_LIFETIME) age++;
        checkDespawn(level.game());
    }

    /** Paper: 나이가 차면 ItemDespawnEvent 를 부르고, 취소면 나이를 0 으로 되돌려 사라지지 않는다. */
    private void despawnOrReset() {
        if (!level.gameEvents().itemDespawn(this)) {
            age = 0;
            return;
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
    }

    private void setUnderwaterMovement() {
        setDeltaMovement(vx() * 0.99F, vy() + (double) (vy() < 0.06F ? 5.0E-4F : 0.0F), vz() * 0.99F);
    }

    private void setUnderLavaMovement() {
        setDeltaMovement(vx() * 0.95F, vy() + (double) (vy() < 0.06F ? 5.0E-4F : 0.0F), vz() * 0.95F);
    }

    /**
     * mergeWithNeighbours: 상자는 Spigot 식 inflate(r, r - 0.5, r)(merge-radius.item, T-122). 기본 0.5 는 바닐라 inflate(0.5, 0.0, 0.5) 와 같다.
     * 합치는 방향(Spigot 의 "늘 이쪽으로")은 tryToMerge 가 item-merge.always-into-ticking 으로 고른다.
     */
    void mergeWithNeighbours() {
        if (!isMergable()) return;
        double r = level.game().handles().itemMerge();
        for (ItemEntity other : level.getEntitiesOfClass(ItemEntity.class, sortedInflate(boundingBox(), r, r - 0.5, r), e -> e != this && e.isMergable())) {
            if (other.isMergable() && !wallBetween(other)) {
                tryToMerge(other);
                if (isRemoved()) break;
            }
        }
    }

    /** Paper fixes.fix-items-merging-through-walls: 둘 사이가 블록에 막혔으면 합치지 않는다. */
    private boolean wallBetween(ItemEntity other) {
        return level.game().bool(org.domi.furnace.server.config.game.GameKeys.ITEM_WALL_MERGE_FIX)
                && !org.domi.furnace.server.block.Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this),
                        x(), y(), z(), other.x(), other.y(), other.z(), org.domi.furnace.server.block.Clip.FluidMode.NONE).miss();
    }

    /** 바닐라 ItemEntity.changeDimension: 건너간 아이템이 닿자마자 둘레 아이템과 합친다. */
    @Override protected void afterDimensionArrival() { mergeWithNeighbours(); }

    /** 바닐라 AABB 생성자는 min/max 를 정렬한다 — merge-radius.item < 0.375 면 y 가 뒤집히므로 Paper 처럼 정렬된 상자로(T-122 검토 R1). */
    private static AABB sortedInflate(AABB b, double dx, double dy, double dz) {
        return AABB.of(b.minX() - dx, b.minY() - dy, b.minZ() - dz, b.maxX() + dx, b.maxY() + dy, b.maxZ() + dz);
    }

    private boolean isMergable() {
        ItemStack s = getItem();
        return isAlive() && pickupDelay != INFINITE_PICKUP_DELAY && age != INFINITE_LIFETIME && age < despawnRate && s.count() < ItemStackCodecs.maxStackSize(s);
    }

    private void tryToMerge(ItemEntity other) {
        ItemStack mine = getItem(), theirs = other.getItem();
        if (java.util.Objects.equals(target, other.target) && areMergable(mine, theirs)) {
            // Spigot·Paper 는 늘 이쪽으로 모은다(item-merge.always-into-ticking, 기본 켬 — T122-1). 끄면 바닐라
            if (level.game().handles().itemMergeIntoTicking() || theirs.count() < mine.count()) merge(this, mine, other, theirs);
            else merge(other, theirs, this, mine);
        }
    }

    /** areMergable(a, b): 합친 개수가 b 의 최대 이하이고 같은 아이템·컴포넌트. */
    public static boolean areMergable(ItemStack a, ItemStack b) {
        return b.count() + a.count() <= ItemStackCodecs.maxStackSize(b) && a.sameItemSameComponents(b);
    }

    private static void merge(ItemEntity dest, ItemStack destStack, ItemEntity src, ItemStack srcStack) {
        if (!dest.level.gameEvents().itemMerge(src, dest)) return;   // Paper ItemMergeEvent(없어질 쪽, 늘어나는 쪽) 취소
        int n = Math.min(Math.min(ItemStackCodecs.maxStackSize(destStack), 64) - destStack.count(), srcStack.count());
        dest.setItem(destStack.withCount(destStack.count() + n));
        ItemStack left = srcStack.withCount(srcStack.count() - n);
        src.shrinkInPlace(left);
        dest.pickupDelay = Math.max(dest.pickupDelay, src.pickupDelay);
        dest.age = Math.min(dest.age, src.age);
        if (left.isEmpty()) src.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.MERGE);
    }

    @Override protected boolean hurtBody(Damage source, float amount) { return hurtBy(source, amount, null); }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source)) return false;
        if (!level.gameRule("mobGriefing") && attacker instanceof Mob) return false;
        ItemStack s = getItem();
        if (!ItemTools.canBeHurtBy(s, source.type())) return false;
        if (nonLivingDamageCancelled(source, amount, attacker, true, false)) return false;   // Paper: 취소나 0 피해면 그대로(체력은 받은 값으로 깎는다)
        markHurt();
        health = (int) ((float) health - amount);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE, attacker);   // cjh: source.getEntity()
        if (health <= 0) {
            onDestroyed(s);
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
        }
        return true;
    }

    /** Item.onDestroyed(itemEntity): 상자류(container)·꾸러미(bundle_contents)는 안의 아이템을 그 자리에 떨군다. */
    private void onDestroyed(ItemStack s) {
        Object contents = ItemTools.component(s, "minecraft:container");
        if (contents == null) contents = ItemTools.component(s, "minecraft:bundle_contents");
        if (!(contents instanceof java.util.List<?> list)) return;
        for (Object o : list) {
            ItemStack inner = o instanceof ItemStack is ? is : o instanceof java.util.Map<?, ?> m && m.get("item") instanceof ItemStack is ? is : null;
            if (inner != null && !inner.isEmpty()) dropItemEntity(new ItemEntity(level, level.nextEntityId(), x(), y(), z(), inner));
        }
    }

    // ------------------------------------------------------------------ 줍기(playerTouch)

    @Override
    public void playerTouch(Player player) {
        ItemStack s = getItem();
        int count = s.count();
        // Paper(CraftBukkit) ItemEntity.playerTouch: 시도 이벤트 → 옛 PlayerPickupItemEvent → EntityPickupItemEvent 순, 취소 때 줍기 연출(flyAtPlayer)만 따로
        int canHold = player.inventory().canHold(s, ItemStackCodecs.maxStackSize(s));
        int remaining = count - canHold;
        var events = level.gameEvents();
        boolean fly = false;
        if (pickupDelay <= 0) {
            var attempt = events.playerAttemptPickup(player, this, remaining);
            fly = attempt.flyAtPlayer();
            if (attempt.cancelled()) {
                if (fly) player.take(this, count);
                return;
            }
        }
        if (pickupDelay <= 0 && canHold > 0) {
            boolean cannotLoot = !player.vitals().pickUpLoot();
            var legacy = events.playerPickup(player, this, s.withCount(canHold), remaining, cannotLoot);
            fly = legacy.flyAtPlayer();
            if (legacy.cancelled()) {
                if (fly) player.take(this, count);
                return;
            }
            if (!events.entityPickup(player, this, remaining, cannotLoot)) return;
            s = getItem();   // 플러그인이 아이템을 바꿨을 수 있다
            pickupDelay = 0;
        } else if (pickupDelay == 0) {
            pickupDelay = -1;   // Paper: 인벤토리에 한 개도 못 넣으면 이번 접촉은 줍기를 건너뛴다(다음 접촉에 시도 이벤트는 다시 불린다)
        }
        if (pickupDelay != 0 || target != null && !target.equals(player.uuid())) return;
        ItemStack left = player.inventory().add(s, player.hasInfiniteMaterials(), ItemStackCodecs.maxStackSize(s), ItemTools.damage(s) > 0);
        // Inventory.add 는 마지막 시도에서 다 넣었을 때만 참이다 — 일부만 들어가면 스택만 줄고 줍기 처리는 하지 않는다
        if (!left.isEmpty()) {
            if (left.count() != s.count()) shrinkInPlace(left);
            return;
        }
        if (fly) player.take(this, count);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
        player.awardStat("minecraft:picked_up:" + ItemTools.itemName(s), count);
        AdvTriggers.pickedUpByPlayer(this, s.withCount(count), player);   // 바닐라: ServerPlayer.onItemPickup(count 되돌린 스택)
    }

    // ------------------------------------------------------------------ 줍기 지연·수명

    public void setDefaultPickUpDelay() { pickupDelay = 10; }

    public void setNoPickUpDelay() { pickupDelay = 0; }

    public void setNeverPickUp() { pickupDelay = INFINITE_PICKUP_DELAY; }

    public void setPickUpDelay(int ticks) { pickupDelay = ticks; }

    /** 몹이 주울 때 줍기 애니메이션 패킷(take_item_entity)을 보낸다. */
    public void broadcastTake(LivingEntity taker, int count) {
        if (tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.TakeItemEntity(id(), taker.id(), count));
    }

    public boolean hasPickUpDelay() { return pickupDelay > 0; }

    public int pickupDelay() { return pickupDelay; }

    public void setUnlimitedLifetime() { age = INFINITE_LIFETIME; }

    public void setExtendedLifetime() { age = -6000; }

    public void makeFakeItem() {
        setNeverPickUp();
        age = despawnRate - 1;
    }

    public int age() { return age; }

    public void setThrower(Entity e) { thrower = e.uuid(); }

    public void setThrower(UUID u) { thrower = u; }

    public UUID target() { return target; }

    public int health() { return health; }

    /** Paper CraftItem.setHealth: 0 이하면 부서뜨려 지우고(PLUGIN), 아니면 값만 바꾼다. */
    public void setHealthByApi(int v) {
        if (v <= 0) {
            onDestroyed(getItem());
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PLUGIN);
        } else {
            health = v;
        }
    }

    public void setAge(int v) { age = v; }

    public UUID thrower() { return thrower; }

    /** ItemEntity.getOwner: 던진 것(UUID 로 찾는다, 없으면 null). */
    public Targetable getOwnerEntity() { return thrower == null || level() == null ? null : level().getTargetableByUuid(thrower); }

    public void setTarget(UUID u) { target = u; }

    // ------------------------------------------------------------------ 저장

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        if (frictionState != 0) tag.putString("Paper.FrictionState", LivingEntity.FRICTION_NAMES[frictionState]);
        tag.putShort("Health", (short) health);
        tag.putShort("Age", (short) Math.min(age, Short.MAX_VALUE));   // 바닐라 칸은 짧은 수라 32767 을 넘으면 음수(-32768 은 영원)로 뒤집힌다
        if (age > Short.MAX_VALUE) tag.putInt(LONG_AGE, age);
        tag.putShort("PickupDelay", (short) pickupDelay);
        if (thrower != null) tag.putIntArray("Thrower", uuidToInts(thrower));
        if (target != null) tag.putIntArray("Owner", uuidToInts(target));
        ItemStack s = getItem();
        if (!s.isEmpty()) {
            NbtCompound it = new NbtCompound();
            it.putString("id", ItemTools.itemName(s));
            it.putInt("count", s.count());
            NbtCompound components = org.domi.furnace.server.item.ItemNbt.write(s.patch());
            if (components != null) it.putCompound(org.domi.furnace.server.item.ItemNbt.KEY, components);
            tag.putCompound("Item", it);
        }
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        health = tag.contains("Health") ? tag.getShort("Health") : 5;
        if (tag.contains("Paper.FrictionState")) {
            frictionState = java.util.Arrays.asList(LivingEntity.FRICTION_NAMES).indexOf(tag.getString("Paper.FrictionState"));
            if (frictionState < 0) frictionState = 0;
        }
        age = tag.contains(LONG_AGE) ? tag.getInt(LONG_AGE) : tag.getShort("Age");
        if (tag.contains("PickupDelay")) pickupDelay = tag.getShort("PickupDelay");
        if (tag.tags().get("Owner") instanceof int[] o && o.length == 4) target = ints(o);
        if (tag.tags().get("Thrower") instanceof int[] t && t.length == 4) thrower = ints(t);
        ItemStack s = ItemStack.EMPTY;
        if (tag.tags().get("Item") instanceof NbtCompound it && it.tags().get("id") instanceof String name) {
            Integer itemId = ItemContext.id("minecraft:item", name);
            int count = it.tags().get("count") instanceof Number c ? c.intValue() : 1;
            if (itemId != null && itemId > 0 && count > 0) {
                var patch = org.domi.furnace.server.item.ItemNbt.read(it, name, "furnace:components");
                if (patch != null) s = new ItemStack(itemId, count, patch);
            }
        }
        setItem(s);
        if (getItem().isEmpty()) discard();
    }

    private static UUID ints(int[] u) {
        return new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
    }

    @Override public String soundSource() { return "ambient"; }
}
