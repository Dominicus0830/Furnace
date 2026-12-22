package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/** {@code FoodData} 의 필드(2026-12-22): 서버 플레이어 허기 객체의 같은 이름 값이다. 바닐라 필드에 바로 넣는 것과 같아 자르지 않는다. */
public final class NmsFoodFields {

    private NmsFoodFields() {}

    private static Object get(FoodData self, String field) { return NmsEntityFields.named(self.compatPlayer(), "FoodData#" + field); }

    private static void set(FoodData self, String field, Object value) { NmsEntityFields.setNamed(self.compatPlayer(), "FoodData#" + field, value); }

    public static Player entityhuman(FoodData self) { return self.compatPlayer(); }

    public static int foodLevel(FoodData self) { return (Integer) get(self, "foodLevel"); }

    public static void foodLevel(FoodData self, int v) { set(self, "foodLevel", v); }

    public static float saturationLevel(FoodData self) { return (Float) get(self, "saturationLevel"); }

    public static void saturationLevel(FoodData self, float v) { set(self, "saturationLevel", v); }

    public static float exhaustionLevel(FoodData self) { return (Float) get(self, "exhaustionLevel"); }

    public static void exhaustionLevel(FoodData self, float v) { set(self, "exhaustionLevel", v); }

    public static int tickTimer(FoodData self) { return (Integer) get(self, "tickTimer"); }

    public static void tickTimer(FoodData self, int v) { set(self, "tickTimer", v); }

    public static int lastFoodLevel(FoodData self) { return (Integer) get(self, "lastFoodLevel"); }

    public static void lastFoodLevel(FoodData self, int v) { set(self, "lastFoodLevel", v); }

    public static int saturatedRegenRate(FoodData self) { return (Integer) get(self, "saturatedRegenRate"); }

    public static void saturatedRegenRate(FoodData self, int v) { set(self, "saturatedRegenRate", v); }

    public static int unsaturatedRegenRate(FoodData self) { return (Integer) get(self, "unsaturatedRegenRate"); }

    public static void unsaturatedRegenRate(FoodData self, int v) { set(self, "unsaturatedRegenRate", v); }

    public static int starvationRate(FoodData self) { return (Integer) get(self, "starvationRate"); }

    public static void starvationRate(FoodData self, int v) { set(self, "starvationRate", v); }
}
