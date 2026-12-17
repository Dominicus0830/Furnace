package org.bukkit.craftbukkit;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;

/**
 * Paper 1.21.1 {@code CraftCrashReport} — 오류 보고서의 "CraftBukkit Information" 칸(서버 이름·플러그인·스레드·강제 로드 청크).
 * 차이 둘: ① Furnace 에는 {@code ServerBuildInfo} 가 없어 BrandInfo 줄을 Bukkit 값으로 채운다(이름=Bukkit.getName, 키=papermc:paper, 버전=Bukkit.getVersion). ② World.getPluginChunkTickets 가 없어 강제 로드 칸의 플러그인별 청크 수는 비운다.
 */
public class CraftCrashReport implements Supplier<String> {

    public CraftCrashReport() {
    }

    @Override
    public String get() {
        StringWriter value = new StringWriter();
        try {
            value.append("\n   BrandInfo: ").append(String.format("%s (%s) version %s", Bukkit.getName(), "papermc:paper", Bukkit.getVersion()));
            value.append("\n   Running: ").append(Bukkit.getName()).append(" version ").append(Bukkit.getVersion())
                    .append(" (Implementing API version ").append(Bukkit.getBukkitVersion()).append(") ")
                    .append(String.valueOf(Bukkit.getOnlineMode()));
            value.append("\n   Plugins: {");
            for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
                PluginDescriptionFile description = plugin.getDescription();
                boolean legacy = CraftMagicNumbers.isLegacy(description);
                value.append(' ').append(description.getFullName()).append(legacy ? "*" : "").append(' ').append(description.getMain())
                        .append(' ').append(java.util.Arrays.toString(description.getAuthors().toArray())).append(',');
            }
            value.append("}\n   Warnings: ").append(Bukkit.getWarningState().name());
            value.append("\n   Reload Count: ").append(String.valueOf(((CraftServer) Bukkit.getServer()).reloadCount));
            value.append("\n   Threads: {");
            for (Map.Entry<Thread, ? extends Object[]> entry : Thread.getAllStackTraces().entrySet()) {
                value.append(' ').append(entry.getKey().getState().name()).append(' ').append(entry.getKey().getName()).append(": ")
                        .append(java.util.Arrays.toString(entry.getValue())).append(',');
            }
            value.append("}\n ").append(Bukkit.getScheduler().toString());
            value.append("\n   Force Loaded Chunks: {");
            for (World world : Bukkit.getWorlds()) {
                value.append(' ').append(world.getName()).append(": {");
                // 차이: World.getPluginChunkTickets 가 아직 없어 플러그인별 청크 수 칸은 비운다(user-todo 2026-12-17-crash-report.md)
                value.append("},");
            }
            value.append("}");
        } catch (Throwable t) {
            value.append("\n   Failed to handle CraftCrashReport:\n");
            PrintWriter writer = new PrintWriter(value);
            t.printStackTrace(writer);
            writer.flush();
        }
        return value.toString();
    }
}
