package org.bukkit.craftbukkit.attribute;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.attribute.AttributeHandle;
import org.domi.furnace.compat.paper.BukkitAttributes;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * Paper CraftAttributeInstance: 엔티티의 속성 하나를 부를 때마다 지금 값으로 읽고 쓴다.
 * 몹은 엔티티 상태 손잡이(소유 스레드에서 바로, 아니면 소유 스레드로 미뤄 쓰기), 플레이어는 속성 핸들(읽기 최근 값, 쓰기는 소유 스레드).
 */
public class CraftAttributeInstance implements org.bukkit.attribute.AttributeInstance {

    private final org.domi.furnace.api.entity.LivingEntity handle;
    private final Attribute attribute;
    private final org.domi.furnace.api.entity.attribute.Attribute api;
    /** 엔티티 없는 보기(Paper 의 AttributeSupplier 안 AttributeInstance — 기본값만, 수정자 없음)의 기본값. handle 이 null 일 때만 쓴다. */
    private final double detachedBase;
    /** 플러그인이 건넨 NMS 속성(Paper 생성자). 서버 속성 보기면 null. */
    private final net.minecraft.world.entity.ai.attributes.AttributeInstance nms;

    /** Paper 생성자: NMS 속성을 그대로 감싼다. */
    public CraftAttributeInstance(net.minecraft.world.entity.ai.attributes.AttributeInstance handle, Attribute attribute) {
        this.handle = null;
        this.attribute = attribute;
        this.api = BukkitAttributes.api(attribute);
        this.detachedBase = 0;
        this.nms = handle;
    }

    private CraftAttributeInstance(org.domi.furnace.api.entity.LivingEntity handle, Attribute attribute) {
        this.handle = handle;
        this.attribute = attribute;
        this.api = BukkitAttributes.api(attribute);
        this.detachedBase = 0;
        this.nms = null;
    }

    /** 엔티티 없는 속성 보기(기본값 base, 수정자 없음) — Paper UnmodifiableAttributeInstance 가 AttributeSupplier 의 인스턴스를 감싸는 자리. */
    protected CraftAttributeInstance(Attribute attribute, double base) {
        this.handle = null;
        this.attribute = attribute;
        this.api = BukkitAttributes.api(attribute);
        this.detachedBase = base;
        this.nms = null;
    }

    /** 엔티티 손잡이 위의 속성 보기. */
    public static CraftAttributeInstance of(org.domi.furnace.api.entity.LivingEntity handle, Attribute attribute) {
        return new CraftAttributeInstance(handle, attribute);
    }

    private boolean player() { return handle instanceof org.domi.furnace.api.entity.Player; }

    /** 읽기: 몹은 소유 스레드 지금 값, 플레이어는 핸들 시점 값. 속성이 없어졌으면 absent. */
    private <T> T read(Function<org.domi.furnace.api.entity.attribute.AttributeInstance, T> live, Function<AttributeHandle, T> snapshot, T absent, String what) {
        if (handle == null) throw new IllegalStateException("detached attribute instance");
        if (player()) return handle.attribute(api).map(snapshot).orElse(absent);
        return EntityStates.read(handle, LivingEntityState.class, s -> s.attribute(api).map(live).orElse(absent), absent, what);
    }

    /** 쓰기: 소유 스레드면 바로(예외도 그대로), 아니면 소유 스레드로 미룬다. */
    private void write(Consumer<org.domi.furnace.api.entity.attribute.AttributeInstance> op, String what) {
        if (handle == null) return;   // 엔티티 없는 보기: 수정자가 없어 지울 것도 없다(Paper 도 공급자 인스턴스에서 지우면 아무 일 없음)
        if (player()) {
            handle.attribute(api).ifPresent(h -> rethrowIfDone(h.edit(i -> {
                op.accept(i);
                return null;
            })));
            return;
        }
        EntityStates.write(handle, LivingEntityState.class, s -> s.attribute(api).ifPresent(op), what);
    }

    private static void rethrowIfDone(CompletableFuture<?> f) {
        if (!f.isDone() || !f.isCompletedExceptionally()) return;
        try {
            f.join();
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            throw e;
        }
    }

    @Override
    public Attribute getAttribute() { return attribute; }

    @Override
    public double getBaseValue() {
        if (nms != null) return nms.getBaseValue();
        if (handle == null) return detachedBase;
        return read(org.domi.furnace.api.entity.attribute.AttributeInstance::baseValue, AttributeHandle::baseValue, api.defaultValue(), "AttributeInstance#getBaseValue");
    }

    @Override
    public void setBaseValue(double value) {
        if (nms != null) nms.setBaseValue(value);
        else write(i -> i.setBaseValue(value), "AttributeInstance#setBaseValue");
    }

    @Override
    public Collection<AttributeModifier> getModifiers() {
        if (nms != null) {
            java.util.List<AttributeModifier> out = new java.util.ArrayList<>();
            for (var m : nms.getModifiers()) out.add(convert(m));
            return out;
        }
        if (handle == null) return new java.util.ArrayList<>();
        return read(i -> BukkitAttributes.bukkit(i.modifiers()), h -> BukkitAttributes.bukkit(h.modifiers()), new java.util.ArrayList<>(), "AttributeInstance#getModifiers");
    }

    @Override
    public AttributeModifier getModifier(net.kyori.adventure.key.Key key) {
        if (nms != null) {
            var found = nms.getModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.namespace(), key.value()));
            return found == null ? null : convert(found);
        }
        if (key == null) throw new IllegalArgumentException("Key cannot be null");
        String id = key.asString();
        if (handle == null) return null;
        return read(i -> i.modifier(id).map(BukkitAttributes::bukkit).orElse(null), h -> h.modifier(id).map(BukkitAttributes::bukkit).orElse(null), null,
                "AttributeInstance#getModifier");
    }

    @Override
    public void removeModifier(net.kyori.adventure.key.Key key) {
        if (nms != null) {
            nms.removeModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.namespace(), key.value()));
            return;
        }
        if (key == null) throw new IllegalArgumentException("Key cannot be null");
        String id = key.asString();
        write(i -> i.removeModifier(id), "AttributeInstance#removeModifier");
    }

    @Override
    @Deprecated
    public AttributeModifier getModifier(UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("UUID cannot be null");
        return getModifier(BukkitAttributes.uuidToKey(uuid));
    }

    @Override
    @Deprecated
    public void removeModifier(UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("UUID cannot be null");
        removeModifier(BukkitAttributes.uuidToKey(uuid));
    }

    @Override
    public void addModifier(AttributeModifier modifier) {
        if (modifier == null) throw new IllegalArgumentException("modifier");
        if (nms != null) {
            nms.addPermanentModifier(convert(modifier));
            return;
        }
        var m = BukkitAttributes.api(modifier);
        write(i -> i.addModifier(m), "AttributeInstance#addModifier");
    }

    @Override
    public void addTransientModifier(AttributeModifier modifier) {
        if (modifier == null) throw new IllegalArgumentException("modifier");
        if (nms != null) {
            nms.addTransientModifier(convert(modifier));
            return;
        }
        var m = BukkitAttributes.api(modifier);
        write(i -> i.addTransientModifier(m), "AttributeInstance#addTransientModifier");
    }

    @Override
    public void removeModifier(AttributeModifier modifier) {
        if (modifier == null) throw new IllegalArgumentException("modifier");
        if (nms != null) {
            nms.removeModifier(convert(modifier));
            return;
        }
        String id = BukkitAttributes.api(modifier).id();
        write(i -> i.removeModifier(id), "AttributeInstance#removeModifier");
    }

    @Override
    public double getValue() {
        if (nms != null) return nms.getValue();
        if (handle == null) return detachedBase;   // 수정자 없음: 기본값(바닐라 기본값은 모두 속성 범위 안이라 sanitizeValue 가 그대로 둔다)
        return read(org.domi.furnace.api.entity.attribute.AttributeInstance::value, AttributeHandle::value, api.defaultValue(), "AttributeInstance#getValue");
    }

    @Override
    public double getDefaultValue() { return nms != null ? nms.getAttribute().value().getDefaultValue() : api.defaultValue(); }

    /** 이 엔티티가 그 속성을 가지는가(Paper CraftAttributeMap.getAttribute 의 null 판정). */
    public static boolean has(org.domi.furnace.api.entity.LivingEntity handle, Attribute attribute) {
        var a = BukkitAttributes.api(attribute);
        if (handle instanceof org.domi.furnace.api.entity.Player) return handle.attribute(a).isPresent();
        return EntityStates.read(handle, LivingEntityState.class, s -> s.attribute(a).isPresent(), false, "LivingEntity#getAttribute");
    }

    /** Paper convert: 수정자를 NMS 로. */
    public static net.minecraft.world.entity.ai.attributes.AttributeModifier convert(AttributeModifier bukkit) {
        return new net.minecraft.world.entity.ai.attributes.AttributeModifier(org.bukkit.craftbukkit.util.CraftNamespacedKey.toMinecraft(bukkit.getKey()), bukkit.getAmount(),
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.values()[bukkit.getOperation().ordinal()]);
    }

    /** Paper convert: NMS 수정자를 Bukkit 으로(칸 묶음은 ANY). */
    public static AttributeModifier convert(net.minecraft.world.entity.ai.attributes.AttributeModifier nms) {
        return new AttributeModifier(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(nms.id()), nms.amount(), AttributeModifier.Operation.values()[nms.operation().ordinal()],
                org.bukkit.inventory.EquipmentSlotGroup.ANY);
    }
}
