package furnaceprobe;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** 모든 플러그인이 켜진 뒤(첫 틱) 켜짐 여부를 한 줄씩 남긴다. 로그 문구·언어가 서버마다 달라도 같게 판정하려는 것. */
public final class Probe extends JavaPlugin {
    @Override
    public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (Plugin p : Bukkit.getPluginManager().getPlugins()) getLogger().info("PROBE " + p.getName() + " " + p.isEnabled());
            getLogger().info("PROBE-END");
        }, 40L);
    }
}
