// 바닐라 ComposterBlock: 퇴비통. 퇴비 아이템을 넣으면 확률로 한 단계(level 0..7) 오르고, 7 이 되면 20틱 뒤 8(완성), 비우면 뼛가루.
package org.domi.furnace.server.block.types;

import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;

@VanillaPort("net.minecraft.world.level.block.ComposterBlock")
public class ComposterBlock extends BlockBehavior {

    static final Prop LEVEL = B.prop("level");
    public static final int READY = 8, MAX_LEVEL = 7;

    /** COMPOSTABLES: 아이템 번호 → 성공 확률. */
    private static final Map<Integer, Float> COMPOSTABLES = new HashMap<>();
    static {
        add(0.3F, "jungle_leaves oak_leaves spruce_leaves dark_oak_leaves pale_oak_leaves acacia_leaves cherry_leaves birch_leaves azalea_leaves mangrove_leaves "
                + "oak_sapling spruce_sapling birch_sapling jungle_sapling acacia_sapling cherry_sapling dark_oak_sapling pale_oak_sapling mangrove_propagule "
                + "beetroot_seeds dried_kelp short_grass kelp melon_seeds pumpkin_seeds seagrass sweet_berries glow_berries wheat_seeds moss_carpet pale_moss_carpet pale_hanging_moss "
                + "pink_petals small_dripleaf hanging_roots mangrove_roots torchflower_seeds pitcher_pod wildflowers leaf_litter firefly_bush bush cactus_flower short_dry_grass tall_dry_grass");
        add(0.5F, "dried_kelp_block tall_grass flowering_azalea_leaves cactus sugar_cane vine nether_sprouts weeping_vines twisting_vines melon_slice glow_lichen");
        add(0.65F, "sea_pickle lily_pad pumpkin carved_pumpkin melon apple beetroot carrot cocoa_beans potato wheat brown_mushroom red_mushroom "
                + "mushroom_stem crimson_fungus warped_fungus nether_wart crimson_roots warped_roots shroomlight dandelion poppy blue_orchid allium "
                + "azure_bluet red_tulip orange_tulip white_tulip pink_tulip oxeye_daisy cornflower lily_of_the_valley wither_rose fern sunflower "
                + "lilac rose_bush peony large_fern spore_blossom azalea moss_block pale_moss_block big_dripleaf open_eyeblossom closed_eyeblossom");
        add(0.85F, "hay_block brown_mushroom_block red_mushroom_block nether_wart_block warped_wart_block flowering_azalea bread baked_potato cookie "
                + "torchflower pitcher_plant");
        add(1.0F, "cake pumpkin_pie");
    }

    private static void add(float chance, String items) {
        for (String i : items.split(" ")) COMPOSTABLES.put(ItemContext.id("minecraft:item", i), chance);
    }

    /** 그 아이템 번호의 퇴비 확률(퇴비가 안 되면 -1 — 바닐라 COMPOSTABLES.defaultReturnValue). */
    public static float compostChance(int itemId) {
        Float c = COMPOSTABLES.get(itemId);
        return c == null ? -1F : c;
    }

    /** 퇴비가 되는 아이템인가. */
    public static boolean isCompostable(ItemStack stack) { return !stack.isEmpty() && COMPOSTABLES.containsKey(stack.itemId()); }

    public ComposterBlock(int block) { super(block); }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (LEVEL.intValue(state) == MAX_LEVEL) level.scheduleTick(pos, block, 20);
    }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        int lvl = LEVEL.intValue(state);
        if (lvl < READY && isCompostable(stack)) {
            if (lvl < MAX_LEVEL) {
                int ns = addItem(player, player == null ? null : player.handle() instanceof org.domi.furnace.server.entity.Rider r ? r : null, state, level, pos, stack);
                if (ns < 0) return InteractionResult.PASS;   // Paper: EntityChangeBlockEvent 를 막았다 — 아이템·통계 그대로
                level.levelEvent(null, 1500, pos, state != ns ? 1 : 0);
                player.awardStat("minecraft:used:" + org.domi.furnace.server.item.ItemTools.itemName(stack));
                if (!player.instabuild()) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        if (LEVEL.intValue(state) == READY) {
            extractProduce(player, null, state, level, pos);   // 플레이어는 CraftBukkit 도 묻지 않는다
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** insertItem(호퍼 등): 7 미만이고 퇴비 아이템이면 넣고 하나 줄인다(돌려준 상태가 새 상태). */
    public static int insertItem(BlockActor entity, int state, BlockLevel level, ItemStack stack, Pos pos) {
        if (LEVEL.intValue(state) < MAX_LEVEL && isCompostable(stack)) return addItem(entity, null, state, level, pos, stack);
        return state;
    }

    /**
     * 주민이 넣을 때의 insertItem — 단계가 오를 때 EntityChangeBlockEvent(주체 who)를 묻고, 막으면 -1(넣지 않았다 — 부른 쪽은 아이템을 줄이지 않는다,
     * Paper 의 null). 확률에 진 경우는 바닐라처럼 같은 상태를 돌려준다(아이템은 준다).
     */
    public static int insertItemBy(org.domi.furnace.server.entity.Rider who, int state, BlockLevel level, ItemStack stack, Pos pos) {
        if (LEVEL.intValue(state) < MAX_LEVEL && isCompostable(stack)) return addItem(null, who, state, level, pos, stack);
        return state;
    }

    /** extractProduce: 뼛가루 아이템을 위로 내놓고 비운다. */
    public static int extractProduce(BlockActor entity, org.domi.furnace.server.entity.Rider who, int state, BlockLevel level, Pos pos) {
        // CraftBukkit: 플레이어가 아닌 엔티티(주민)가 비우면 먼저 EntityChangeBlockEvent(빈 퇴비통) — 막으면 그대로
        if (who != null && !(who instanceof org.domi.furnace.server.entity.Player) && !B.entityChange(level, who, pos, LEVEL.withInt(state, 0))) return state;
        RandomSource r = level.random();
        // Vec3.atLowerCornerWithOffset(pos, 0.5, 1.01, 0.5).offsetRandom(random, 0.7F)
        double x = pos.x() + 0.5 + (double) ((r.nextFloat() - 0.5F) * 0.7F);
        double y = pos.y() + 1.01 + (double) ((r.nextFloat() - 0.5F) * 0.7F);
        double z = pos.z() + 0.5 + (double) ((r.nextFloat() - 0.5F) * 0.7F);
        if (level instanceof org.domi.furnace.server.block.ChunkLevel cl) {
            var ie = new org.domi.furnace.server.entity.ItemEntity(cl, cl.nextEntityId(), x, y, z, B.stack("minecraft:bone_meal", 1));
            ie.setDefaultPickUpDelay();
            cl.addFreshEntity(ie);
        } else {   // 엔티티를 담지 못하는 레벨 — ItemEntity 생성자의 처음 속도 난수 2번만
            r.nextDouble();
            r.nextDouble();
        }
        int ns = empty(entity, state, level, pos);
        level.playSound(null, pos, "minecraft:block.composter.empty", "blocks", 1.0F, 1.0F);
        return ns;
    }

    static int empty(BlockActor entity, int state, BlockLevel level, Pos pos) {
        int ns = LEVEL.withInt(state, 0);
        level.setBlock(pos, ns, 3);
        level.gameEvent("minecraft:block_change", pos, entity, ns);
        return ns;
    }

    /** who: 넣는 엔티티·플레이어(호퍼면 null). 단계가 오를 때 그 주체의 EntityChangeBlockEvent 를 막으면 -1(Paper 의 null). */
    static int addItem(BlockActor entity, org.domi.furnace.server.entity.Rider who, int state, BlockLevel level, Pos pos, ItemStack stack) {
        int lvl = LEVEL.intValue(state);
        float chance = COMPOSTABLES.getOrDefault(stack.itemId(), -1.0F);
        var ge = level.gameEvents();
        boolean raise;
        if (ge.wantsCompostEvent()) {
            // Paper: 난수를 먼저 뽑고(늘) 플러그인 CompostItemEvent/EntityCompostItemEvent 가 단계가 오를지를 바꾼다 — 구독자가 있을 때만 이 순서
            double roll = level.random().nextDouble();
            raise = (lvl == 0 && chance > 0.0F) || roll < chance;
            int verdict = ge.compostItem(who, level.dimension(), pos, stack, raise);
            if (verdict < 0) return -1;
            raise = verdict == 1;
        } else {
            raise = !((lvl != 0 || !(chance > 0.0F)) && !(level.random().nextDouble() < chance));
        }
        if (!raise) return state;
        int nl = lvl + 1;
        int ns = LEVEL.withInt(state, nl);
        if (who != null && !B.entityChange(level, who, pos, ns)) return -1;
        level.setBlock(pos, ns, 3);
        level.gameEvent("minecraft:block_change", pos, entity, ns);
        if (nl == MAX_LEVEL) level.scheduleTick(pos, B.block(state), 20);
        return ns;
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (LEVEL.intValue(state) == MAX_LEVEL) {
            level.setBlock(pos, LEVEL.cycle(state), 3);
            level.playSound(null, pos, "minecraft:block.composter.ready", "blocks", 1.0F, 1.0F);
        }
    }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) { return LEVEL.intValue(state); }

    /** OutputContainer.setChanged 의 ComposterBlock.empty(null, …): 용기를 만들 때의 상태로 비운다. 칸 용기는 HopperBlockEntity.ComposterInv. */
    public static int emptyFromHopper(int state, BlockLevel level, Pos pos) { return empty(null, state, level, pos); }
}
