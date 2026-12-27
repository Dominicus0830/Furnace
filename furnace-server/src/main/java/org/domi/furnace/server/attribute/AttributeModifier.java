// 바닐라 AttributeModifier: UUID·이름·양·연산(0 addition, 1 multiply_base, 2 multiply_total). 같은 수정자인지는 UUID 로만 가린다.
package org.domi.furnace.server.attribute;

import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.entity.ai.attributes.AttributeModifier")
public record AttributeModifier(UUID id, String name, double amount, int operation) {
    public static final int ADD_VALUE = 0, ADD_MULTIPLIED_BASE = 1, ADD_MULTIPLIED_TOTAL = 2;

    /** 바닐라 AttributeModifier(name, amount, operation): UUID 를 그 자리에서 뽑는다(엔티티·레벨 난수가 아닌 스레드 난수). */
    public static AttributeModifier random(String name, double amount, int operation) {
        var r = java.util.concurrent.ThreadLocalRandom.current();
        return new AttributeModifier(new UUID(r.nextLong() & 0xFFFFFFFFFFFF0FFFL | 0x4000L, r.nextLong() & 0x3FFFFFFFFFFFFFFFL | Long.MIN_VALUE), name, amount, operation);
    }

    /** 전리품 함수 set_attributes 의 연산 이름. 모르는 이름이면 -1. */
    public static int operationOf(String name) {
        return switch (name) {
            case "addition" -> ADD_VALUE;
            case "multiply_base" -> ADD_MULTIPLIED_BASE;
            case "multiply_total" -> ADD_MULTIPLIED_TOTAL;
            default -> -1;
        };
    }

    public String operationName() {
        return switch (operation) { case ADD_MULTIPLIED_BASE -> "multiply_base"; case ADD_MULTIPLIED_TOTAL -> "multiply_total"; default -> "addition"; };
    }

    /** 바닐라 save: {Name, Amount, Operation, UUID}. */
    public NbtCompound save() {
        NbtCompound t = new NbtCompound();
        t.putString("Name", name);
        t.put("Amount", amount);
        t.putInt("Operation", operation);
        t.put("UUID", uuidInts(id));
        return t;
    }

    /** 바닐라 load: UUID 나 연산 번호가 잘못되면 null(그 수정자를 버린다). 나머지는 없으면 빈 이름·0. */
    public static AttributeModifier load(NbtCompound t) {
        if (!(t.tags().get("UUID") instanceof int[] u) || u.length != 4) return null;
        int op = t.tags().get("Operation") instanceof Number n ? n.intValue() : 0;
        if (op < 0 || op > 2) return null;
        return new AttributeModifier(uuid(u), t.tags().get("Name") instanceof String s ? s : "",
                t.tags().get("Amount") instanceof Number a ? a.doubleValue() : 0.0, op);
    }

    private static int[] uuidInts(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    private static UUID uuid(int[] i) {
        return new UUID((long) i[0] << 32 | i[1] & 0xFFFFFFFFL, (long) i[2] << 32 | i[3] & 0xFFFFFFFFL);
    }
}
