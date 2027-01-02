// 바닐라 CampfireBlockEntity: 모닥불 위 음식 4칸, 칸마다 굽는 진행(CookingTimes)·목표(CookingTotalTimes). 켜져 있으면 굽고 꺼져 있으면 되감는다.
// 연기 입자(clientTick)는 클라이언트 몫이라 서버에는 없다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.recipe.RecipeManager;

@VanillaPort("net.minecraft.world.level.block.entity.CampfireBlockEntity")
public class CampfireBlockEntity extends ContainerBlockEntity {

    private static final Prop LIT = B.prop("lit");
    public static final String RECIPE_TYPE = "minecraft:campfire_cooking";

    public final int[] cookingProgress = new int[4];
    public final int[] cookingTime = new int[4];
    /** Paper API stopCooking: 칸마다 굽기 진행을 멈췄는가(NBT Paper.StopCooking). */
    public final boolean[] stopCooking = new boolean[4];

    public CampfireBlockEntity(Pos pos, int state) { super("minecraft:campfire", pos, state, 4); }

    @Override public boolean isValid(int state) { return B.isTag(state, "minecraft:campfires"); }

    @Override public String defaultTitleKey() { return "container.campfire"; }

    /** 바닐라는 BaseContainerBlockEntity 가 아니다 — container 만 주고받는다(이름·잠금 없음). */
    @Override
    protected void applyImplicitComponents(ComponentInput in) { copyContainerInto(in.get("minecraft:container"), items); }

    @Override
    protected void collectImplicitComponents(java.util.Map<String, Object> out) { out.put("minecraft:container", containerOf(items)); }

    @Override public boolean ticking() { return true; }

    /** 모닥불에 굽는 레시피(없으면 null). 있으면 RecipePropertySet.CAMPFIRE_INPUT 에도 든 재료다. */
    public static RecipeManager.CookingEntry recipeFor(ItemStack stack, BlockLevel level) {
        return level.recipes() instanceof RecipeManager rm ? rm.findCooking(RECIPE_TYPE, stack) : null;
    }

    /** 바닐라 placeFood: 첫 빈 칸에 한 개(consumeAndReturn)를 올린다. 올렸으면 true(빈 칸이나 레시피가 없으면 false). */
    public boolean placeFood(BlockActor entity, int hand, ItemStack stack, BlockLevel level) {
        for (int i = 0; i < items.length; i++) {
            if (!items[i].isEmpty()) continue;
            // 플러그인 CampfireStartEvent: 칸을 채우기 직전, 처리기가 굽는 목표 틱을 정한다(Paper 와 같은 자리)
            var entry = recipeFor(stack, level);
            if (entry == null) return false;
            cookingTime[i] = level.gameEvents().campfireStart(level.dimension(), pos, stack, entry.id().namespace() + ":" + entry.id().path(),
                    entry.recipe().cookingTime());
            cookingProgress[i] = 0;
            items[i] = stack.withCount(1);
            if (entity == null || !entity.isCreative()) {
                if (entity != null) entity.setItemInHand(hand, stack.withCount(stack.count() - 1));
            }
            level.gameEvent("minecraft:block_change", pos, entity, level.getBlockState(pos));
            markUpdated(level);
            return true;
        }
        return false;
    }

    /** 바닐라 markUpdated: 저장 대상 + sendBlockUpdated(같은 상태 — 블록 갱신과 블록 엔티티 데이터를 다시 보낸다). */
    public void markUpdated(BlockLevel level) {
        setChanged(level);
        level.sendBlockUpdated(pos);
    }

    @Override
    public void tick(BlockLevel level) {
        if (LIT.has(level.getBlockState(pos)) && LIT.is(level.getBlockState(pos))) cookTick(level);
        else cooldownTick(level);
    }

    /** 바닐라 cookTick: 올린 칸마다 +1, 목표에 닿으면 결과(없으면 그 아이템 그대로)를 모닥불 칸에서 떨군다. */
    private void cookTick(BlockLevel level) {
        boolean any = false;
        RecipeManager rm = level.recipes() instanceof RecipeManager r ? r : null;
        for (int i = 0; i < items.length; i++) {
            ItemStack stack = items[i];
            if (stack.isEmpty()) continue;
            any = true;
            if (!stopCooking[i]) cookingProgress[i]++;   // Paper API stopCooking: 진행을 멈춘 칸
            if (cookingProgress[i] >= cookingTime[i]) {
                ItemStack result = stack;
                var entry = rm == null ? null : rm.findCooking(RECIPE_TYPE, stack);
                if (entry != null) result = entry.recipe().result().stack(rm.context());
                level.dropItemStack(pos.x(), pos.y(), pos.z(), result);
                items[i] = ItemStack.EMPTY;
                int s = level.getBlockState(pos);
                level.sendBlockUpdated(pos);   // 바닐라 sendBlockUpdated(pos, s, s, 3) — 같은 상태 setBlock 은 아무것도 보내지 않는다
                level.gameEvent("minecraft:block_change", pos, null, s);
            }
        }
        if (any) setChanged(level);
    }

    /** 바닐라 cooldownTick: 꺼져 있으면 진행을 틱마다 2씩 되감는다. */
    private void cooldownTick(BlockLevel level) {
        boolean any = false;
        for (int i = 0; i < items.length; i++) {
            if (cookingProgress[i] > 0) {
                any = true;
                cookingProgress[i] = Math.clamp(cookingProgress[i] - 2, 0, cookingTime[i]);
            }
        }
        if (any) setChanged(level);
    }

    @Override
    public void load(NbtCompound tag) {
        super.load(tag);
        if (tag.tags().get("CookingTimes") instanceof int[] a) System.arraycopy(a, 0, cookingProgress, 0, Math.min(cookingTime.length, a.length));
        else java.util.Arrays.fill(cookingProgress, 0);
        if (tag.tags().get("CookingTotalTimes") instanceof int[] a) System.arraycopy(a, 0, cookingTime, 0, Math.min(cookingTime.length, a.length));
        else java.util.Arrays.fill(cookingTime, 0);
        if (tag.tags().get("Paper.StopCooking") instanceof byte[] b) {
            boolean[] stop = new boolean[4];
            for (int i = 0; i < b.length && i < 4; i++) stop[i] = b[i] == 1;
            System.arraycopy(stop, 0, stopCooking, 0, Math.min(stopCooking.length, b.length));
        }
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        super.saveAdditional(tag);
        tag.putIntArray("CookingTimes", cookingProgress.clone());
        tag.putIntArray("CookingTotalTimes", cookingTime.clone());
        // Paper 는 늘 적지만 하나도 안 멈췄으면 바닐라 저장물과 바이트까지 같게 적지 않는다(없음 = 모두 false 로 읽힌다)
        if (stopCooking[0] || stopCooking[1] || stopCooking[2] || stopCooking[3]) {
            byte[] b = new byte[4];
            for (int i = 0; i < 4; i++) b[i] = (byte) (stopCooking[i] ? 1 : 0);
            tag.putByteArray("Paper.StopCooking", b);
        }
    }

    /** 바닐라 getUpdatePacket: ClientboundBlockEntityDataPacket.create(this). */
    @Override public boolean hasUpdatePacket() { return true; }

    /** getUpdateTag: 클라이언트가 올린 음식을 그리도록 Items 만(바닐라 saveAllItems alwaysPut). */
    @Override
    public NbtCompound updateTag() {
        NbtCompound t = new NbtCompound();
        saveAdditional(t);
        t.tags().remove("CookingTimes");
        t.tags().remove("CookingTotalTimes");
        t.tags().remove("Paper.StopCooking");
        t.tags().remove("CustomName");
        t.tags().remove("lock");
        return t;
    }

    /** 컴포넌트로 옮겨지는 저장 항목(removeComponentsFromTag). */
    @Override
    public void removeComponentsFromTag(NbtCompound tag) {
        tag.tags().remove("Items");
    }
}
