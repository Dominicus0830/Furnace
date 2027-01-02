package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * 엔티티 종류별 고정 값(EntityType 생성자 인자): 크기·눈높이·고정 크기·추적 거리·갱신 주기·스폰 크기 배율·기능 집합·면역 블록·붙는 점.
 * 붙는 점은 바닐라 Builder.build 가 채운 대체 점까지 전부(EntityAttachments 의 private 지도). 인자: <출력>.
 */
public class ExportEntityTypeProps {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<EntityType<?>> reg = BuiltInRegistries.ENTITY_TYPE;
        Field points = EntityAttachments.class.getDeclaredField("attachments");
        points.setAccessible(true);
        Field scale = EntityType.class.getDeclaredField("spawnDimensionsScale");
        scale.setAccessible(true);
        Field immune = EntityType.class.getDeclaredField("immuneTo");
        immune.setAccessible(true);
        out.println("# 자동 생성(" + Vanilla.generator("ExportEntityTypeProps") + ", 바닐라 " + Vanilla.mc()
                + "): 종류 너비 높이 눈높이 고정 추적거리 갱신주기 스폰배율 기능(,) 면역블록(, 없으면 -) 붙는점(종류:x,y,z/…; 없으면 -)");
        int n = 0;
        for (EntityType<?> t : reg) {
            EntityDimensions d = t.getDimensions();
            StringJoiner features = new StringJoiner(",");
            for (var f : FeatureFlags.REGISTRY.toNames(t.requiredFeatures())) features.add(f.toString());
            StringJoiner blocks = new StringJoiner(",");
            for (Object b : immuneBlocks(immune.get(t))) blocks.add(BuiltInRegistries.BLOCK.getKey((Block) b).toString());
            @SuppressWarnings("unchecked")
            Map<EntityAttachment, List<Vec3>> map = (Map<EntityAttachment, List<Vec3>>) points.get(d.attachments());
            StringJoiner att = new StringJoiner(";");
            for (EntityAttachment k : EntityAttachment.values()) {
                List<Vec3> ps = map.get(k);
                if (ps == null) continue;
                StringJoiner p = new StringJoiner("/");
                for (Vec3 v : ps) p.add(v.x + "," + v.y + "," + v.z);
                att.add(k.name().toLowerCase(java.util.Locale.ROOT) + ":" + p);
            }
            out.println(reg.getKey(t) + " " + d.width() + " " + d.height() + " " + d.eyeHeight() + " " + d.fixed() + " "
                    + t.clientTrackingRange() + " " + t.updateInterval() + " " + scale.getFloat(t) + " " + features + " "
                    + (blocks.length() == 0 ? "-" : blocks) + " " + (att.length() == 0 ? "-" : att));
            n++;
        }
        out.close();
        System.out.println("exported " + n);
    }

    /** 면역 블록들. 26.2 부터 블록 집합이 아니라 블록 태그다(등록 순으로 푼다). */
    static Iterable<?> immuneBlocks(Object immune) {
        if (immune instanceof Iterable<?> set) return set;
        java.util.ArrayList<Block> out = new java.util.ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) if ((boolean) Vanilla.call(b.defaultBlockState(), "is", immune)) out.add(b);
        return out;
    }
}
