package b;
import java.util.*; import org.bukkit.*;
import com.sk89q.worldedit.*; import com.sk89q.worldedit.bukkit.BukkitAdapter; import com.sk89q.worldedit.math.BlockVector3; import com.sk89q.worldedit.regions.CuboidRegion;
class We {
    static void mix(MassBench p) {
        try (EditSession e = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(p.w))) {
            for (int y = -39; y < -33; y++) for (int z = 0; z < 32; z++) for (int x = 0; x < 32; x++) e.setBlock(BlockVector3.at(x, y, z), BukkitAdapter.adapt(Bukkit.createBlockData("minecraft:" + p.mix(x, y, z))));
        } catch (Exception x) { throw new RuntimeException(x); }
    }
    static void add(MassBench p, List<MassBench.Scene> out) {
        out.add(new MassBench.Scene("weset", i -> {
            try (EditSession e = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(p.w))) {
                var r = new CuboidRegion(BukkitAdapter.adapt(p.w), BlockVector3.at(0, -40, 0), BlockVector3.at(63, -25, 63));
                e.setBlocks((com.sk89q.worldedit.regions.Region) r, BukkitAdapter.adapt((i % 2 == 0 ? Material.STONE : Material.AIR).createBlockData()));
            } catch (Exception x) { throw new RuntimeException(x); }
        }));
    }
}
