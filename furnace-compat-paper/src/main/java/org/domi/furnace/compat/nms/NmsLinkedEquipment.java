package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.entity.LivingEntityState;

/**
 * 생물의 {@code equipment}(1.21.5 부터 손·방어구·동물 갑옷·안장이 한 묶음): 월드에 있으면 서버 엔티티의 장비 칸이 사실이다. 읽으면 칸에 묶인
 * 스택({@link ItemStack#liveContainerSlot})을 주고, 쓰면 소리·이벤트 없이 그 칸을 바꾼다(바닐라는 표 칸만 바꾼다). 플레이어는 인벤토리 칸이 사실이라 그리로 넘긴다
 * (바닐라 PlayerEquipment 도 주 손을 고른 칸에서 읽는다).
 *
 * <p>월드 밖(12-22): 쓰기는 월드 밖 상태(DetachedEntityHandle)에 기록돼 넣을 때 서버 엔티티로 간다. 놓은 스택 객체는 이 묶음이 쥐어 바닐라처럼 같은 객체를 돌려주고,
 * 그 뒤 고친 내용은 {@link #flush} 가 넣기 직전에 기록한다. 넣은 뒤에도 그 객체를 쥐고 고치는 것은 서버 칸에 닿지 않는다(다시 읽으면 칸에 묶인 스택을 준다).
 */
public final class NmsLinkedEquipment extends EntityEquipment {

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private final LivingEntity owner;
    /** 월드 밖에서 쥔 객체와, 그 객체를 기록할 때의 값(칸 순번마다). */
    private final ItemStack[] held = new ItemStack[SLOTS.length];
    private final org.domi.furnace.api.item.ItemStack[] recorded = new org.domi.furnace.api.item.ItemStack[SLOTS.length];

    public NmsLinkedEquipment(LivingEntity owner) { this.owner = owner; }

    /** 월드 밖 상태 손잡이, 월드에 있으면 null. */
    private LivingEntityState outside() {
        if (owner.furnaceHandleOrNull() != null) return null;
        return owner.getBukkitEntity().furnaceHandle() instanceof DetachedEntityHandle d && d.stateNow().orElse(null) instanceof LivingEntityState st ? st : null;
    }

    private ItemStack live(String slot, org.domi.furnace.api.item.ItemStack now) {
        return ItemStack.liveContainerSlot((expect, next) -> owner.furnaceEquipmentCall("LivingEntity#equipment", s -> {
            if (!s.equipment(slot).equals(expect)) return false;
            s.setEquipment(slot, next, true);
            return true;
        }), now);
    }

    @Override
    public ItemStack get(EquipmentSlot at) {
        if (owner instanceof Player p) return at == EquipmentSlot.MAINHAND ? p.getInventory().getSelectedItem() : p.getInventory().getItem(inventorySlot(at));
        int index = at.ordinal();
        String slot = at.getName();
        var out = outside();
        if (out != null) {
            synchronized (this) {
                var now = out.equipment(slot);
                if (held[index] == null || !now.equals(recorded[index])) {   // 처음 읽거나 Bukkit 쪽에서 그 사이 바꿨다
                    held[index] = now.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(now, now.amount());
                    recorded[index] = now;
                }
                return held[index];
            }
        }
        return live(slot, owner.furnaceEquipmentCall("LivingEntity#getItemBySlot", s -> s.equipment(slot)));
    }

    @Override
    public ItemStack set(EquipmentSlot at, ItemStack value) {
        java.util.Objects.requireNonNull(value, "value");
        if (owner instanceof Player p) {
            int i = at == EquipmentSlot.MAINHAND ? p.getInventory().getSelectedSlot() : inventorySlot(at);
            ItemStack old = p.getInventory().getItem(i);
            p.getInventory().setItem(i, value);
            return old;
        }
        int index = at.ordinal();
        String slot = at.getName();
        var next = value.furnaceValue();
        var out = outside();
        if (out != null) {
            synchronized (this) {
                var old = get(at);
                out.setEquipment(slot, next, true);
                held[index] = value;
                recorded[index] = out.equipment(slot);
                return old;
            }
        }
        var old = owner.furnaceEquipmentCall("LivingEntity#setItemSlot", s -> {
            var before = s.equipment(slot);
            s.setEquipment(slot, next, true);
            return before;
        });
        return live(slot, old);
    }

    /** 바닐라 {@code Inventory.EQUIPMENT_SLOT_MAPPING} 의 칸 번호(주 손은 고른 칸이라 여기 없다). */
    private static int inventorySlot(EquipmentSlot slot) {
        if (slot == EquipmentSlot.OFFHAND) return 40;
        if (slot == EquipmentSlot.BODY) return 41;
        return slot == EquipmentSlot.SADDLE ? 42 : 36 + slot.getIndex();
    }

    @Override
    public boolean isEmpty() {
        for (EquipmentSlot s : SLOTS) if (!get(s).isEmpty()) return false;
        return true;
    }

    /** 바닐라: 든 물건마다 inventoryTick. 서버가 엔티티 틱에서 스스로 하는 일이라 플러그인이 한 번 더 시키는 길은 없다. */
    @Override
    public void tick(Entity entity) { throw new UnsupportedNmsCall("EntityEquipment#tick", "the server already ticks equipped items itself"); }

    @Override
    public void setAll(EntityEquipment other) { for (EquipmentSlot s : SLOTS) set(s, other.get(s)); }

    @Override
    public void dropAll(LivingEntity entity) {
        for (EquipmentSlot s : SLOTS) drop(entity, get(s));
        clear();
    }

    /** 바닐라 {@code LivingEntity.drop(stack, true, false)}: 플레이어는 제 던지기, 나머지는 눈 높이에서 떨어뜨린다. */
    private static void drop(LivingEntity entity, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (entity instanceof net.minecraft.world.entity.player.Player p) p.drop(stack, true, false);
        else {
            var random = entity.level().getRandom();
            float speed = random.nextFloat() * 0.5F;
            float turn = random.nextFloat() * (float) (Math.PI * 2);
            var at = entity.getBukkitEntity().getLocation().add(0, entity.getEyeHeight() - 0.3F, 0);
            at.getWorld().dropItem(at, org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(stack), item -> {
                item.setPickupDelay(40);
                item.setVelocity(new org.bukkit.util.Vector(-net.minecraft.util.Mth.sin(turn) * speed, 0.2F, net.minecraft.util.Mth.cos(turn) * speed));
            });
        }
    }

    @Override
    public void clear() { for (EquipmentSlot s : SLOTS) set(s, ItemStack.EMPTY); }

    /** 월드에 넣기 직전: 쥔 객체를 놓은 뒤 고친 것(개수·이름 등)을 월드 밖 상태에 기록한다. */
    public synchronized void flush() {
        var out = outside();
        if (out == null) return;
        for (EquipmentSlot at : SLOTS) {
            int i = at.ordinal();
            String slot = at.getName();
            if (held[i] == null || held[i] == ItemStack.EMPTY) continue;
            var now = held[i].furnaceValue();
            if (now.equals(recorded[i]) || !out.equipment(slot).equals(recorded[i])) continue;
            out.setEquipment(slot, now, true);
            recorded[i] = out.equipment(slot);
        }
    }
}
