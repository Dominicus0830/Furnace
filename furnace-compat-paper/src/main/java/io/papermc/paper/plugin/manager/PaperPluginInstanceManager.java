package io.papermc.paper.plugin.manager;

import java.util.AbstractList;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatPluginManager;

/**
 * Paper {@code PaperPluginInstanceManager} 의 목록 칸. Furnace 는 플러그인 목록을 서버 등록소 하나에만 두므로 두 칸은 그 등록소를 보이는 살아 있는
 * 보기다 — 여기서 빼면 그 플러그인이 꺼지고 등록소에서도 내려간다(Paper 에서 목록에서 뺀 것처럼 {@code getPlugin} 이 더는 주지 않는다).
 * 넣기는 받지 않는다(플러그인은 {@code PluginManager#loadPlugin} 으로 올린다).
 */
public final class PaperPluginInstanceManager {

    private final List<Plugin> plugins = new PluginList();
    private final Map<String, Plugin> lookupNames = new LookupNames();

    PaperPluginInstanceManager() {}

    private static Plugin[] loaded() { return org.bukkit.Bukkit.getPluginManager().getPlugins(); }

    private static void unload(Plugin plugin) { Compat.furnace().plugins().unload(CompatPluginManager.adapter(plugin)); }

    private static final class PluginList extends AbstractList<Plugin> {
        @Override
        public Plugin get(int index) { return loaded()[index]; }

        @Override
        public int size() { return loaded().length; }

        @Override
        public Plugin remove(int index) {
            Plugin p = loaded()[index];
            unload(p);
            return p;
        }
    }

    /** 열쇠는 Paper 처럼 소문자 이름과 provides 이름. */
    private static final class LookupNames extends AbstractMap<String, Plugin> {
        private static Map<String, Plugin> snapshot() {
            Map<String, Plugin> out = new LinkedHashMap<>();
            Plugin[] all = loaded();
            for (Plugin p : all) out.put(p.getName().toLowerCase(Locale.ENGLISH), p);
            for (Plugin p : all) {
                for (String provided : p.getPluginMeta().getProvidedPlugins()) out.putIfAbsent(provided.toLowerCase(Locale.ENGLISH), p);
            }
            return out;
        }

        @Override
        public Plugin get(Object key) { return snapshot().get(key); }

        @Override
        public boolean containsKey(Object key) { return snapshot().containsKey(key); }

        /** 플러그인 자신의 이름으로 뺄 때만 내린다 — provides 이름은 빼도 플러그인은 남는다. */
        @Override
        public Plugin remove(Object key) {
            Plugin p = snapshot().get(key);
            if (p != null && p.getName().toLowerCase(Locale.ENGLISH).equals(key)) unload(p);
            return p;
        }

        @Override
        public Set<Entry<String, Plugin>> entrySet() {
            Map<String, Plugin> now = snapshot();
            return new AbstractSet<>() {
                @Override
                public int size() { return now.size(); }

                @Override
                public Iterator<Entry<String, Plugin>> iterator() {
                    Iterator<Entry<String, Plugin>> it = now.entrySet().iterator();
                    return new Iterator<>() {
                        private Entry<String, Plugin> last;

                        @Override
                        public boolean hasNext() { return it.hasNext(); }

                        @Override
                        public Entry<String, Plugin> next() { return last = it.next(); }

                        @Override
                        public void remove() {
                            String key = last.getKey();
                            it.remove();
                            LookupNames.this.remove(key);
                        }
                    };
                }
            };
        }
    }
}
