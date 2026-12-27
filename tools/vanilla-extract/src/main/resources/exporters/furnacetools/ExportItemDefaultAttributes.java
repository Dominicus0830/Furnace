package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

/** 아이템의 기본 속성 수정자(Item.getDefaultAttributeModifiers(칸)). 수정자는 UUID 로 구분하고 이름은 저장·표시용이다(빈칸이 있어 맨 끝에 적는다). 인자: <출력>. */
public class ExportItemDefaultAttributes {
    static final String[] OPS = {"addition", "multiply_base", "multiply_total"};

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<Item> reg = BuiltInRegistries.ITEM;
        out.println("# 자동 생성(" + Vanilla.generator("ExportItemDefaultAttributes") + ", 바닐라 " + Vanilla.mc() + "): 아이템 속성 수정자UUID 양 연산 칸 수정자이름");
        int n = 0;
        for (Item item : reg) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                for (var e : item.getDefaultAttributeModifiers(slot).entries()) {
                    var m = e.getValue();
                    out.println(reg.getKey(item) + " " + BuiltInRegistries.ATTRIBUTE.getKey(e.getKey()) + " " + m.getId() + " " + m.getAmount() + " "
                            + OPS[m.getOperation().toValue()] + " " + slot.getName() + " " + m.getName());
                    n++;
                }
            }
        }
        out.close();
        System.out.println("exported " + n);
    }
}
