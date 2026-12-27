package net.minecraft.world.entity.ai.attributes;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;

/** 속성 수정자(Mojang 이름 shim, easy-nms E4c-2). 바닐라처럼 UUID 가 같으면 같은 수정자다. */
class AttributeModifier {

    private final double amount;
    private final Operation operation;
    private final Supplier<String> nameGetter;
    private final UUID id;

    public AttributeModifier(String name, double amount, Operation operation) { this(randomId(), () -> name, amount, operation); }

    public AttributeModifier(UUID uuid, String name, double amount, Operation operation) { this(uuid, () -> name, amount, operation); }

    public AttributeModifier(UUID uuid, Supplier<String> nameGetter, double amount, Operation operation) {
        this.id = uuid;
        this.nameGetter = nameGetter;
        this.amount = amount;
        this.operation = operation;
    }

    /** 바닐라 {@code Mth.createInsecureUUID(스레드마다의 난수)} 와 같은 꼴(판 4). */
    private static UUID randomId() {
        var r = java.util.concurrent.ThreadLocalRandom.current();
        return new UUID(r.nextLong() & 0xFFFFFFFFFFFF0FFFL | 0x4000L, r.nextLong() & 0x3FFFFFFFFFFFFFFFL | Long.MIN_VALUE);
    }

    public UUID getId() { return id; }

    public String getName() { return nameGetter.get(); }

    public Operation getOperation() { return operation; }

    public double getAmount() { return amount; }

    @Override
    public boolean equals(Object o) { return this == o || o != null && getClass() == o.getClass() && java.util.Objects.equals(id, ((AttributeModifier) o).id); }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() { return "AttributeModifier{amount=" + amount + ", operation=" + operation + ", name='" + getName() + "', id=" + id + "}"; }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", getName());
        tag.putDouble("Amount", amount);
        tag.putInt("Operation", operation.toValue());
        tag.putUUID("UUID", id);
        return tag;
    }

    /** 바닐라처럼 UUID 나 연산 번호가 틀리면 null. */
    public static AttributeModifier load(CompoundTag tag) {
        try {
            return new AttributeModifier(tag.getUUID("UUID"), tag.getString("Name"), tag.getDouble("Amount"), Operation.fromValue(tag.getInt("Operation")));
        } catch (Exception e) {
            return null;
        }
    }

    /** 연산(바닐라 순서·번호). */
    public enum Operation {
        ADDITION(0),
        MULTIPLY_BASE(1),
        MULTIPLY_TOTAL(2);

        private static final Operation[] OPERATIONS = {ADDITION, MULTIPLY_BASE, MULTIPLY_TOTAL};

        private final int value;

        Operation(int value) { this.value = value; }

        public int toValue() { return value; }

        public static Operation fromValue(int id) {
            if (id < 0 || id >= OPERATIONS.length) throw new IllegalArgumentException("No operation with value " + id);
            return OPERATIONS[id];
        }
    }
}
