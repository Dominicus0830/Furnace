package io.papermc.paper.datapack;

import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.Pack;
import org.domi.furnace.compat.nms.NmsPackRepository;

/** Paper: 팩 하나의 사본(만들 때의 켜짐 상태를 지닌다). */
public class PaperDatapack implements Datapack {

    private final String name;
    private final Compatibility compatibility;
    private final boolean enabled;

    PaperDatapack(Pack pack, boolean enabled) {
        this.name = pack.getId();
        this.compatibility = Compatibility.valueOf(pack.getCompatibility().name());
        this.enabled = enabled;
    }

    @Override
    public String getName() { return name; }

    @Override
    public Compatibility getCompatibility() { return compatibility; }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public void setEnabled(boolean enabled) {
        if (enabled == this.enabled) return;
        MinecraftServer server = MinecraftServer.getServer();
        List<String> names = new ArrayList<>(NmsPackRepository.packRepository(server).getSelectedPacks().stream().map(Pack::getId).toList());
        if (enabled) names.add(name);
        else names.remove(name);
        server.reloadResources(names, ServerResourcesReloadedEvent.Cause.PLUGIN);
    }
}
