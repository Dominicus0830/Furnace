package io.papermc.paper.datapack;

import java.util.Collection;
import java.util.List;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

/** Paper: NMS 팩 저장소의 Bukkit 보기. 서버의 것은 CompatDatapacks 가 상속해 Furnace 데이터 팩에 곧바로 잇는다. */
public class PaperDatapackManager implements DatapackManager {

    private final PackRepository repository;

    public PaperDatapackManager(PackRepository repository) { this.repository = repository; }

    @Override
    public void refreshPacks() { repository.reload(); }

    @Override
    public Datapack getPack(String name) {
        Pack pack = name == null ? null : repository.getPack(name);
        return pack == null ? null : new PaperDatapack(pack, repository.getSelectedPacks().contains(pack));
    }

    @Override
    public Collection<Datapack> getPacks() {
        Collection<Pack> enabled = repository.getSelectedPacks();
        return repository.getAvailablePacks().stream().<Datapack>map(p -> new PaperDatapack(p, enabled.contains(p))).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public Collection<Datapack> getEnabledPacks() {
        List<Datapack> out = new java.util.ArrayList<>();
        for (Pack p : repository.getSelectedPacks()) out.add(new PaperDatapack(p, true));
        return out;
    }
}
