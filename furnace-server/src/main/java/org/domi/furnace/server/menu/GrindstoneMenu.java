// 바닐라 GrindstoneMenu(숫돌, grindstone) — 칸: 0·1 재료, 2 결과, 3..29 주 인벤토리, 30..38 핫바.
package org.domi.furnace.server.menu;

import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.GrindstoneMenu")
public class GrindstoneMenu extends AbstractContainerMenu {

    public static final int INPUT_SLOT = 0, ADDITIONAL_SLOT = 1, RESULT_SLOT = 2, INV_SLOT_START = 3, INV_SLOT_END = 30,
            USE_ROW_SLOT_START = 30, USE_ROW_SLOT_END = 39;

    private final Container resultSlots = new ResultContainer(new SimpleContainer(1));
    private final Container repairSlots;
    private final int[] blockPos;
    private final BlockAccess access;
    private final MenuPlayer owner;

    public GrindstoneMenu(int containerId, Container playerInventory, MenuPlayer owner, int[] blockPos, BlockAccess access) {
        super("minecraft:grindstone", containerId);
        this.owner = owner;
        this.blockPos = blockPos;
        this.access = access;
        this.repairSlots = new SimpleContainer(2) {
            @Override public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        addSlot(new InputSlot(repairSlots, 0));
        addSlot(new InputSlot(repairSlots, 1));
        addSlot(new Slot(resultSlots, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }

            @Override public void onTake(MenuPlayer player, ItemStack stack) {
                access.awardExperience(experienceAmount());
                access.levelEvent(1042);
                repairSlots.set(0, ItemStack.EMPTY);
                repairSlots.set(1, ItemStack.EMPTY);
            }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c + r * 9 + 9));
        for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c));
    }

    /** 내구도가 있거나 마법이 부여된 책이거나 인챈트가 있어야 놓을 수 있다. */
    private static final class InputSlot extends Slot {
        InputSlot(Container c, int i) { super(c, i); }

        @Override public boolean mayPlace(ItemStack stack) { return ItemTools.isDamageable(stack) || EnchantTools.isBook(stack) || ItemTools.isEnchanted(stack); }
    }

    @Override public int[] containerBlockPos() { return blockPos; }

    @Override public boolean stillValid(MenuPlayer player) {
        if (!checkReachable) return true;   // CraftBukkit: 강제로 연 창은 거리·블록을 보지 않는다
        return access.stillBlock() && player.canReachBlock(blockPos);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == repairSlots) createResult();
        firePrepareResult(owner, slots.get(2));
    }

    public void createResult() {
        resultSlots.set(0, computeResult(repairSlots.get(0), repairSlots.get(1)));
        broadcastChanges();
    }

    private ItemStack computeResult(ItemStack a, ItemStack b) {
        if (a.isEmpty() && b.isEmpty() || a.count() > 1 || b.count() > 1) return ItemStack.EMPTY;
        if (a.isEmpty() || b.isEmpty()) {
            ItemStack one = a.isEmpty() ? b : a;
            return EnchantTools.isBook(one) || ItemTools.isEnchanted(one) ? removeNonCurses(one, ItemTools.damage(one), 1) : ItemStack.EMPTY;
        }
        if (a.itemId() != b.itemId()) return ItemStack.EMPTY;
        int max = ItemTools.maxDamage(a);
        int damage = Math.max(max - (max - ItemTools.damage(a) + max - ItemTools.damage(b) + max * 5 / 100), 0);
        ItemStack merged = mergeEnchants(a, b);
        int count = 1;
        if (!ItemTools.isDamageable(merged)) {
            if (!Stacks.matches(a, b) || Stacks.maxStack(merged) == 1) return ItemStack.EMPTY;   // Paper: 겹칠 수 없는 아이템은 둘로 늘리지 않는다
            count = 2;
        }
        return removeNonCurses(merged, damage, count);
    }

    private static ItemStack mergeEnchants(ItemStack target, ItemStack source) {
        ItemStack out = target;
        for (var e : EnchantTools.forCrafting(source).entrySet()) {
            if (!EnchantTools.isCurse(e.getKey()) || ItemTools.enchantmentLevel(out, e.getKey()) == 0) out = EnchantTools.enchant(out, e.getKey(), e.getValue());
        }
        return out;
    }

    private static ItemStack removeNonCurses(ItemStack item, int damage, int amount) {
        ItemStack s = item.withCount(amount).withoutTagKey("Enchantments").withoutTagKey("StoredEnchantments");
        s = damage > 0 ? ItemTools.withDamage(s, damage) : s.withoutTagKey("Damage");
        Map<String, Integer> curses = new LinkedHashMap<>(EnchantTools.forCrafting(item));
        curses.keySet().removeIf(k -> !EnchantTools.isCurse(k));
        s = ItemTools.withRepairCost(EnchantTools.set(s, curses), 0);
        if (EnchantTools.isBook(s) && curses.isEmpty()) {   // 인챈트 책 → 책(붙인 이름만 옮긴다)
            s = new ItemStack(ItemContext.id("minecraft:item", "minecraft:book"), 1);
            if (ItemTools.hasCustomName(item)) s = ItemTools.withCustomName(s, ItemTools.customName(item));
        }
        for (int i = 0; i < curses.size(); i++) s = ItemTools.withRepairCost(s, AnvilMenu.calculateIncreasedRepairCost(ItemTools.repairCost(s)));
        return s;
    }

    /** 결과를 꺼낼 때 나오는 경험치: 저주가 아닌 인챈트의 최소 비용 합의 절반(올림) + 난수. */
    private int experienceAmount() {
        int total = cost(repairSlots.get(0)) + cost(repairSlots.get(1));
        if (total > 0) {
            int half = (int) Math.ceil(total / 2.0);
            return half + access.nextInt(half);
        }
        return 0;
    }

    private int cost(ItemStack s) {
        int total = 0;
        for (var e : EnchantTools.forCrafting(s).entrySet()) {
            if (!EnchantTools.isCurse(e.getKey())) total += owner.enchantmentMinCost(e.getKey(), e.getValue());
        }
        return total;
    }

    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return result;
        ItemStack stack = slot.getItem();
        result = stack;
        ItemStack in0 = repairSlots.get(0), in1 = repairSlots.get(1);
        Moved moved;
        if (index == RESULT_SLOT) {
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, true);
            if (!moved.changed()) return ItemStack.EMPTY;
            slot.onQuickCraft(moved.remaining(), result);
        } else if (index != INPUT_SLOT && index != ADDITIONAL_SLOT) {
            if (!in0.isEmpty() && !in1.isEmpty()) {
                if (index >= INV_SLOT_START && index < INV_SLOT_END) {
                    moved = moveItemStackTo(stack, USE_ROW_SLOT_START, USE_ROW_SLOT_END, false);
                    if (!moved.changed()) return ItemStack.EMPTY;
                } else {
                    moved = moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END, false);
                    if (!moved.changed()) return ItemStack.EMPTY;
                }
            } else {
                moved = moveItemStackTo(stack, INPUT_SLOT, RESULT_SLOT, false);
                if (!moved.changed()) return ItemStack.EMPTY;
            }
        } else {
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        }
        stack = moved.remaining();
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setCountInPlace(stack);
        if (stack.count() == result.count()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return result;
    }

    @Override
    public void removed(MenuPlayer player) {
        super.removed(player);
        clearContainer(player, repairSlots);
    }
}
