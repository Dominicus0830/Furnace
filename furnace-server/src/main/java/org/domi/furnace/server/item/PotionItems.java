// 물약·물약 화살·수상한 스튜 아이템의 효과(바닐라 1.20.1 PotionUtils, SuspiciousStewItem).
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({"net.minecraft.world.item.alchemy.PotionUtils", "net.minecraft.world.item.SuspiciousStewItem", "net.minecraft.world.item.alchemy.Potion"})
public final class PotionItems {
    private PotionItems() {}

    /** Potions.EMPTY. */
    public static final String EMPTY = "minecraft:empty";
    /** 물약이 없을 때의 색, 효과가 없는 물약(물)의 색. */
    public static final int EMPTY_COLOR = 16253176, WATER_COLOR = 3694022;

    /** getPotion: "Potion" 의 물약 이름. 없거나 모르는 이름이면 minecraft:empty. */
    public static String potion(ItemStack s) { return potion(s.tag().getString("Potion")); }

    /** Potion.byName. */
    public static String potion(String name) {
        ResourceId id = ResourceId.tryParse(name);
        return id != null && Potions.exists(id.toString()) ? id.toString() : EMPTY;
    }

    /** Potion.getName("") — 번역 키 끝부분: 경로에서 long_·strong_ 을 뗀 것(Potions 등록 표와 같다). */
    public static String shortName(String potion) {
        String path = potion.substring(potion.indexOf(':') + 1);
        if (path.startsWith("long_")) return path.substring(5);
        return path.startsWith("strong_") ? path.substring(7) : path;
    }

    /** getMobEffects: 물약의 효과 + 사용자 지정 효과(복사본). */
    public static List<MobEffectInstance> effects(ItemStack s) {
        List<MobEffectInstance> out = Potions.effectsOf(potion(s));
        out.addAll(customEffects(s.tag().nbt()));
        return out;
    }

    /** getCustomEffects(tag): "CustomPotionEffects". 모르는 효과 번호는 건너뛴다. */
    public static List<MobEffectInstance> customEffects(NbtCompound tag) {
        List<MobEffectInstance> out = new ArrayList<>();
        if (tag == null) return out;
        NbtList l = tag.getList("CustomPotionEffects", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            MobEffectInstance e = MobEffectInstance.load(l.getCompound(i));
            if (e != null) out.add(e);
        }
        return out;
    }

    /** getColor(stack): 사용자 지정 색이 있으면 그 값, 물약이 없으면 자주, 그 밖에는 효과 색. */
    public static int color(ItemStack s) {
        if (s.tag().contains("CustomPotionColor", 99)) return s.tag().getInt("CustomPotionColor");
        return potion(s).equals(EMPTY) ? EMPTY_COLOR : color(effects(s));
    }

    /** getColor(potion). */
    public static int potionColor(String potion) { return potion.equals(EMPTY) ? EMPTY_COLOR : color(Potions.effectsOf(potion)); }

    /** getColor(effects): 보이는 효과 색의 (단계+1) 가중 평균. 효과가 없으면 물 색, 보이는 것이 없으면 0. */
    public static int color(Collection<MobEffectInstance> effects) {
        if (effects.isEmpty()) return WATER_COLOR;
        float r = 0.0F, g = 0.0F, b = 0.0F;
        int n = 0;
        for (MobEffectInstance e : effects) {
            if (!e.visible()) continue;
            int c = e.effect().color(), w = e.amplifier() + 1;
            r += (float) (w * (c >> 16 & 0xFF)) / 255.0F;
            g += (float) (w * (c >> 8 & 0xFF)) / 255.0F;
            b += (float) (w * (c & 0xFF)) / 255.0F;
            n += w;
        }
        if (n == 0) return 0;
        r = r / (float) n * 255.0F;
        g = g / (float) n * 255.0F;
        b = b / (float) n * 255.0F;
        return (int) r << 16 | (int) g << 8 | (int) b;
    }

    /** setPotion: 물약 없음이면 "Potion" 을 지운다. */
    public static ItemStack withPotion(ItemStack s, String potion) {
        return potion.equals(EMPTY) ? s.withoutTagKey("Potion") : s.edit(t -> t.putString("Potion", potion));
    }

    /** setPotion(new ItemStack(item), potion). */
    public static ItemStack of(String item, String potion) {
        Integer id = ItemContext.id("minecraft:item", item);
        return id == null ? ItemStack.EMPTY : withPotion(new ItemStack(id, 1), potion);
    }

    /** setCustomEffects: 바닐라 코드가 목록 종류를 잘못 물어(9) 이미 든 효과는 버려지고 새 효과만 남는다. 비어 있으면 그대로. */
    public static ItemStack withCustomEffects(ItemStack s, Collection<MobEffectInstance> effects) {
        return effects.isEmpty() ? s : s.edit(t -> putCustomEffects(t, effects));
    }

    public static void putCustomEffects(NbtCompound tag, Collection<MobEffectInstance> effects) {
        NbtList l = new NbtList(NbtIo.TAG_COMPOUND);
        for (MobEffectInstance e : effects) l.add(e.save());
        tag.putList("CustomPotionEffects", l);
    }

    // ------------------------------------------------------------------ 수상한 스튜

    /** listPotionEffects: {EffectId, EffectDuration}[] (지속 시간이 없으면 160틱). */
    public static List<MobEffectInstance> stewEffects(ItemStack s) {
        List<MobEffectInstance> out = new ArrayList<>();
        NbtList l = s.tag().getList("Effects", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            NbtCompound e = l.getCompound(i);
            MobEffect effect = MobEffect.byId(e.getInt("EffectId"));
            if (effect != null) out.add(new MobEffectInstance(effect, e.contains("EffectDuration", 99) ? e.getInt("EffectDuration") : 160));
        }
        return out;
    }

    /** saveMobEffect: 바닐라 코드가 목록 종류를 잘못 물어(9) 효과가 하나만 남는다. */
    public static ItemStack withStewEffect(ItemStack s, MobEffect effect, int duration) {
        return s.edit(t -> {
            NbtList l = new NbtList(NbtIo.TAG_COMPOUND);
            NbtCompound e = new NbtCompound();
            e.putInt("EffectId", effect.registryId());
            e.putInt("EffectDuration", duration);
            l.add(e);
            t.putList("Effects", l);
        });
    }
}
