package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.bukkit.craftbukkit.CraftSound;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.damage.CraftDamageSource;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemType;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * NMS 몸통({@code LivingEntity#dropAllDeathLoot}·{@code ArmorStand#kill})이 내는 사망 이벤트(Paper {@code CraftEventFactory#callEntityDeathEvent}). 이벤트가 끝난 뒤
 * 취소가 아니면 사망 소리를 내고, 모은 전리품을 떨어뜨리고, 경험치를 {@code expToDrop} 에 적는다(뿌리는 것은 부른 몸통이다). 서버가 스스로 죽이는 엔티티의
 * 사망 이벤트는 서버가 내고 여기를 거치지 않는다.
 */
public final class NmsDeathEvents {

    private NmsDeathEvents() {}

    /** 전체 껍데기에만 있는 Paper 몸통(얇은 껍데기에는 선언이 없어 이름으로 찾는다). 하위 종류의 재정의도 그대로 불린다. */
    private static final class Shell {
        static final MethodHandle EXP_REWARD = find("getExpReward", int.class, net.minecraft.server.level.ServerLevel.class, Entity.class);
        static final MethodHandle DEATH_SOUND = find("getDeathSound", SoundEvent.class);
        static final MethodHandle SOUND_SOURCE = find("getSoundSource", SoundSource.class);
        static final MethodHandle SILENT = find("isSilent", boolean.class);
        static final MethodHandle SOUND_VOLUME = find("getSoundVolume", float.class);
        static final MethodHandle VOICE_PITCH = find("getVoicePitch", float.class);

        private static MethodHandle find(String name, Class<?> result, Class<?>... args) {
            try {
                return MethodHandles.publicLookup().findVirtual(LivingEntity.class, name, MethodType.methodType(result, args));
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("LivingEntity#" + name, "this build has no Paper bodies for the shell classes");
            }
        }
    }

    public static EntityDeathEvent call(LivingEntity victim, DamageSource source, List<Entity.DefaultDrop> drops, Runnable lootCheck) {
        var entity = (CraftLivingEntity) victim.getBukkitEntity();
        var event = new EntityDeathEvent(entity, new CraftDamageSource(source),
                new io.papermc.paper.util.TransformingRandomAccessList<>(drops, Entity.DefaultDrop::stack, NmsDeathEvents::drop), expReward(victim, source.getEntity()));
        describe(victim, event);
        CraftWorld world = (CraftWorld) entity.getWorld();
        org.bukkit.Bukkit.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) return event;
        playSound(victim, event);
        victim.expToDrop = event.getDroppedExp();
        lootCheck.run();
        for (Entity.DefaultDrop drop : drops) {
            if (drop == null) continue;
            org.bukkit.inventory.ItemStack stack = drop.stack();
            if (stack == null || stack.getType() == org.bukkit.Material.AIR || stack.getAmount() == 0) continue;
            drop.runConsumer(s -> world.dropItem(entity.getLocation(), s));
            if (stack instanceof CraftItemStack) stack.setAmount(0);
        }
        return event;
    }

    private static Entity.DefaultDrop drop(org.bukkit.inventory.ItemStack stack) {
        return stack == null ? null : new Entity.DefaultDrop(CraftItemType.bukkitToMinecraft(stack.getType()), stack, null);
    }

    private static int expReward(LivingEntity victim, Entity killer) {
        try {
            return (int) Shell.EXP_REWARD.invoke(victim, (net.minecraft.server.level.ServerLevel) victim.level(), killer);
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    /** Paper {@code populateFields}: 되살릴 체력과 사망 소리. */
    private static void describe(LivingEntity victim, EntityDeathEvent event) {
        event.setReviveHealth(event.getEntity().getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        try {
            event.setShouldPlayDeathSound(!victim.silentDeath && !(boolean) Shell.SILENT.invoke(victim));
            SoundEvent sound = (SoundEvent) Shell.DEATH_SOUND.invoke(victim);
            event.setDeathSound(sound == null ? null : CraftSound.minecraftToBukkit(sound));
            event.setDeathSoundCategory(org.bukkit.SoundCategory.valueOf(((SoundSource) Shell.SOUND_SOURCE.invoke(victim)).name()));
            event.setDeathSoundVolume((float) Shell.SOUND_VOLUME.invoke(victim));
            event.setDeathSoundPitch((float) Shell.VOICE_PITCH.invoke(victim));
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    private static void playSound(LivingEntity victim, EntityDeathEvent event) {
        if (!event.shouldPlayDeathSound() || event.getDeathSound() == null || event.getDeathSoundCategory() == null) return;
        var at = event.getEntity().getLocation();
        victim.level().playSound(victim instanceof net.minecraft.world.entity.player.Player p ? p : null, at.getX(), at.getY(), at.getZ(),
                CraftSound.bukkitToMinecraft(event.getDeathSound()), SoundSource.valueOf(event.getDeathSoundCategory().name()),
                event.getDeathSoundVolume(), event.getDeathSoundPitch());
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) throw r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
