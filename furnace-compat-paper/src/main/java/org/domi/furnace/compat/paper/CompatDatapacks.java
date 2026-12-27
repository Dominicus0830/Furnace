// Paper PaperDatapackManager·PaperDatapack 에 해당 — furnace-api Furnace.dataPacks() 위의 얇은 보기.
package org.domi.furnace.compat.paper;

import io.papermc.paper.datapack.Datapack;
import io.papermc.paper.datapack.PaperDatapackManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.FeatureFlag;
import org.domi.furnace.api.datapack.DataPacks;

public final class CompatDatapacks extends PaperDatapackManager {

    public static final CompatDatapacks INSTANCE = new CompatDatapacks();

    private CompatDatapacks() { super(null); }   // 두 메서드를 다 덮으니 NMS 저장소는 쓰지 않는다

    private static DataPacks packs() { return Compat.furnace().dataPacks(); }

    @Override
    public Collection<Datapack> getPacks() { return wrap(packs().available()); }

    @Override
    public Collection<Datapack> getEnabledPacks() { return wrap(packs().enabled()); }

    private static Collection<Datapack> wrap(List<DataPacks.Pack> list) {
        List<Datapack> out = new ArrayList<>(list.size());
        for (DataPacks.Pack p : list) out.add(new Pack(p));
        return Collections.unmodifiableList(out);
    }

    /** 팩이 요청한 기능 플래그 이름 → 호환 FeatureFlag(알려진 것만, 요청 순서). */
    public static Set<FeatureFlag> flags(Set<String> names) {
        Set<FeatureFlag> out = new LinkedHashSet<>();
        for (String k : names) {
            String key = k.indexOf(':') < 0 ? "minecraft:" + k : k;
            for (FeatureFlag f : FLAGS) if (f.getKey().toString().equals(key)) out.add(f);
        }
        return Collections.unmodifiableSet(out);
    }

    /** 사본 하나 — Paper 처럼 만들 때의 켜짐 상태를 지닌다. equals 는 Object 그대로(Paper 와 같다). */
    static final class Pack implements Datapack {

        private final DataPacks.Pack pack;

        Pack(DataPacks.Pack pack) { this.pack = pack; }

        @Override
        public String getName() { return pack.id(); }

        @Override
        public Compatibility getCompatibility() { return Compatibility.valueOf(pack.compatibility().name()); }

        @Override
        public boolean isEnabled() { return pack.enabled(); }

        @Override
        public void setEnabled(boolean enabled) { packs().setEnabled(pack.id(), enabled); }

        @Override
        public String toString() { return "Datapack{" + pack.id() + "}"; }
    }

    /** Paper PaperFeatureFlagProviderImpl 의 바닐라 플래그 표(폐기된 둘은 없다). */
    private static final List<FeatureFlag> FLAGS = List.of(FeatureFlag.VANILLA, FeatureFlag.BUNDLE);
}
