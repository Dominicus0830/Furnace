package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** 엔티티 종류의 기본 속성(DefaultAttributes 의 AttributeSupplier — 종류마다 createAttributes 코드). 인자: <출력>. 속성은 레지스트리 순. */
public class ExportEntityDefaultAttributes {
    @SuppressWarnings("unchecked")
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        out.println("# 자동 생성(" + Vanilla.generator("ExportEntityDefaultAttributes") + ", 바닐라 " + Vanilla.mc() + "): 엔티티종류 속성 기본값");
        int n = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!DefaultAttributes.hasSupplier(type)) continue;
            AttributeSupplier s = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            for (int i = 0; i < BuiltInRegistries.ATTRIBUTE.size(); i++) {
                // 1.21.3 부터 getHolder(int) → get(int)
                String byId = Vanilla.has(net.minecraft.core.Registry.class, "getHolder", 1) ? "getHolder" : "get";
                Holder<Attribute> h = (Holder<Attribute>) ((java.util.Optional<?>) Vanilla.call(BuiltInRegistries.ATTRIBUTE, byId, i)).orElseThrow();
                if (!s.hasAttribute(h)) continue;
                out.println(BuiltInRegistries.ENTITY_TYPE.getKey(type) + " " + BuiltInRegistries.ATTRIBUTE.getKey(h.value()) + " " + s.getBaseValue(h));
                n++;
            }
        }
        out.close();
        System.out.println("exported " + n);
    }
}
