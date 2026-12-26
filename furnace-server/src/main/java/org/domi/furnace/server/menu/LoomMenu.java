// 바닐라 LoomMenu(베틀, loom) — 칸: 0 깃발, 1 염료, 2 무늬 아이템, 3 결과, 4..30 주 인벤토리, 31..39 핫바. 데이터 0 = 고른 무늬 번호.
package org.domi.furnace.server.menu;

import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.recipe.SpecialRecipes;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.LoomMenu")
public class LoomMenu extends AbstractContainerMenu {

    public static final int BANNER_SLOT = 0, DYE_SLOT = 1, PATTERN_SLOT = 2, RESULT_SLOT = 3, INV_SLOT_START = 4, INV_SLOT_END = 31,
            USE_ROW_SLOT_START = 31, USE_ROW_SLOT_END = 40;

    private final int[] blockPos;
    private final BlockAccess access;
    private final DataSlot selectedBannerPatternIndex = DataSlot.standalone();
    private List<String> selectablePatterns = List.of();
    private long lastSoundTime;
    private final Container inputContainer;
    private final Container outputContainer = new SimpleContainer(1) {
        @Override public void setChanged() {
            super.setChanged();
            fireUpdate();   // Paper 는 결과 칸이 바뀔 때도 알린다
        }
    };
    private final Slot bannerSlot, dyeSlot, patternSlot, resultSlot;
    private final MenuPlayer owner;

    /** Paper {@code registerUpdateListener}: 재료가 바뀔 때마다 부른다(하나만, 새로 달면 갈아 끼운다). */
    private Runnable updateListener;

    public void setUpdateListener(Runnable listener) { this.updateListener = listener; }

    private void fireUpdate() {
        if (updateListener != null) updateListener.run();
    }

    public LoomMenu(int containerId, Container playerInventory, MenuPlayer owner, int[] blockPos, BlockAccess access) {
        super("minecraft:loom", containerId);
        this.owner = owner;
        this.blockPos = blockPos;
        this.access = access;
        this.inputContainer = new SimpleContainer(3) {
            @Override public void setChanged() {
                super.setChanged();
                slotsChanged(this);
                fireUpdate();
            }
        };
        bannerSlot = addSlot(new Slot(inputContainer, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return SpecialRecipes.banner(stack) >= 0; }
        });
        dyeSlot = addSlot(new Slot(inputContainer, 1) {
            @Override public boolean mayPlace(ItemStack stack) { return SpecialRecipes.dye(stack) >= 0; }
        });
        patternSlot = addSlot(new Slot(inputContainer, 2) {
            @Override public boolean mayPlace(ItemStack stack) { return patternTag(stack) != null; }
        });
        resultSlot = addSlot(new Slot(outputContainer, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }

            @Override public void onTake(MenuPlayer player, ItemStack stack) {
                bannerSlot.remove(1);
                dyeSlot.remove(1);
                if (!bannerSlot.hasItem() || !dyeSlot.hasItem()) selectedBannerPatternIndex.set(-1);
                long now = access.gameTime();
                if (lastSoundTime != now) {
                    access.playSound("minecraft:ui.loom.take_result");
                    lastSoundTime = now;
                }
                super.onTake(player, stack);
            }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c + r * 9 + 9));
        for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c));
        addDataSlot(selectedBannerPatternIndex);
    }

    /** 무늬 아이템(BannerPatternItem)이면 그 무늬 태그(pattern_item/<이름>), 아니면 null. */
    private static String patternTag(ItemStack s) {
        String n = ItemTools.itemName(s);
        if (!n.endsWith("_banner_pattern")) return null;
        return "minecraft:pattern_item/" + n.substring("minecraft:".length(), n.length() - "_banner_pattern".length());
    }

    public List<String> selectablePatterns() { return selectablePatterns; }

    public int selectablePatternCount() { return selectablePatterns.size(); }

    public int selectedBannerPatternIndex() { return selectedBannerPatternIndex.get(); }

    @Override public int[] containerBlockPos() { return blockPos; }

    @Override public boolean stillValid(MenuPlayer player) {
        if (!checkReachable) return true;   // CraftBukkit: 강제로 연 창은 거리·블록을 보지 않는다
        return access.stillBlock() && player.canReachBlock(blockPos, 4.0);
    }

    @Override
    public boolean clickMenuButton(MenuPlayer player, int id) {
        if (id >= 0 && id < selectablePatterns.size()) {
            selectedBannerPatternIndex.set(id);
            setupResultSlot(selectablePatterns.get(id));
            return true;
        }
        return false;
    }

    public List<String> getSelectablePatterns(ItemStack pattern) {
        String tag = pattern.isEmpty() ? "minecraft:no_item_required" : patternTag(pattern);
        List<String> out = new ArrayList<>();
        if (tag == null) return out;
        if (tag.startsWith("minecraft:pattern_item/") || tag.equals("minecraft:no_item_required")) {
            for (int id : ItemContext.tagEntries("minecraft:banner_pattern", tag)) out.add(ItemContext.name("minecraft:banner_pattern", id));
        }
        return out;
    }

    private boolean isValidPatternIndex(int i) { return i >= 0 && i < selectablePatterns.size(); }

    @Override
    public void slotsChanged(Container container) {
        if (container != inputContainer) return;   // 바닐라는 slotsChanged 를 이렇게 덮어써 broadcastChanges 를 직접 부른다
        ItemStack banner = bannerSlot.getItem(), dye = dyeSlot.getItem(), pattern = patternSlot.getItem();
        if (!banner.isEmpty() && !dye.isEmpty()) {
            int selected = selectedBannerPatternIndex.get();
            boolean valid = isValidPatternIndex(selected);
            List<String> previous = selectablePatterns;
            selectablePatterns = getSelectablePatterns(pattern);
            String sel;
            if (selectablePatterns.size() == 1) {
                selectedBannerPatternIndex.set(0);
                sel = selectablePatterns.get(0);
            } else if (!valid) {
                selectedBannerPatternIndex.set(-1);
                sel = null;
            } else {
                String prev = previous.get(selected);
                int idx = selectablePatterns.indexOf(prev);
                if (idx != -1) {
                    sel = prev;
                    selectedBannerPatternIndex.set(idx);
                } else {
                    sel = null;
                    selectedBannerPatternIndex.set(-1);
                }
            }
            if (sel != null) {
                if (org.domi.furnace.server.item.BannerPatterns.count(banner) >= 6) {
                    selectedBannerPatternIndex.set(-1);
                    resultSlot.set(ItemStack.EMPTY);
                } else {
                    setupResultSlot(sel);
                }
            } else {
                resultSlot.set(ItemStack.EMPTY);
            }
            broadcastChanges();
        } else {
            resultSlot.set(ItemStack.EMPTY);
            selectablePatterns = List.of();
            selectedBannerPatternIndex.set(-1);
        }
        firePrepareResult(owner, resultSlot);
    }

    public void setupResultSlot(String pattern) {
        ItemStack banner = bannerSlot.getItem(), dye = dyeSlot.getItem();
        ItemStack out = ItemStack.EMPTY;
        if (!banner.isEmpty() && !dye.isEmpty()) {
            out = banner.withCount(1);
            NbtCompound had = ItemTools.blockEntityTag(banner), data = had == null ? new NbtCompound() : had.copy();
            NbtList layers = ItemTools.list(data, "Patterns", NbtIo.TAG_COMPOUND);
            while (layers.size() > 20) layers.remove(20);   // Paper
            NbtCompound layer = new NbtCompound();
            layer.putString("Pattern", org.domi.furnace.server.item.BannerPatterns.hash(pattern));
            layer.putInt("Color", SpecialRecipes.dye(dye));
            layers.add(layer);
            out = ItemTools.withBlockEntityTag(out, "minecraft:banner", data);
        }
        if (!out.equals(resultSlot.getItem())) resultSlot.set(out);
    }

    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return result;
        ItemStack stack = slot.getItem();
        result = stack;
        Moved moved;
        if (index == RESULT_SLOT) {
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, true);
            if (!moved.changed()) return ItemStack.EMPTY;
            slot.onQuickCraft(moved.remaining(), result);
        } else if (index == DYE_SLOT || index == BANNER_SLOT || index == PATTERN_SLOT) {
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (SpecialRecipes.banner(stack) >= 0) {
            moved = moveItemStackTo(stack, BANNER_SLOT, BANNER_SLOT + 1, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (SpecialRecipes.dye(stack) >= 0) {
            moved = moveItemStackTo(stack, DYE_SLOT, DYE_SLOT + 1, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (patternTag(stack) != null) {
            moved = moveItemStackTo(stack, PATTERN_SLOT, PATTERN_SLOT + 1, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (index >= INV_SLOT_START && index < INV_SLOT_END) {
            moved = moveItemStackTo(stack, USE_ROW_SLOT_START, USE_ROW_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else {
            moved = moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END, false);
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
        clearContainer(player, inputContainer);
    }
}
