package net.minecraft.world.level.storage.loot;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * 전리품 표(바닐라 {@code LootTable}) — 서버 데이터 팩의 표를 이름으로 가리키는 손잡이다. 굴리기({@code getRandomItems})는 서버 다리 하나
 * ({@code ChunkInternals#lootRoll})로 하므로 바닐라와 같은 난수·조건·함수를 서버가 쓴다. 표 객체를 얻는 길(서버 등록부)은 서버 영역 shim 이다.
 * {@code getRandomItemsRaw}·{@code fill(Container, …)} 도 같은 다리를 지난다. 손잡이의 내용({@code pools}·{@code functions})은 서버에 있어 그것을 읽는
 * 길({@code RandomSource}·{@code LootContext} 를 받는 굴리기, 코덱으로 쓰기)은 UnsupportedNmsCall 이다.
 * <p>플러그인이 {@code LootTable.lootTable()…build()} 나 코덱으로 만든 표는 내용을 스스로 들고 있고, 굴리기도 Paper 몸통(LootPool·조건·함수)이 그 자리에서 한다.
 */
class LootTable {

    public static final LootContextParamSet DEFAULT_PARAM_SET = LootContextParamSets.ALL_PARAMS;
    public static final long RANDOMIZE_SEED = 0L;
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(LootTable.class);
    public static final LootTable EMPTY = new LootTable(LootContextParamSets.EMPTY, "minecraft:empty", new LootPool[0], new LootItemFunction[0]);

    final LootContextParamSet paramSet;
    final ResourceLocation randomSequence;
    /** 내용. Paper 몸통이 읽는 {@code pools}·{@code functions} 는 이 두 칸으로 이어지고(필드 리다이렉트), 서버 표의 손잡이면 던진다. */
    private final LootPool[] furnacePools;
    private final LootItemFunction[] furnaceFunctions;
    private final BiFunction<ItemStack, LootContext, ItemStack> compositeFunction;
    /** 서버 데이터 팩 표의 이름(내용을 스스로 든 표면 null). */
    private final String furnaceId;

    private LootTable(LootContextParamSet paramSet, String furnaceId, LootPool[] pools, LootItemFunction[] functions) {
        this.paramSet = paramSet;
        this.randomSequence = null;
        this.furnacePools = pools;
        this.furnaceFunctions = functions;
        this.compositeFunction = (stack, context) -> stack;
        this.furnaceId = furnaceId;
    }

    LootTable(LootContextParamSet paramSet, ResourceLocation randomSequence, LootPool[] pools, LootItemFunction[] functions) {
        this.paramSet = paramSet;
        this.randomSequence = randomSequence;
        this.furnacePools = pools;
        this.furnaceFunctions = functions;
        this.compositeFunction = LootItemFunctions.compose(functions);
        this.furnaceId = null;
    }

    /** 호환 모듈 전용: {@code pools}. 서버 표의 손잡이는 조용히 빈 표로 읽히지 않게 던진다. */
    public static LootPool[] furnacePools(LootTable self) {
        self.requireContents();
        return self.furnacePools;
    }

    /** 호환 모듈 전용: {@code functions}({@link #furnacePools} 와 같은 규칙). */
    public static LootItemFunction[] furnaceFunctions(LootTable self) {
        self.requireContents();
        return self.furnaceFunctions;
    }

    private void requireContents() {
        if (furnacePools == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LootTable", "the pools of data pack loot table " + furnaceId
                    + " live on the server - roll it with getRandomItems(LootParams), getRandomItemsRaw(LootParams, Consumer) or fill");
        }
    }

    /** 전체 껍데기가 이 클래스에 옮겨 놓는 Paper 몸통(난수 순서까지 그대로). 컴파일 머리에는 없는 멤버라 손잡이로 부르고, 내용을 든 표를 처음 굴릴 때 찾는다. */
    private static final class PaperBodies {
        private static final MethodHandle ROLL = find("getRandomItems", void.class, LootContext.class, Consumer.class);
        private static final MethodHandle ROLL_RAW = find("getRandomItemsRaw", void.class, LootContext.class, Consumer.class);
        private static final MethodHandle EMPTY_SLOTS = find("getAvailableSlots", List.class, net.minecraft.world.Container.class, RandomSource.class);
        private static final MethodHandle SHUFFLE = find("shuffleAndSplitItems", void.class, ObjectArrayList.class, int.class, RandomSource.class);

        private static MethodHandle find(String name, Class<?> result, Class<?>... args) {
            try {
                return MethodHandles.lookup().findVirtual(LootTable.class, name, MethodType.methodType(result, args));
            } catch (ReflectiveOperationException e) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LootTable#" + name, "a plugin-built loot table rolls with the copied Paper bodies, which this shell world does not have");
            }
        }

        static void roll(LootTable table, LootContext context, Consumer<ItemStack> output) {
            try {
                ROLL.invokeExact(table, context, output);
            } catch (Throwable e) {
                throw rethrow(e);
            }
        }

        static void rollRaw(LootTable table, LootContext context, Consumer<ItemStack> output) {
            try {
                ROLL_RAW.invokeExact(table, context, output);
            } catch (Throwable e) {
                throw rethrow(e);
            }
        }

        @SuppressWarnings("unchecked")
        static List<Integer> emptySlots(LootTable table, net.minecraft.world.Container container, RandomSource random) {
            try {
                return (List<Integer>) (List) EMPTY_SLOTS.invokeExact(table, container, random);
            } catch (Throwable e) {
                throw rethrow(e);
            }
        }

        static void shuffleAndSplit(LootTable table, ObjectArrayList<ItemStack> items, int slots, RandomSource random) {
            try {
                SHUFFLE.invokeExact(table, items, slots, random);
            } catch (Throwable e) {
                throw rethrow(e);
            }
        }

        @SuppressWarnings("unchecked")
        private static <E extends Throwable> RuntimeException rethrow(Throwable e) throws E { throw (E) e; }
    }

    /** 호환 모듈 전용: 데이터 팩 표 이름({@code minecraft:chests/simple_dungeon})의 손잡이. */
    public static LootTable furnaceOf(String id, LootContextParamSet paramSet) {
        return new LootTable(paramSet, id, null, null);
    }

    /** 내용을 든 표의 굴리기 자리(바닐라: 씨앗이 0 이면 표의 난수열, 그것도 없으면 월드 난수). */
    private LootContext context(LootParams params, long seed) { return new LootContext.Builder(params).withOptionalRandomSeed(seed).create(randomSequence); }

    public LootContextParamSet getParamSet() { return paramSet; }

    public ObjectArrayList<ItemStack> getRandomItems(LootParams params) { return getRandomItems(params, RANDOMIZE_SEED); }

    public ObjectArrayList<ItemStack> getRandomItems(LootParams params, long seed) {
        ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
        getRandomItems(params, seed, out::add);
        return out;
    }

    public void getRandomItems(LootParams params, Consumer<ItemStack> output) { getRandomItems(params, RANDOMIZE_SEED, output); }

    public void getRandomItems(LootParams params, long seed, Consumer<ItemStack> output) {
        if (furnaceId == null) {
            PaperBodies.roll(this, context(params, seed), output);
            return;
        }
        for (var r : bridgeCall(params, seed, "LootTable#getRandomItems", 0, null, false, null)) output.accept(ItemStack.fromFurnace(r, r.amount()));
    }

    /** 바닐라 getRandomItemsRaw(LootParams, Consumer): 표 함수까지 적용하고 스택을 나누지 않는다. */
    public void getRandomItemsRaw(LootParams params, Consumer<ItemStack> output) {
        if (furnaceId == null) {
            PaperBodies.rollRaw(this, context(params, RANDOMIZE_SEED), output);
            return;
        }
        for (var r : bridgeCall(params, RANDOMIZE_SEED, "LootTable#getRandomItemsRaw", 1, null, false, null)) output.accept(r.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(r, r.amount()));
    }

    /** 바닐라 fill(Container, LootParams, long): 빈 칸에 표 결과를 바닐라 난수 순서대로 채운다(가득 차면 경고하고 멈춤). */
    public void fill(net.minecraft.world.Container container, LootParams params, long seed) { fillInventory(container, params, seed, false); }

    /** Paper fillInventory: fill 과 같되 LootGenerateEvent 의 plugin 값을 받는다(CraftLootTable.fillInventory 는 true). */
    public void fillInventory(net.minecraft.world.Container container, LootParams params, long seed, boolean plugin) {
        if (furnaceId == null) {
            fillHere(container, params, seed, plugin);
            return;
        }
        int n = container.getContainerSize();
        List<org.domi.furnace.api.item.ItemStack> contents = new java.util.ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ItemStack s = container.getItem(i);
            contents.add(s.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : s.furnaceValue());
        }
        List<org.domi.furnace.api.item.ItemStack> after = bridgeCall(params, seed, "LootTable#fill", 2, contents, plugin, container);
        for (int i = 0; i < n; i++) {
            if (after.get(i) == contents.get(i)) continue;   // 건드리지 않은 칸
            container.setItem(i, after.get(i).isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(after.get(i), after.get(i).amount()));
        }
    }

    /** 내용을 든 표로 채우기: 굴리고, LootGenerateEvent 를 묻고, 난수로 고른 빈 칸에 뒤에서부터 넣는다(가득 차면 경고하고 멈춤). */
    private void fillHere(net.minecraft.world.Container container, LootParams params, long seed, boolean plugin) {
        LootContext context = context(params, seed);
        List<org.bukkit.inventory.ItemStack> rolled = new java.util.ArrayList<>();
        PaperBodies.roll(this, context, stack -> rolled.add(org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(stack)));
        var random = context.getRandom();
        var event = lootEvent(container, params, rolled, plugin);
        if (!event.callEvent()) return;
        ObjectArrayList<ItemStack> items = new ObjectArrayList<>();
        for (var stack : event.getLoot()) items.add(org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(stack));
        List<Integer> slots = PaperBodies.emptySlots(this, container, random);
        PaperBodies.shuffleAndSplit(this, items, slots.size(), random);
        for (ItemStack stack : items) {
            if (slots.isEmpty()) {
                LOGGER.warn("Tried to over-fill a container");
                return;
            }
            container.setItem(slots.remove(slots.size() - 1), stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
    }

    private org.bukkit.event.world.LootGenerateEvent lootEvent(net.minecraft.world.Container container, LootParams params, List<org.bukkit.inventory.ItemStack> rolled, boolean plugin) {
        var values = params.furnaceValues();
        var origin = (net.minecraft.world.phys.Vec3) values.get(LootContextParams.ORIGIN);
        var looted = (net.minecraft.world.entity.Entity) values.get(LootContextParams.THIS_ENTITY);
        var attacker = (net.minecraft.world.entity.Entity) values.get(LootContextParams.ATTACKING_ENTITY);
        if (origin == null) origin = looted.position();
        org.bukkit.World world = params.getLevel().getWorld();
        var context = new org.bukkit.loot.LootContext.Builder(new org.bukkit.Location(world, origin.x, origin.y, origin.z)).luck(params.getLuck());
        if (attacker != null && attacker.getBukkitEntity() instanceof org.bukkit.entity.HumanEntity killer) context.killer(killer);
        if (looted != null) context.lootedEntity(looted.getBukkitEntity());
        return new org.bukkit.event.world.LootGenerateEvent(world, looted == null ? null : looted.getBukkitEntity(), container.getOwner(), craftLootTable(params), context.build(), rolled, plugin);
    }

    /** 이벤트가 넘기는 Bukkit 짝: 이 표가 데이터 팩 표 가운데 있으면 그 이름, 아니면 null. */
    private org.bukkit.craftbukkit.CraftLootTable craftLootTable(LootParams params) {
        ResourceLocation id = params.getLevel().getServer().getLootData().lootTableToKey.get(this);
        return id == null ? null : new org.bukkit.craftbukkit.CraftLootTable(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(id), this);
    }

    /** kind 0 = getRandomItems(스택 나눔), 1 = getRandomItemsRaw, 2 = fill(contents 가 칸 내용). */
    private List<org.domi.furnace.api.item.ItemStack> bridgeCall(LootParams params, long seed, String what, int kind, List<org.domi.furnace.api.item.ItemStack> contents, boolean plugin, net.minecraft.world.Container container) {
        var values = params.furnaceValues();
        var tool = (ItemStack) values.get(LootContextParams.TOOL);
        var origin = (net.minecraft.world.phys.Vec3) values.get(LootContextParams.ORIGIN);
        var thisEntity = (net.minecraft.world.entity.Entity) values.get(LootContextParams.THIS_ENTITY);
        var lastPlayer = (net.minecraft.world.entity.Entity) values.get(LootContextParams.LAST_DAMAGE_PLAYER);
        var attacker = (net.minecraft.world.entity.Entity) values.get(LootContextParams.ATTACKING_ENTITY);
        var direct = (net.minecraft.world.entity.Entity) values.get(LootContextParams.DIRECT_ATTACKING_ENTITY);
        var state = (net.minecraft.world.level.block.state.BlockState) values.get(LootContextParams.BLOCK_STATE);
        var damage = (net.minecraft.world.damagesource.DamageSource) values.get(LootContextParams.DAMAGE_SOURCE);
        String damageType = damage == null ? null : damage.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse(null);
        org.domi.furnace.api.entity.Entity damageEntity = damage == null ? null : apiEntity(damage.getEntity());
        org.domi.furnace.api.entity.Entity damageDirect = damage == null ? null : apiEntity(damage.getDirectEntity());
        var blockEntity = (net.minecraft.world.level.block.entity.BlockEntity) values.get(LootContextParams.BLOCK_ENTITY);
        var api = new ChunkInternals.LootRollParams(
                origin == null ? null : new double[] {origin.x, origin.y, origin.z},
                tool == null ? null : tool.furnaceValue(),
                apiEntity(thisEntity), apiEntity(lastPlayer), apiEntity(attacker), apiEntity(direct),
                state == null ? null : state.furnaceStateId(),
                (Float) values.get(LootContextParams.EXPLOSION_RADIUS), (Integer) values.get(LootContextParams.ENCHANTMENT_LEVEL),
                (Boolean) values.get(LootContextParams.ENCHANTMENT_ACTIVE), params.getLuck(),
                damageType, damageEntity, damageDirect,
                blockEntity == null ? null : blockEntity.getBlockState().furnaceStateId(),
                blockEntity == null ? null : blockEntity.furnaceSaveForLoot(),
                params.furnaceDynamicDrops());
        var world = params.getLevel().getWorld().furnaceHandle();
        // 엔티티는 주인 스레드에서만 읽는다 — 첫 엔티티의 주인 스레드에서 굴린다(다른 엔티티가 다른 구역이면 서버가 ThreadOwnershipException)
        org.domi.furnace.api.entity.Entity owner = firstNonNull(api.thisEntity(), api.lastDamagePlayer(), api.attackingEntity(), api.directAttackingEntity(), api.damageEntity(), api.damageDirectEntity());
        java.util.function.Supplier<List<org.domi.furnace.api.item.ItemStack>> roll = () -> kind == 0 ? org.domi.furnace.compat.nms.NmsChunks.bridge().lootRoll(world, furnaceId, api, seed)
                : kind == 1 ? org.domi.furnace.compat.nms.NmsChunks.bridge().lootRollRaw(world, furnaceId, api, seed)
                : org.domi.furnace.compat.nms.NmsChunks.bridge().lootFill(world, furnaceId, api, seed, contents, plugin, container == null ? null : (java.util.function.Supplier<Object>) container::getOwner);
        // 개체가 있으면 그 주인 스레드, 없고 위치가 있으면 그 칸의 청크를 가진 스레드(위치·바이옴 조건이 거짓으로 답하지 않게), 둘 다 없으면 그대로
        List<org.domi.furnace.api.item.ItemStack> rolled = owner != null
                ? org.domi.furnace.compat.nms.NmsEntities.call(world, owner, what, roll)
                : origin != null
                        ? org.domi.furnace.compat.nms.NmsOwner.call(world, (int) Math.floor(origin.x), (int) Math.floor(origin.y), (int) Math.floor(origin.z), what, roll)
                        : roll.get();
        return rolled;
    }

    private static org.domi.furnace.api.entity.Entity apiEntity(net.minecraft.world.entity.Entity e) { return e == null ? null : e.getBukkitEntity().furnaceHandle(); }

    private static org.domi.furnace.api.entity.Entity firstNonNull(org.domi.furnace.api.entity.Entity... es) {
        for (var e : es) if (e != null) return e;
        return null;
    }
}
