package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals.AdvancementTriggerArgs;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 플레이어 발전 과제(2026-12-18, 설계 docs/compat/player-advancements-shim-2026-12-18.md).
 * <ul>
 * <li>{@code ServerPlayer.advancements} 리다이렉트: 플레이어마다 하나인 {@link PlayerAdvancements} 보기(서버 진행으로 이어진다).</li>
 * <li>트리거 연결 줄(8-server-commands-stats.links): 바닐라 {@code <트리거>.trigger(player, …)} 마다 인자를 API 값으로 바꿔 서버 트리거로 보낸다 —
 * 기준 판정은 서버가 게임 진행과 같은 코드로 한다(바닐라 리스너 표·술어를 shim 에서 돌리지 않는다). 트리거 이름은 그 객체의 등록 이름
 * ({@code CriterionTrigger.getId} — 같은 클래스가 여러 이름을 가진다: PlayerTrigger 의 location·tick … ).</li>
 * </ul>
 * 상대 엔티티 값은 그 엔티티 주인 스레드에서 떠야 한다: 이 스레드가 주인이 아니면 플레이어가 아닌 첫 엔티티의 주인 스레드로 넘겨 기다린다
 * ({@link NmsEntities#call} — region 스레드가 다른 region 을 기다리면 ThreadOwnershipException, 전리품 굴리기와 같다). 판정은 플레이어 주인 스레드에서 한다.
 */
public final class NmsAdvancements {
    private NmsAdvancements() {}

    // 보기는 플레이어 객체를 붙들고 있으므로 표는 보기를 약하게 든다: 아무도 안 든 보기는 거둬지고(나간 플레이어가 남지 않는다)
    // 누가 든 동안은 같은 객체다. 서버 진행은 보기 밖(서버)에 있어 새로 만든 보기도 같은 진행을 본다.
    private static final java.lang.ref.ReferenceQueue<PlayerAdvancements> GONE = new java.lang.ref.ReferenceQueue<>();
    private static final Map<UUID, ViewRef> ONLINE = new ConcurrentHashMap<>();
    private static final Map<ServerPlayer, java.lang.ref.WeakReference<PlayerAdvancements>> DETACHED = new java.util.WeakHashMap<>();

    private static final class ViewRef extends java.lang.ref.WeakReference<PlayerAdvancements> {
        final UUID id;
        ViewRef(UUID id, PlayerAdvancements v) { super(v, GONE); this.id = id; }
    }

    /** {@code ServerPlayer.advancements}: 그 플레이어의 발전 과제 보기(같은 플레이어면 같은 객체 — 되살아난 플레이어 객체로 다시 단다, 바닐라 setPlayer). */
    public static PlayerAdvancements playerAdvancements(ServerPlayer self) {
        for (java.lang.ref.Reference<?> r; (r = GONE.poll()) != null; ) ONLINE.remove(((ViewRef) r).id, r);
        if (self.furnaceDetached()) {
            synchronized (DETACHED) {
                var ref = DETACHED.get(self);
                PlayerAdvancements a = ref == null ? null : ref.get();
                if (a == null) DETACHED.put(self, new java.lang.ref.WeakReference<>(a = new PlayerAdvancements(self)));
                return a;
            }
        }
        UUID id = self.getUUID();
        PlayerAdvancements[] made = new PlayerAdvancements[1];
        ONLINE.compute(id, (k, old) -> {
            PlayerAdvancements v = old == null ? null : old.get();
            if (v != null) { made[0] = v; return old; }
            made[0] = new PlayerAdvancements(self);
            return new ViewRef(k, made[0]);
        });
        PlayerAdvancements a = made[0];
        a.setPlayer(self);
        return a;
    }

    /** 월드 밖 플레이어로 생성자가 만든 스스로 든 객체: 그 플레이어의 {@code advancements} 로 삼는다(Bukkit 진행 읽기·이벤트가 같은 진행을 본다). */
    public static void detachedAdvancements(ServerPlayer self, PlayerAdvancements own) {
        synchronized (DETACHED) {
            DETACHED.put(self, new java.lang.ref.WeakReference<>(own));
        }
    }

    /** 월드 밖 플레이어의 {@code CraftPlayer.getAdvancementProgress}: 그 플레이어의 발전 과제 객체에서 읽고 쓴다. 모르는 과제면 null. */
    public static org.bukkit.advancement.AdvancementProgress detachedProgress(ServerPlayer self, org.bukkit.advancement.Advancement advancement) {
        var key = advancement.getKey();
        Advancement holder = net.minecraft.server.MinecraftServer.getServer().getAdvancements().getAdvancement(new ResourceLocation(key.getNamespace(), key.getKey()));
        if (holder == null) return null;
        PlayerAdvancements own = playerAdvancements(self);
        return new org.bukkit.advancement.AdvancementProgress() {
            @Override public org.bukkit.advancement.Advancement getAdvancement() { return advancement; }
            @Override public boolean isDone() { return own.getOrStartProgress(holder).isDone(); }
            @Override public boolean awardCriteria(String criteria) { return own.award(holder, criteria); }
            @Override public boolean revokeCriteria(String criteria) { return own.revoke(holder, criteria); }

            @Override
            public java.util.Date getDateAwarded(String criteria) {
                var one = own.getOrStartProgress(holder).getCriterion(criteria);
                return one == null || one.getObtained() == null ? null : one.getObtained();
            }

            @Override public Collection<String> getRemainingCriteria() { return names(own.getOrStartProgress(holder).getRemainingCriteria()); }
            @Override public Collection<String> getAwardedCriteria() { return names(own.getOrStartProgress(holder).getCompletedCriteria()); }
        };
    }

    private static Collection<String> names(Iterable<String> it) {
        List<String> out = new ArrayList<>();
        it.forEach(out::add);
        return java.util.Collections.unmodifiableList(out);
    }

    /**
     * 바닐라 stopListening 의 앞 절반: 등록된 트리거마다 {@code removePlayerListeners(advancements)}(Paper 몸통 — SimpleCriterionTrigger 는 criterionData 에서,
     * 플러그인 트리거는 자기 표에서 뗀다).
     */
    public static void removeTriggerListeners(PlayerAdvancements advancements) {
        var reg = triggers();
        if (reg == null) return;
        try {
            Class<?> type = Class.forName("net.minecraft.advancements.CriterionTrigger", false, NmsAdvancements.class.getClassLoader());
            var remove = java.lang.invoke.MethodHandles.publicLookup().findVirtual(type, "removePlayerListeners",
                    java.lang.invoke.MethodType.methodType(void.class, PlayerAdvancements.class));
            for (Object t : reg) remove.invoke(t, advancements);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("removePlayerListeners", t);
        }
    }

    /** 스스로 든 객체의 registerListener·removeListener: 그 기준의 트리거에 리스너를 붙이거나 뗀다(트리거 형식은 전체 껍데기에만 있어 이름으로 부른다). */
    public static void triggerListener(PlayerAdvancements advancements, Advancement holder, String name, Object criterion, boolean add) {
        try {
            ClassLoader loader = NmsAdvancements.class.getClassLoader();
            Object instance = criterion.getClass().getMethod("getTrigger").invoke(criterion);
            if (instance == null) return;
            Class<?> instances = Class.forName("net.minecraft.advancements.CriterionTriggerInstance", false, loader);
            Object id = instances.getMethod("getCriterion").invoke(instance);
            Object trigger = Class.forName("net.minecraft.advancements.CriteriaTriggers", true, loader).getMethod("getCriterion", ResourceLocation.class).invoke(null, id);
            if (trigger == null) return;
            Class<?> listener = Class.forName("net.minecraft.advancements.CriterionTrigger$Listener", false, loader);
            Object one = listener.getConstructor(instances, Advancement.class, String.class)
                    .newInstance(instance, holder, name);
            Class.forName("net.minecraft.advancements.CriterionTrigger", false, loader)
                    .getMethod(add ? "addPlayerListener" : "removePlayerListener", PlayerAdvancements.class, listener).invoke(trigger, advancements, one);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw new IllegalStateException("criterion listener", e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("criterion listener", e);
        }
    }

    /** 바닐라 AdvancementRewards.grant(전체 껍데기의 Paper 몸통). */
    public static void grant(Object rewards, ServerPlayer player) {
        try {
            rewards.getClass().getMethod("grant", ServerPlayer.class).invoke(rewards, player);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw new IllegalStateException("AdvancementRewards.grant", e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AdvancementRewards.grant", e);
        }
    }

    // ------------------------------------------------------------------ 트리거 이름

    /** 바닐라 CriteriaTriggers.all(이름으로 찾는다 — 트리거 형식은 전체 껍데기에만 있다). 껍데기가 없으면 null. */
    private static Iterable<?> triggers() {
        try {
            return (Iterable<?>) Class.forName("net.minecraft.advancements.CriteriaTriggers", true, NmsAdvancements.class.getClassLoader()).getMethod("all").invoke(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** 그 트리거 객체의 이름(바닐라 CriterionTrigger.getId). 등록되지 않은 객체(플러그인이 new 만 한 것)는 null. */
    static String triggerId(Object trigger) {
        try {
            ClassLoader loader = NmsAdvancements.class.getClassLoader();
            Object id = Class.forName("net.minecraft.advancements.CriterionTrigger", false, loader).getMethod("getId").invoke(trigger);
            Object known = Class.forName("net.minecraft.advancements.CriteriaTriggers", true, loader).getMethod("getCriterion", ResourceLocation.class).invoke(null, id);
            return known == trigger ? id.toString() : null;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CriterionTrigger#getId", e);
        }
    }

    // ------------------------------------------------------------------ 보내기

    /** 값 묶음 짓개(트리거마다 쓰는 칸만). */
    private static final class Args {
        Entity entity, entity2, entity3;
        List<Entity> entities;
        ItemStack item;
        List<ItemStack> items;
        BlockState state;
        BlockPos pos;
        Vec3 position;
        int value;
        double distanceSqr;
        float dealt, taken;
        boolean blocked;
        DamageSource damage;
        String id, id2;
    }

    private static void send(Object trigger, ServerPlayer player, String what, Args a) {
        if (player.furnaceDetached()) return;   // 월드 밖 플레이어는 서버 발전 과제가 없다
        String id = triggerId(trigger);
        if (id == null) return;
        var apiPlayer = (org.domi.furnace.api.entity.Player) player.getBukkitEntity().furnaceHandle();
        var damage = a.damage;
        var args = new AdvancementTriggerArgs(api(a.entity), api(a.entity2), api(a.entity3), apiAll(a.entities),
                a.item == null ? null : a.item.furnaceValue(), stacks(a.items),
                a.state == null ? null : a.state.furnaceStateId(), a.pos == null ? null : new int[] {a.pos.getX(), a.pos.getY(), a.pos.getZ()},
                a.position == null ? null : new double[] {a.position.x, a.position.y, a.position.z}, a.value, a.distanceSqr,
                a.dealt, a.taken, a.blocked,
                damage == null ? null : damage.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse(null), damage == null ? null : api(damage.getEntity()),
                damage == null ? null : api(damage.getDirectEntity()), a.id, a.id2);
        Runnable call = () -> NmsChunks.bridge().advancementTrigger(apiPlayer, id, args);
        org.domi.furnace.api.entity.Entity owner = firstForeign(args);
        if (owner == null) call.run();
        else NmsEntities.call(owner.world(), owner, what, () -> { call.run(); return null; });
    }

    /** 주인 스레드에서 값을 떠야 하는 첫 엔티티(플레이어는 어느 스레드에서나 뜬다 — 서버 KillCredit 과 같다). 이 스레드가 주인이면 null. */
    private static org.domi.furnace.api.entity.Entity firstForeign(AdvancementTriggerArgs a) {
        List<org.domi.furnace.api.entity.Entity> all = new ArrayList<>();
        all.add(a.entity());
        all.add(a.entity2());
        all.add(a.entity3());
        if (a.entities() != null) all.addAll(a.entities());
        all.add(a.damageEntity());
        all.add(a.damageDirect());
        for (var e : all) {
            if (e == null || e instanceof org.domi.furnace.api.entity.Player) continue;
            return e.isOwnedByCurrentThread() ? null : e;
        }
        return null;
    }

    private static org.domi.furnace.api.entity.Entity api(Entity e) { return e == null ? null : e.getBukkitEntity().furnaceHandle(); }

    private static List<org.domi.furnace.api.entity.Entity> apiAll(List<Entity> es) {
        if (es == null) return null;
        List<org.domi.furnace.api.entity.Entity> out = new ArrayList<>(es.size());
        for (Entity e : es) out.add(api(e));
        return out;
    }

    private static List<org.domi.furnace.api.item.ItemStack> stacks(List<ItemStack> ss) {
        if (ss == null) return null;
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(ss.size());
        for (ItemStack s : ss) out.add(s.furnaceValue());
        return out;
    }

    private static Args args() { return new Args(); }

    // ------------------------------------------------------------------ 연결 줄 대상(트리거 클래스마다 하나, 인자는 바닐라 trigger 그대로)

    /** PlayerTrigger·StartRidingTrigger: (player). */
    @LinkTarget(check = "api", mutates = true)
    public static void playerOnly(Object self, ServerPlayer player) { send(self, player, "PlayerTrigger#trigger", args()); }

    /** KilledTrigger: (player, entity, killingBlow). */
    @LinkTarget(check = "api", mutates = true)
    public static void killed(Object self, ServerPlayer player, Entity entity, DamageSource source) {
        var a = args();
        a.entity = entity;
        a.damage = source;
        send(self, player, "KilledTrigger#trigger", a);
    }

    /** EnterBlockTrigger·SlideDownBlockTrigger: (player, state). */
    @LinkTarget(check = "api", mutates = true)
    public static void blockState(Object self, ServerPlayer player, BlockState state) {
        var a = args();
        a.state = state;
        send(self, player, "EnterBlockTrigger#trigger", a);
    }

    /** InventoryChangeTrigger: (player, inventory, changed) — 바닐라처럼 넘겨받은 인벤토리의 칸 전부를 센다. */
    @LinkTarget(check = "api", mutates = true)
    public static void inventoryChanged(Object self, ServerPlayer player, Inventory inventory, ItemStack changed) {
        var a = args();
        a.item = changed;
        a.items = new ArrayList<>(inventory.getContainerSize());
        for (int i = 0; i < inventory.getContainerSize(); i++) a.items.add(inventory.getItem(i));
        send(self, player, "InventoryChangeTrigger#trigger", a);
    }

    /** RecipeUnlockedTrigger: (player, recipe). */
    @LinkTarget(check = "api", mutates = true)
    public static void recipeUnlocked(Object self, ServerPlayer player, Recipe<?> recipe) {
        var a = args();
        a.id = recipe.getId().toString();
        send(self, player, "RecipeUnlockedTrigger#trigger", a);
    }

    /** RecipeCraftedTrigger: (player, recipeId, ingredients). */
    @LinkTarget(check = "api", mutates = true)
    public static void recipeCrafted(Object self, ServerPlayer player, ResourceLocation recipe, List<ItemStack> ingredients) {
        var a = args();
        a.id = recipe.toString();
        a.items = ingredients;
        send(self, player, "RecipeCraftedTrigger#trigger", a);
    }

    /** PlayerHurtEntityTrigger: (player, entity, source, dealt, taken, blocked). */
    @LinkTarget(check = "api", mutates = true)
    public static void playerHurtEntity(Object self, ServerPlayer player, Entity entity, DamageSource source, float dealt, float taken, boolean blocked) {
        var a = args();
        a.entity = entity;
        a.damage = source;
        a.dealt = dealt;
        a.taken = taken;
        a.blocked = blocked;
        send(self, player, "PlayerHurtEntityTrigger#trigger", a);
    }

    /** EntityHurtPlayerTrigger: (player, source, dealt, taken, blocked). */
    @LinkTarget(check = "api", mutates = true)
    public static void entityHurtPlayer(Object self, ServerPlayer player, DamageSource source, float dealt, float taken, boolean blocked) {
        var a = args();
        a.damage = source;
        a.dealt = dealt;
        a.taken = taken;
        a.blocked = blocked;
        send(self, player, "EntityHurtPlayerTrigger#trigger", a);
    }

    /** EnchantedItemTrigger·ItemDurabilityTrigger: (player, stack, 수 — 레벨·새 피해 값). */
    @LinkTarget(check = "api", mutates = true)
    public static void itemValue(Object self, ServerPlayer player, ItemStack stack, int value) {
        var a = args();
        a.item = stack;
        a.value = value;
        send(self, player, "ItemDurabilityTrigger#trigger", a);
    }

    /** ConsumeItemTrigger·FilledBucketTrigger·ShotCrossbowTrigger·UsedTotemTrigger·UsingItemTrigger: (player, stack). */
    @LinkTarget(check = "api", mutates = true)
    public static void item(Object self, ServerPlayer player, ItemStack stack) {
        var a = args();
        a.item = stack;
        send(self, player, "ConsumeItemTrigger#trigger", a);
    }

    /** BrewedPotionTrigger: (player, potion). */
    @LinkTarget(check = "api", mutates = true)
    public static void brewedPotion(Object self, ServerPlayer player, net.minecraft.world.item.alchemy.Potion potion) {
        var a = args();
        a.id = net.minecraft.core.RegistryAccess.SERVER.registryOrThrow(net.minecraft.core.registries.Registries.POTION).getKey(potion).toString();
        send(self, player, "BrewedPotionTrigger#trigger", a);
    }

    /** ConstructBeaconTrigger: (player, level). */
    @LinkTarget(check = "api", mutates = true)
    public static void constructBeacon(Object self, ServerPlayer player, int level) {
        var a = args();
        a.value = level;
        send(self, player, "ConstructBeaconTrigger#trigger", a);
    }

    /** UsedEnderEyeTrigger: (player, strongholdPos) — 바닐라처럼 플레이어와 그 칸의 수평 거리 제곱. */
    @LinkTarget(check = "api", mutates = true)
    public static void usedEnderEye(Object self, ServerPlayer player, BlockPos pos) {
        var a = args();
        double dx = player.getX() - pos.getX(), dz = player.getZ() - pos.getZ();
        a.distanceSqr = dx * dx + dz * dz;
        send(self, player, "UsedEnderEyeTrigger#trigger", a);
    }

    /** SummonedEntityTrigger·EffectsChangedTrigger: (player, entity — effects_changed 는 null 가능). */
    @LinkTarget(check = "api", mutates = true)
    public static void entity(Object self, ServerPlayer player, Entity entity) {
        var a = args();
        a.entity = entity;
        send(self, player, "SummonedEntityTrigger#trigger", a);
    }

    /** TameAnimalTrigger: (player, animal). */
    @LinkTarget(check = "api", mutates = true)
    public static void tameAnimal(Object self, ServerPlayer player, net.minecraft.world.entity.animal.Animal animal) {
        var a = args();
        a.entity = animal;
        send(self, player, "TameAnimalTrigger#trigger", a);
    }

    /** BredAnimalsTrigger: (player, parent, partner, child — null 가능). */
    @LinkTarget(check = "api", mutates = true)
    public static void bredAnimals(Object self, ServerPlayer player, net.minecraft.world.entity.animal.Animal parent, net.minecraft.world.entity.animal.Animal partner,
                                   net.minecraft.world.entity.AgeableMob child) {
        var a = args();
        a.entity = parent;
        a.entity2 = partner;
        a.entity3 = child;
        send(self, player, "BredAnimalsTrigger#trigger", a);
    }

    /** CuredZombieVillagerTrigger: (player, zombie, villager). */
    @LinkTarget(check = "api", mutates = true)
    public static void curedZombieVillager(Object self, ServerPlayer player, net.minecraft.world.entity.monster.Zombie zombie, net.minecraft.world.entity.npc.Villager villager) {
        var a = args();
        a.entity = zombie;
        a.entity2 = villager;
        send(self, player, "CuredZombieVillagerTrigger#trigger", a);
    }

    /** TradeTrigger: (player, villager, stack). */
    @LinkTarget(check = "api", mutates = true)
    public static void trade(Object self, ServerPlayer player, net.minecraft.world.entity.npc.AbstractVillager villager, ItemStack stack) {
        var a = args();
        a.entity = villager;
        a.item = stack;
        send(self, player, "TradeTrigger#trigger", a);
    }

    /** ChangeDimensionTrigger: (player, from, to). */
    @LinkTarget(check = "api", mutates = true)
    public static void changedDimension(Object self, ServerPlayer player, ResourceKey<?> from, ResourceKey<?> to) {
        var a = args();
        a.id = from.location().toString();
        a.id2 = to.location().toString();
        send(self, player, "ChangeDimensionTrigger#trigger", a);
    }

    /** ItemUsedOnLocationTrigger·AnyBlockInteractionTrigger: (player, pos, tool) — 바닐라처럼 그 칸의 지금 블록 상태를 함께 본다. */
    @LinkTarget(check = "api", mutates = true)
    public static void location(Object self, ServerPlayer player, BlockPos pos, ItemStack tool) {
        var a = args();
        a.pos = pos;
        a.state = player.serverLevel().getBlockState(pos);
        a.item = tool;
        send(self, player, "ItemUsedOnLocationTrigger#trigger", a);
    }

    /** DefaultBlockInteractionTrigger: (player, pos) — 도구 없이. */
    @LinkTarget(check = "api", mutates = true)
    public static void defaultBlockUse(Object self, ServerPlayer player, BlockPos pos) {
        var a = args();
        a.pos = pos;
        a.state = player.serverLevel().getBlockState(pos);
        send(self, player, "DefaultBlockInteractionTrigger#trigger", a);
    }

    /** DistanceTrigger: (player, startPos) — 끝점은 부르는 순간의 플레이어 위치. */
    @LinkTarget(check = "api", mutates = true)
    public static void distance(Object self, ServerPlayer player, Vec3 start) {
        var a = args();
        a.position = start;
        send(self, player, "DistanceTrigger#trigger", a);
    }

    /** LevitationTrigger: (player, startPos, duration). */
    @LinkTarget(check = "api", mutates = true)
    public static void levitation(Object self, ServerPlayer player, Vec3 start, int duration) {
        var a = args();
        a.position = start;
        a.value = duration;
        send(self, player, "LevitationTrigger#trigger", a);
    }

    /** FallAfterExplosionTrigger: (player, startPos, cause — null 가능). */
    @LinkTarget(check = "api", mutates = true)
    public static void fallAfterExplosion(Object self, ServerPlayer player, Vec3 start, Entity cause) {
        var a = args();
        a.position = start;
        a.entity = cause;
        send(self, player, "FallAfterExplosionTrigger#trigger", a);
    }

    /** FishingRodHookedTrigger: (player, rod, hook, loot) — 서버가 낚시찌에 걸린 엔티티(없으면 낚시찌)를 문맥으로 본다. */
    @LinkTarget(check = "api", mutates = true)
    public static void fishingRodHooked(Object self, ServerPlayer player, ItemStack rod, net.minecraft.world.entity.projectile.FishingHook hook, Collection<ItemStack> loot) {
        var a = args();
        a.item = rod;
        a.entity = hook;
        a.items = new ArrayList<>(loot);
        send(self, player, "FishingRodHookedTrigger#trigger", a);
    }

    /** ChanneledLightningTrigger·KilledByCrossbowTrigger: (player, victims). */
    @LinkTarget(check = "api", mutates = true)
    public static void victims(Object self, ServerPlayer player, Collection<? extends Entity> victims) {
        var a = args();
        a.entities = new ArrayList<>(victims);
        send(self, player, "KilledByCrossbowTrigger#trigger", a);
    }

    /** BeeNestDestroyedTrigger: (player, state, tool, bees). */
    @LinkTarget(check = "api", mutates = true)
    public static void beeNestDestroyed(Object self, ServerPlayer player, BlockState state, ItemStack tool, int bees) {
        var a = args();
        a.state = state;
        a.item = tool;
        a.value = bees;
        send(self, player, "BeeNestDestroyedTrigger#trigger", a);
    }

    /** TargetBlockTrigger: (player, projectile, hitPos, signal) — 바닐라 조건은 맞은 위치를 보지 않는다. */
    @LinkTarget(check = "api", mutates = true)
    public static void targetHit(Object self, ServerPlayer player, Entity projectile, Vec3 hit, int signal) {
        var a = args();
        a.entity = projectile;
        a.value = signal;
        send(self, player, "TargetBlockTrigger#trigger", a);
    }

    /** LootTableTrigger: (player, lootTable). */
    @LinkTarget(check = "api", mutates = true)
    public static void lootTable(Object self, ServerPlayer player, ResourceKey<?> table) {
        var a = args();
        a.id = table.location().toString();
        send(self, player, "LootTableTrigger#trigger", a);
    }

    /** PickedUpItemTrigger·PlayerInteractTrigger: (player, stack, entity — null 가능). */
    @LinkTarget(check = "api", mutates = true)
    public static void itemEntity(Object self, ServerPlayer player, ItemStack stack, Entity entity) {
        var a = args();
        a.item = stack;
        a.entity = entity;
        send(self, player, "PickedUpItemTrigger#trigger", a);
    }

    /** LightningStrikeTrigger: (player, lightning, bystanders). */
    @LinkTarget(check = "api", mutates = true)
    public static void lightningStrike(Object self, ServerPlayer player, net.minecraft.world.entity.LightningBolt lightning, List<Entity> bystanders) {
        var a = args();
        a.entity = lightning;
        a.entities = bystanders;
        send(self, player, "LightningStrikeTrigger#trigger", a);
    }
}
