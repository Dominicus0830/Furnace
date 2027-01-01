// 시야 거리 비교용 시험 플러그인(Paper·Furnace 공용, Bukkit API 만). 콘솔에서:
//   vd pv|pt|ps <플레이어> <n>   Player#setViewDistance·setSimulationDistance·setSendViewDistance
//   vd wv|wt|ws <월드> <n>       World 의 같은 메서드
//   vd tp <플레이어> <월드> <청크x> <청크z>
//   vd measure <플레이어> <이름>  플레이어에서 +x 로 이어지는 불러온·엔티티 틱·블록 틱 범위와 getter 값을 "VD {json}" 한 줄로
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Furnace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ViewDistanceProbe extends JavaPlugin {
    private static final int MAX = 40, Y = 100;

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        try {
            run(a);
        } catch (Throwable t) {
            getLogger().info("VD-ERROR " + String.join(" ", a) + " " + t);
        }
        return true;
    }

    private void run(String[] a) {
        if (a[0].startsWith("p")) {
            Player p = Bukkit.getPlayerExact(a[1]);
            int n = Integer.parseInt(a[2]);
            switch (a[0]) {
                case "pv" -> p.setViewDistance(n);
                case "pt" -> p.setSimulationDistance(n);
                default -> p.setSendViewDistance(n);
            }
        } else if (a[0].startsWith("w")) {
            World w = Bukkit.getWorld(a[1]);
            int n = Integer.parseInt(a[2]);
            switch (a[0]) {
                case "wv" -> w.setViewDistance(n);
                case "wt" -> w.setSimulationDistance(n);
                default -> w.setSendViewDistance(n);
            }
        } else if (a[0].equals("tp")) {
            Player p = Bukkit.getPlayerExact(a[1]);
            p.setAllowFlight(true);
            p.setFlying(true);
            p.teleport(new Location(Bukkit.getWorld(a[2]), Integer.parseInt(a[3]) * 16 + 8.5, 120, Integer.parseInt(a[4]) * 16 + 8.5));
        } else {
            measure(Bukkit.getPlayerExact(a[1]), a[2]);
        }
    }

    private record Mark(ArmorStand stand, Block furnace, int[] before) {}

    private void measure(Player p, String name) {
        World w = p.getWorld();
        int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
        List<Mark> marks = new ArrayList<>();
        int loaded = -1, square = 0;
        for (int k = 0; k <= MAX; k++) {
            if (!w.isChunkLoaded(cx + k, cz)) break;
            loaded = k;
        }
        for (int dx = -MAX; dx <= MAX; dx++) for (int dz = -MAX; dz <= MAX; dz++) if (w.isChunkLoaded(cx + dx, cz + dz)) square++;
        for (int k = 0; k <= loaded; k++) {
            Block b = w.getBlockAt((cx + k) * 16 + 4, Y, cz * 16 + 4);
            b.setType(Material.FURNACE, false);
            Furnace f = (Furnace) b.getState();
            f.setBurnTime((short) 20000);
            f.update(true, false);
            ArmorStand as = w.spawn(new Location(w, (cx + k) * 16 + 8.5, Y, cz * 16 + 8.5), ArmorStand.class, e -> e.setGravity(false));
            marks.add(new Mark(as, b, new int[2]));
        }
        int far = loaded, count = square;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (Mark m : marks) read(m, m.before);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                int entity = -1, block = -1;
                for (int k = 0; k < marks.size(); k++) {
                    int[] now = new int[2];
                    read(marks.get(k), now);
                    if (now[0] > marks.get(k).before[0]) entity = k;
                    if (now[1] < marks.get(k).before[1]) block = k;
                }
                for (Mark m : marks) {
                    m.stand.remove();
                    m.furnace.setType(Material.AIR, false);
                }
                getLogger().info("VD {\"name\":\"" + name + "\",\"world\":\"" + w.getName() + "\",\"loaded\":" + far + ",\"chunks\":" + count + ",\"entity\":" + entity
                        + ",\"block\":" + block + ",\"P\":[" + p.getViewDistance() + "," + p.getSimulationDistance() + "," + p.getSendViewDistance()
                        + "],\"W\":[" + w.getViewDistance() + "," + w.getSimulationDistance() + "," + w.getSendViewDistance()
                        + "],\"S\":[" + Bukkit.getViewDistance() + "," + Bukkit.getSimulationDistance() + "]}");
            }, 30);
        }, 10);
    }

    private static void read(Mark m, int[] into) {
        into[0] = m.stand.getTicksLived();
        into[1] = m.furnace.getState() instanceof Furnace f ? f.getBurnTime() : -1;
    }
}
