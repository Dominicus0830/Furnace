package org.bukkit.craftbukkit.enchantments;

import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.util.Handleable;
import org.bukkit.enchantments.Enchantment;

/** CraftBukkit CraftEnchantment: Bukkit 마법 값의 실제 클래스(Paper 와 같다). 정적 변환 둘은 플러그인이 직접 부른다. */
public class CraftEnchantment extends Enchantment implements Handleable<net.minecraft.world.item.enchantment.Enchantment> {

    /** Paper 생성자 모양. Bukkit 상수를 만들 때는 서버 정의가 아직 없어 {@code handle} 이 null 이고, {@link #getHandle()} 이 키로 다시 찾는다. */
    public CraftEnchantment(NamespacedKey key, net.minecraft.world.item.enchantment.Enchantment handle) { super(key); }

    @Override
    public net.minecraft.world.item.enchantment.Enchantment getHandle() { return bukkitToMinecraftHolder(this).value(); }

    public static Holder<net.minecraft.world.item.enchantment.Enchantment> bukkitToMinecraftHolder(Enchantment bukkit) {
        return org.domi.furnace.compat.nms.NmsEnchantments.holder(bukkit.getKey().toString());
    }

    public static Enchantment minecraftHolderToBukkit(Holder<net.minecraft.world.item.enchantment.Enchantment> holder) {
        var key = holder.unwrapKey().orElseThrow(() -> new IllegalStateException("enchantment holder has no registry key")).location();
        Enchantment found = org.bukkit.Registry.ENCHANTMENT.get(new NamespacedKey(key.getNamespace(), key.getPath()));
        if (found == null) throw new IllegalStateException("no Bukkit enchantment for " + key);
        return found;
    }
}
