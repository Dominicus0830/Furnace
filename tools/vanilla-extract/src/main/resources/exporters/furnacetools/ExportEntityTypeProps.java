package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.StringJoiner;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * 엔티티 종류별 고정 값(EntityType 생성자 인자): 크기·눈높이·고정 크기·추적 거리·갱신 주기·스폰 크기 배율·기능 집합·면역 블록·붙는 점. 인자: <출력>.
 * <p>1.20.1 에는 붙는 점과 종류별 눈높이가 없다. 갓 만든 엔티티(기본 자세)에 물어 같은 뜻의 값으로 적는다:
 * 눈높이 = getEyeHeight(STANDING), passenger 의 y = getPassengersRidingOffset, vehicle 의 y = -getMyRidingOffset(탄 것의 높이 = 탈것 y + 앞의 값 - 뒤의 값).
 * 자세·나이·움직임에 따라 달라지는 값은 엔티티 코드가 다시 계산해야 한다. 플레이어는 서버 없이 만들 수 없어 바닐라 상수(1.62, 0.75배, -0.35)를 적는다.
 */
public class ExportEntityTypeProps {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<EntityType<?>> reg = BuiltInRegistries.ENTITY_TYPE;
        Field immune = EntityType.class.getDeclaredField("immuneTo");
        immune.setAccessible(true);
        Level level = EntityLab.fakeLevel(EntityLab.registryAccess());
        out.println("# 자동 생성(" + Vanilla.generator("ExportEntityTypeProps") + ", 바닐라 " + Vanilla.mc()
                + "): 종류 너비 높이 눈높이 고정 추적거리 갱신주기 스폰배율 기능(,) 면역블록(, 없으면 -) 붙는점(종류:x,y,z/…; 없으면 -)");
        int n = 0;
        for (EntityType<?> t : reg) {
            EntityDimensions d = t.getDimensions();
            StringJoiner features = new StringJoiner(",");
            for (var f : FeatureFlags.REGISTRY.toNames(t.requiredFeatures())) features.add(f.toString());
            StringJoiner blocks = new StringJoiner(",");
            for (Object b : (Iterable<?>) immune.get(t)) blocks.add(BuiltInRegistries.BLOCK.getKey((Block) b).toString());
            float eye = 1.62F;
            double passenger = d.height * 0.75, riding = -0.35;
            if (t != EntityType.PLAYER) {
                Entity e = EntityLab.create(t, level);
                eye = e.getEyeHeight(Pose.STANDING);
                passenger = e.getPassengersRidingOffset();
                // 1.20.1 셜커의 값은 탈것을 봐야 나온다(보트·광산 수레만 다름) — 나머지 탈것에서의 값은 Entity 의 0
                riding = e instanceof net.minecraft.world.entity.monster.Shulker ? 0.0 : e.getMyRidingOffset();
            }
            // 1.20.1 의 EntityType 에는 스폰 크기 배율이 없다(1.20.5 부터): 1
            out.println(reg.getKey(t) + " " + d.width + " " + d.height + " " + eye + " " + d.fixed + " "
                    + t.clientTrackingRange() + " " + t.updateInterval() + " 1.0 " + features + " "
                    + (blocks.length() == 0 ? "-" : blocks) + " passenger:0.0," + passenger + ",0.0;vehicle:0.0," + (0.0 - riding) + ",0.0;name_tag:0.0," + (double) d.height + ",0.0");
            n++;
        }
        out.close();
        System.out.println("exported " + n);
    }
}
