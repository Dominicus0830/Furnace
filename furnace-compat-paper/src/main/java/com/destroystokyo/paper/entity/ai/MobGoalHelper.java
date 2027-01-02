// Paper MobGoalHelper(1.21.1 바이트코드 기준). 플러그인은 Mojang 이름을 보므로 reobf 이름 풀기는 없다.
// Furnace 추가: 서버 목표 보기의 이름표는 서버가 알려 주는 바닐라 클래스 이름으로(keyOf — 보기 클래스는 가장 가까운 이식 부모라 몹 안쪽 목표 이름이 사라진다).
package com.destroystokyo.paper.entity.ai;

import com.destroystokyo.paper.entity.RangedEntity;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import io.papermc.paper.entity.SchoolableFish;
import java.lang.reflect.Constructor;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.AbstractCow;
import net.minecraft.world.entity.animal.HappyGhast;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.ShoulderRidingEntity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.animal.horse.ZombieHorse;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Ambient;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Fish;
import org.bukkit.entity.Flying;
import org.bukkit.entity.Golem;
import org.bukkit.entity.Illager;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.PufferFish;
import org.bukkit.entity.Raider;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Spellcaster;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.WaterMob;
import org.bukkit.entity.Wither;

public class MobGoalHelper {
   private static final BiMap<String, String> deobfuscationMap = HashBiMap.create();
   private static final Map<Class<? extends Goal>, Class<? extends org.bukkit.entity.Mob>> entityClassCache = new HashMap<>();
   private static final Map<Class<? extends Mob>, Class<? extends org.bukkit.entity.Mob>> bukkitMap = new HashMap<>();
   static final Set<String> ignored = new HashSet<>();

   public static String getUsableName(Class<?> clazz) {
      return usableName(clazz.getName());
   }

   private static String usableName(String whole) {
      String name = whole.substring(whole.lastIndexOf(".") + 1);
      boolean flag = false;
      if (name.contains("$")) {
         String cut = name.substring(name.indexOf("$") + 1);
         if (cut.length() <= 2) {
            name = name.replace("Entity", "");
            name = name.replace("$", "_");
            flag = true;
         } else {
            name = cut;
         }
      }

      name = name.replace("PathfinderGoal", "");
      name = name.replace("TargetGoal", "");
      name = name.replace("Goal", "");
      StringBuilder sb = new StringBuilder();

      for (char c : name.toCharArray()) {
         if (c >= 'A' && c <= 'Z') {
            sb.append("_");
            sb.append(Character.toLowerCase(c));
         } else {
            sb.append(c);
         }
      }

      name = sb.toString();
      name = name.replaceFirst("_", "");
      if (flag && !deobfuscationMap.containsKey(name.toLowerCase(Locale.ROOT)) && !ignored.contains(name)) {
         System.out.println("need to map " + whole + " (" + name.toLowerCase(Locale.ROOT) + ")");
      }

      return (String)deobfuscationMap.getOrDefault(name, name);
   }

   public static EnumSet<GoalType> vanillaToPaper(Goal goal) {
      EnumSet<GoalType> goals = EnumSet.noneOf(GoalType.class);

      for (GoalType type : GoalType.values()) {
         if (goal.getFlags().hasElement(paperToVanilla(type))) {
            goals.add(type);
         }
      }

      return goals;
   }

   public static GoalType vanillaToPaper(Flag type) {
      switch (type) {
         case MOVE:
            return GoalType.MOVE;
         case LOOK:
            return GoalType.LOOK;
         case JUMP:
            return GoalType.JUMP;
         case UNKNOWN_BEHAVIOR:
            return GoalType.UNKNOWN_BEHAVIOR;
         case TARGET:
            return GoalType.TARGET;
         default:
            throw new IllegalArgumentException("Unknown vanilla mob goal type " + type.name());
      }
   }

   public static EnumSet<Flag> paperToVanilla(EnumSet<GoalType> types) {
      EnumSet<Flag> goals = EnumSet.noneOf(Flag.class);

      for (GoalType type : types) {
         goals.add(paperToVanilla(type));
      }

      return goals;
   }

   public static Flag paperToVanilla(GoalType type) {
      switch (type) {
         case MOVE:
            return Flag.MOVE;
         case LOOK:
            return Flag.LOOK;
         case JUMP:
            return Flag.JUMP;
         case UNKNOWN_BEHAVIOR:
            return Flag.UNKNOWN_BEHAVIOR;
         case TARGET:
            return Flag.TARGET;
         default:
            throw new IllegalArgumentException("Unknown paper mob goal type " + type.name());
      }
   }

   public static <T extends org.bukkit.entity.Mob> GoalKey<T> getKey(Class<? extends Goal> goalClass) {
      String name = getUsableName(goalClass);
      if (ignored.contains(name)) {
         @SuppressWarnings("unchecked")
         GoalKey<T> key = (GoalKey<T>)GoalKey.of(org.bukkit.entity.Mob.class, NamespacedKey.minecraft(name));
         return key;
      } else {
         return GoalKey.of(getEntity(goalClass), NamespacedKey.minecraft(name));
      }
   }

   /** Paper 의 바닐라 목표 이름표(VanillaGoal 상수) — 이름 → 이름표. */
   private static final class Vanilla {
      static final Map<String, GoalKey<?>> BY_NAME = new HashMap<>();

      static {
         for (java.lang.reflect.Field f : VanillaGoal.class.getFields()) {
            if (f.getType() != GoalKey.class) continue;
            try {
               GoalKey<?> key = (GoalKey<?>)f.get(null);
               BY_NAME.putIfAbsent(key.getNamespacedKey().getKey(), key);
            } catch (IllegalAccessException e) {
               throw new IllegalStateException(e);
            }
         }
      }
   }

   /**
    * Furnace: 목표 보기 하나의 이름표({@link PaperVanillaGoal} 생성자). 서버 목표를 보는 shim 은 서버가 알려 주는 바닐라 클래스 이름으로 Paper 와 같은
    * 이름을 만들고 엔티티 클래스는 Paper 바닐라 이름표 상수에서 찾는다(상수에 없으면 {@code Mob}). Furnace API 로 넣은 목표는 그 이름표 그대로({@code Mob}).
    * 플러그인이 NMS 로 만든 목표는 Paper 그대로({@link #getKey}).
    */
   @SuppressWarnings("unchecked")
   static <T extends org.bukkit.entity.Mob> GoalKey<T> keyOf(Goal handle) {
      String exact = org.domi.furnace.compat.nms.NmsGoals.goalName(handle);
      if (exact == null) {
         return getKey(handle.getClass());
      } else if (exact.indexOf(':') >= 0) {
         return (GoalKey<T>)GoalKey.of(org.bukkit.entity.Mob.class, NamespacedKey.fromString(exact));
      } else {
         String name = usableName(exact);
         GoalKey<?> key = Vanilla.BY_NAME.get(name);
         return (GoalKey<T>)(key != null ? key : GoalKey.of(org.bukkit.entity.Mob.class, NamespacedKey.minecraft(name)));
      }
   }

   public static <T extends org.bukkit.entity.Mob> Class<T> getEntity(Class<? extends Goal> goalClass) {
      return (Class<T>)entityClassCache.computeIfAbsent(goalClass, key -> {
         for (Constructor<?> ctor : key.getDeclaredConstructors()) {
            for (int i = 0; i < ctor.getParameterCount(); i++) {
               Class<?> param = ctor.getParameterTypes()[i];
               if (Mob.class.isAssignableFrom(param)) {
                  return toBukkitClass((Class<? extends Mob>)param);
               }

               if (RangedAttackMob.class.isAssignableFrom(param)) {
                  return RangedEntity.class;
               }
            }
         }

         throw new RuntimeException("Can't figure out applicable entity for mob goal " + goalClass);
      });
   }

   public static Class<? extends org.bukkit.entity.Mob> toBukkitClass(Class<? extends Mob> nmsClass) {
      Class<? extends org.bukkit.entity.Mob> bukkitClass = bukkitMap.get(nmsClass);
      if (bukkitClass == null) {
         throw new RuntimeException("Can't figure out applicable bukkit entity for nms entity " + nmsClass);
      } else {
         return bukkitClass;
      }
   }

   static {
      deobfuscationMap.put("abstract_skeleton_1", "abstract_skeleton_melee");
      ignored.add("goal_selector_1");
      ignored.add("goal_selector_2");
      ignored.add("selector_1");
      ignored.add("selector_2");
      ignored.add("wrapped");
      bukkitMap.put(Mob.class, org.bukkit.entity.Mob.class);
      bukkitMap.put(AgeableMob.class, Ageable.class);
      bukkitMap.put(AmbientCreature.class, Ambient.class);
      bukkitMap.put(Animal.class, Animals.class);
      bukkitMap.put(Bat.class, org.bukkit.entity.Bat.class);
      bukkitMap.put(Bee.class, org.bukkit.entity.Bee.class);
      bukkitMap.put(Blaze.class, org.bukkit.entity.Blaze.class);
      bukkitMap.put(Cat.class, org.bukkit.entity.Cat.class);
      bukkitMap.put(CaveSpider.class, org.bukkit.entity.CaveSpider.class);
      bukkitMap.put(Chicken.class, org.bukkit.entity.Chicken.class);
      bukkitMap.put(Cod.class, org.bukkit.entity.Cod.class);
      bukkitMap.put(Cow.class, org.bukkit.entity.Cow.class);
      bukkitMap.put(PathfinderMob.class, Creature.class);
      bukkitMap.put(Creeper.class, org.bukkit.entity.Creeper.class);
      bukkitMap.put(Dolphin.class, org.bukkit.entity.Dolphin.class);
      bukkitMap.put(Drowned.class, org.bukkit.entity.Drowned.class);
      bukkitMap.put(EnderDragon.class, org.bukkit.entity.EnderDragon.class);
      bukkitMap.put(EnderMan.class, Enderman.class);
      bukkitMap.put(Endermite.class, org.bukkit.entity.Endermite.class);
      bukkitMap.put(Evoker.class, org.bukkit.entity.Evoker.class);
      bukkitMap.put(AbstractFish.class, Fish.class);
      bukkitMap.put(AbstractSchoolingFish.class, SchoolableFish.class);
      bukkitMap.put(AbstractCow.class, org.bukkit.entity.AbstractCow.class);
      bukkitMap.put(HappyGhast.class, org.bukkit.entity.HappyGhast.class);
      bukkitMap.put(Fox.class, org.bukkit.entity.Fox.class);
      bukkitMap.put(Ghast.class, org.bukkit.entity.Ghast.class);
      bukkitMap.put(Giant.class, org.bukkit.entity.Giant.class);
      bukkitMap.put(AbstractGolem.class, Golem.class);
      bukkitMap.put(Guardian.class, org.bukkit.entity.Guardian.class);
      bukkitMap.put(ElderGuardian.class, org.bukkit.entity.ElderGuardian.class);
      bukkitMap.put(Horse.class, org.bukkit.entity.Horse.class);
      bukkitMap.put(AbstractHorse.class, org.bukkit.entity.AbstractHorse.class);
      bukkitMap.put(AbstractChestedHorse.class, ChestedHorse.class);
      bukkitMap.put(Donkey.class, org.bukkit.entity.Donkey.class);
      bukkitMap.put(Mule.class, org.bukkit.entity.Mule.class);
      bukkitMap.put(SkeletonHorse.class, org.bukkit.entity.SkeletonHorse.class);
      bukkitMap.put(ZombieHorse.class, org.bukkit.entity.ZombieHorse.class);
      bukkitMap.put(Camel.class, org.bukkit.entity.Camel.class);
      bukkitMap.put(AbstractIllager.class, Illager.class);
      bukkitMap.put(Illusioner.class, org.bukkit.entity.Illusioner.class);
      bukkitMap.put(SpellcasterIllager.class, Spellcaster.class);
      bukkitMap.put(IronGolem.class, org.bukkit.entity.IronGolem.class);
      bukkitMap.put(Llama.class, org.bukkit.entity.Llama.class);
      bukkitMap.put(TraderLlama.class, org.bukkit.entity.TraderLlama.class);
      bukkitMap.put(MagmaCube.class, org.bukkit.entity.MagmaCube.class);
      bukkitMap.put(Monster.class, org.bukkit.entity.Monster.class);
      bukkitMap.put(PatrollingMonster.class, Raider.class);
      bukkitMap.put(MushroomCow.class, org.bukkit.entity.MushroomCow.class);
      bukkitMap.put(Ocelot.class, org.bukkit.entity.Ocelot.class);
      bukkitMap.put(Panda.class, org.bukkit.entity.Panda.class);
      bukkitMap.put(Parrot.class, org.bukkit.entity.Parrot.class);
      bukkitMap.put(ShoulderRidingEntity.class, org.bukkit.entity.Parrot.class);
      bukkitMap.put(Phantom.class, org.bukkit.entity.Phantom.class);
      bukkitMap.put(Pig.class, org.bukkit.entity.Pig.class);
      bukkitMap.put(ZombifiedPiglin.class, PigZombie.class);
      bukkitMap.put(Pillager.class, org.bukkit.entity.Pillager.class);
      bukkitMap.put(PolarBear.class, org.bukkit.entity.PolarBear.class);
      bukkitMap.put(Pufferfish.class, PufferFish.class);
      bukkitMap.put(Rabbit.class, org.bukkit.entity.Rabbit.class);
      bukkitMap.put(net.minecraft.world.entity.raid.Raider.class, Raider.class);
      bukkitMap.put(Ravager.class, org.bukkit.entity.Ravager.class);
      bukkitMap.put(Salmon.class, org.bukkit.entity.Salmon.class);
      bukkitMap.put(Sheep.class, org.bukkit.entity.Sheep.class);
      bukkitMap.put(Shulker.class, org.bukkit.entity.Shulker.class);
      bukkitMap.put(Silverfish.class, org.bukkit.entity.Silverfish.class);
      bukkitMap.put(Skeleton.class, org.bukkit.entity.Skeleton.class);
      bukkitMap.put(AbstractSkeleton.class, org.bukkit.entity.AbstractSkeleton.class);
      bukkitMap.put(Stray.class, org.bukkit.entity.Stray.class);
      bukkitMap.put(WitherSkeleton.class, org.bukkit.entity.WitherSkeleton.class);
      bukkitMap.put(Slime.class, org.bukkit.entity.Slime.class);
      bukkitMap.put(SnowGolem.class, Snowman.class);
      bukkitMap.put(Spider.class, org.bukkit.entity.Spider.class);
      bukkitMap.put(Squid.class, org.bukkit.entity.Squid.class);
      bukkitMap.put(TamableAnimal.class, Tameable.class);
      bukkitMap.put(TropicalFish.class, org.bukkit.entity.TropicalFish.class);
      bukkitMap.put(Turtle.class, org.bukkit.entity.Turtle.class);
      bukkitMap.put(Vex.class, org.bukkit.entity.Vex.class);
      bukkitMap.put(Villager.class, org.bukkit.entity.Villager.class);
      bukkitMap.put(AbstractVillager.class, org.bukkit.entity.AbstractVillager.class);
      bukkitMap.put(WanderingTrader.class, org.bukkit.entity.WanderingTrader.class);
      bukkitMap.put(Vindicator.class, org.bukkit.entity.Vindicator.class);
      bukkitMap.put(WaterAnimal.class, WaterMob.class);
      bukkitMap.put(Witch.class, org.bukkit.entity.Witch.class);
      bukkitMap.put(WitherBoss.class, Wither.class);
      bukkitMap.put(Wolf.class, org.bukkit.entity.Wolf.class);
      bukkitMap.put(Zombie.class, org.bukkit.entity.Zombie.class);
      bukkitMap.put(Husk.class, org.bukkit.entity.Husk.class);
      bukkitMap.put(ZombieVillager.class, org.bukkit.entity.ZombieVillager.class);
      bukkitMap.put(Hoglin.class, org.bukkit.entity.Hoglin.class);
      bukkitMap.put(Piglin.class, org.bukkit.entity.Piglin.class);
      bukkitMap.put(AbstractPiglin.class, PiglinAbstract.class);
      bukkitMap.put(PiglinBrute.class, org.bukkit.entity.PiglinBrute.class);
      bukkitMap.put(Strider.class, org.bukkit.entity.Strider.class);
      bukkitMap.put(Zoglin.class, org.bukkit.entity.Zoglin.class);
      bukkitMap.put(GlowSquid.class, org.bukkit.entity.GlowSquid.class);
      bukkitMap.put(Axolotl.class, org.bukkit.entity.Axolotl.class);
      bukkitMap.put(Goat.class, org.bukkit.entity.Goat.class);
      bukkitMap.put(Frog.class, org.bukkit.entity.Frog.class);
      bukkitMap.put(Tadpole.class, org.bukkit.entity.Tadpole.class);
      bukkitMap.put(Warden.class, org.bukkit.entity.Warden.class);
      bukkitMap.put(Allay.class, org.bukkit.entity.Allay.class);
      bukkitMap.put(Sniffer.class, org.bukkit.entity.Sniffer.class);
      bukkitMap.put(Breeze.class, org.bukkit.entity.Breeze.class);
      bukkitMap.put(Armadillo.class, org.bukkit.entity.Armadillo.class);
      bukkitMap.put(Bogged.class, org.bukkit.entity.Bogged.class);
   }
}
