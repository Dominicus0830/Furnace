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
    private final java.util.Set<org.bukkit.FeatureFlag> features;
    private final boolean required;
    private final DatapackSource source;

    PaperDatapack(Pack pack, boolean enabled) {
        this.name = pack.getId();
        this.compatibility = Compatibility.valueOf(pack.getCompatibility().name());
        this.enabled = enabled;
        this.features = org.domi.furnace.compat.paper.CompatDatapacks.flags(NmsPackRepository.featureNames(pack));
        this.required = pack.isRequired();
        this.source = source(pack.getPackSource());
    }

    private static DatapackSource source(net.minecraft.server.packs.repository.PackSource s) {
        if (s == net.minecraft.server.packs.repository.PackSource.DEFAULT) return DatapackSource.DEFAULT;
        if (s == net.minecraft.server.packs.repository.PackSource.BUILT_IN) return DatapackSource.BUILT_IN;
        if (s == net.minecraft.server.packs.repository.PackSource.FEATURE) return DatapackSource.FEATURE;
        if (s == net.minecraft.server.packs.repository.PackSource.WORLD) return DatapackSource.WORLD;
        if (s == net.minecraft.server.packs.repository.PackSource.SERVER) return DatapackSource.SERVER;
        return new DatapackSourceImpl(s.toString());
    }

    @Override
    public boolean isRequired() { return required; }

    @Override
    public java.util.Set<org.bukkit.FeatureFlag> getRequiredFeatures() { return features; }

    @Override
    public DatapackSource getSource() { return source; }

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
