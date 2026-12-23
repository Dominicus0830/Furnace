package org.domi.furnace.compat.nms;

import java.lang.reflect.Method;

/**
 * 바닐라 ArmorItem 의 {@code defaultModifiers}. 부품(재질·부위·속성 빌더)은 전체 껍데기에만 있는 것이 있어 반사로 잇는다. 순서: 방어력, 강도, (0 보다 크면) 밀림 저항.
 */
public final class NmsArmorModifiers {

    private NmsArmorModifiers() {}

    public static net.minecraft.world.item.component.ItemAttributeModifiers of(Object armor) {
        try {
            ClassLoader loader = NmsArmorModifiers.class.getClassLoader();
            Object material = call(call(armor, "getMaterial"), "value");
            Object type = call(armor, "getType");
            Object slot = call(type, "getSlot");
            Class<?> group = Class.forName("net.minecraft.world.entity.EquipmentSlotGroup", true, loader);
            Object groupOf = invoke(group, null, "bySlot", slot);
            Class<?> location = Class.forName("net.minecraft.resources.ResourceLocation", true, loader);
            Object id = invoke(location, null, "withDefaultNamespace", "armor." + call(type, "getName"));
            Class<?> modifier = Class.forName("net.minecraft.world.entity.ai.attributes.AttributeModifier", true, loader);
            Class<?> operation = Class.forName("net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation", true, loader);
            Object add = operation.getField("ADD_VALUE").get(null);
            var make = modifier.getConstructor(location, double.class, operation);
            Class<?> attributes = Class.forName("net.minecraft.world.entity.ai.attributes.Attributes", true, loader);
            Object builder = invoke(Class.forName("net.minecraft.world.item.component.ItemAttributeModifiers", true, loader), null, "builder");
            int defense = (int) invoke(material.getClass(), material, "getDefense", type);
            float toughness = (float) call(material, "toughness");
            float knockback = (float) call(material, "knockbackResistance");
            invoke(builder.getClass(), builder, "add", attributes.getField("ARMOR").get(null), make.newInstance(id, (double) defense, add), groupOf);
            invoke(builder.getClass(), builder, "add", attributes.getField("ARMOR_TOUGHNESS").get(null), make.newInstance(id, (double) toughness, add), groupOf);
            if (knockback > 0.0F) {
                invoke(builder.getClass(), builder, "add", attributes.getField("KNOCKBACK_RESISTANCE").get(null), make.newInstance(id, (double) knockback, add), groupOf);
            }
            return (net.minecraft.world.item.component.ItemAttributeModifiers) call(builder, "build");
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("ArmorItem#getDefaultAttributeModifiers", e.toString());
        }
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException { return invoke(target.getClass(), target, name); }

    private static Object invoke(Class<?> owner, Object target, String name, Object... args) throws ReflectiveOperationException {
        for (Method m : owner.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(owner.getName() + "#" + name);
    }
}
