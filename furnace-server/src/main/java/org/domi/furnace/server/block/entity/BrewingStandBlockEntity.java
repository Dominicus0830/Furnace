// 바닐라 BrewingStandBlockEntity: 병 3칸 + 재료 + 블레이즈 가루 연료. 연료 20회분, 재료를 넣으면 400틱 뒤 병이 바뀐다.
package org.domi.furnace.server.block.entity;

import java.util.Arrays;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CraftRemainders;
import org.domi.furnace.server.item.PotionBrewing;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.BrewingStandBlockEntity")
public class BrewingStandBlockEntity extends ContainerBlockEntity {

    private static final Prop[] HAS_BOTTLE = {B.prop("has_bottle_0"), B.prop("has_bottle_1"), B.prop("has_bottle_2")};

    /** 남은 양조 시간 · 남은 연료 횟수 (바닐라 data 0, 1). */
    public int brewTime, fuel;
    /** Paper recipeBrewTime: 저장하지 않는다. */
    public int recipeBrewTime = 400;
    /** 마지막으로 돈 게임 시각(CraftBukkit lastTick 자리, 아직 안 돌았으면 -1). */
    private long tickedGameTime = -1;
    /** 플러그인이 "이 시각까지 돌렸다"고 적은 때만 다음 틱에 그 뒤로 지난 만큼 줄인다. 평소에는 바닐라처럼 1씩 줄인다. */
    private boolean tickedByPlugin;

    public long tickedGameTime() { return tickedGameTime; }

    public void tickedGameTime(long time) {
        tickedGameTime = time;
        tickedByPlugin = true;
    }
    private boolean[] lastPotionCount;
    private int ingredientItem = -1;

    public BrewingStandBlockEntity(Pos pos, int state) { super("minecraft:brewing_stand", pos, state, 5); }

    @Override public boolean isValid(int state) { return B.is(state, "brewing_stand"); }

    @Override public String defaultTitleKey() { return "container.brewing"; }

    @Override public boolean ticking() { return true; }

    @Override
    public void load(NbtCompound tag) {
        super.load(tag);
        brewTime = tag.getShort("BrewTime");   // 재료는 기억하지 않는다 — 다시 불러온 양조대는 처음부터 다시 끓인다
        fuel = tag.getByte("Fuel");
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        super.saveAdditional(tag);
        tag.putShort("BrewTime", (short) brewTime);
        tag.putByte("Fuel", (byte) fuel);
    }

    private boolean[] bottles() {
        boolean[] b = new boolean[3];
        for (int i = 0; i < 3; i++) b[i] = !items[i].isEmpty();
        return b;
    }

    private boolean isBrewable() {
        ItemStack ing = items[3];
        if (ing.isEmpty() || !PotionBrewing.isIngredient(ing)) return false;
        for (int i = 0; i < 3; i++) if (!items[i].isEmpty() && PotionBrewing.hasMix(items[i], ing)) return true;
        return false;
    }

    private void doBrew(BlockLevel level) {
        ItemStack ing = items[3];
        ItemStack[] results = new ItemStack[3];
        for (int i = 0; i < 3; i++) results[i] = PotionBrewing.mix(ing, items[i]);
        // 플러그인 BrewEvent: 취소하면 병도 재료도 그대로, 처리기가 고친 결과(Paper getResults)가 병 칸에 들어간다
        if (!level.gameEvents().brew(level.dimension(), pos, items, results, fuel)) return;
        System.arraycopy(results, 0, items, 0, 3);
        ItemStack rest = ing.withCount(ing.count() - 1);
        // 바닐라는 하나 줄인 스택에 남는 아이템을 묻는다 — 마지막 한 개였으면 공기라서 유리병이 남지 않는다
        ItemStack remainder = CraftRemainders.of(rest);
        if (!remainder.isEmpty()) level.dropItemStack(pos.x(), pos.y(), pos.z(), remainder);   // Containers.dropItemStack(level, 칸 모서리 좌표, 남는 아이템)
        items[3] = rest;
        level.levelEvent(null, 1035, pos, 0);
    }

    @Override
    public void tick(BlockLevel level) {
        ItemStack fuelStack = items[4];
        if (fuel <= 0 && "minecraft:blaze_powder".equals(org.domi.furnace.server.item.ItemTools.itemName(fuelStack))) {
            var burn = level.gameEvents().brewingFuel(level.dimension(), pos, fuelStack, 20);   // 플러그인 BrewingStandFuelEvent
            if (burn == null) return;
            fuel = burn.fuelPower();
            if (fuel > 0 && burn.consuming()) FurnaceBlockEntity.putBack(items, 4, fuelStack, fuelStack.withCount(fuelStack.count() - 1));
            setChanged(level);
        }
        int elapsed = tickedByPlugin ? (int) (level.gameTime() - tickedGameTime) : 1;
        tickedByPlugin = false;
        tickedGameTime = level.gameTime();
        boolean brewable = isBrewable();
        boolean brewing = brewTime > 0;
        ItemStack ing = items[3];
        if (brewing) {
            brewTime -= elapsed;
            boolean done = brewTime <= 0;
            if (done && brewable) {
                doBrew(level);
                setChanged(level);
            } else if (!brewable || ing.itemId() != ingredientItem) {
                brewTime = 0;
                setChanged(level);
            }
        } else if (brewable && fuel > 0) {
            fuel--;
            // 플러그인 BrewingStartEvent: 남은 시간·레시피 시간을 처리기가 바꾼다(Paper 와 같은 자리, 연료를 줄인 직후)
            var start = level.gameEvents().brewingStart(level.dimension(), pos, ing, 400);
            brewTime = start.brewingTime();
            recipeBrewTime = start.recipeBrewTime();
            ingredientItem = ing.itemId();
            setChanged(level);
        }
        boolean[] now = bottles();
        if (!Arrays.equals(now, lastPotionCount)) {
            lastPotionCount = now;
            int state = level.getBlockState(pos);
            if (!B.is(state, "brewing_stand")) return;
            for (int i = 0; i < 3; i++) state = HAS_BOTTLE[i].with(state, now[i]);
            blockState = state;
            level.setBlock(pos, state, 2);
        }
    }
}
