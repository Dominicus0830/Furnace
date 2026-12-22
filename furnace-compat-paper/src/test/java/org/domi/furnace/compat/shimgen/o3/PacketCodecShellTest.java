package org.domi.furnace.compat.shimgen.o3;

import java.net.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("full-shells")
class PacketCodecShellTest {
    @Test
    @SuppressWarnings("unchecked")
    void survey() throws Exception {
        Path tmp = Files.createTempDirectory("o3-packets");
        List<URL> vanUrls = new ArrayList<>(); List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")))) { if (line.isBlank()) continue; vanUrls.add(Path.of(line.trim()).toUri().toURL()); vanPaths.add(line.trim()); }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaPacketProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        StringBuilder o = new StringBuilder();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            var out = System.out; var err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            Class<?> vp = Class.forName("furnaceo3.VanillaPacketProbe", true, van);
            Class.forName("net.minecraft.SharedConstants", true, van).getMethod("tryDetectVersion").invoke(null);
            Class.forName("net.minecraft.server.Bootstrap", true, van).getMethod("bootStrap").invoke(null);
            vp.getMethod("init").invoke(null);
            System.setOut(out); System.setErr(err);
            Thread.currentThread().setContextClassLoader(shim);
            Class<?> sp = Class.forName(PacketCodecProbe.class.getName(), true, shim);
            sp.getMethod("init").invoke(null);
            try {
                var samples = vp.getMethod("samples", boolean.class, int.class, int.class, int.class, long.class);
                var routes = sp.getMethod("routes", boolean.class, int.class, byte[].class);
                for (boolean cb : new boolean[] {true, false}) {
                    for (var e : new TreeMap<>((Map<String, Integer>) vp.getMethod("kinds", boolean.class).invoke(null, cb)).entrySet()) {
                        int id = e.getValue();
                        Thread.currentThread().setContextClassLoader(van);
                        List<byte[]> s = (List<byte[]>) samples.invoke(null, cb, id, 20, 20000, 7L + id);
                        Thread.currentThread().setContextClassLoader(shim);
                        List<Map<String, Integer>> r = List.of(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>());
                        for (byte[] f : s) {
                            int hdr = id < 128 ? 1 : 2;
                            String[] x = (String[]) routes.invoke(null, cb, id, Arrays.copyOfRange(f, hdr, f.length));
                            for (int i = 0; i < 4; i++) r.get(i).merge(x[i].startsWith("DIFF") && r.get(i).keySet().stream().anyMatch(k -> k.startsWith("DIFF")) ? "DIFF.." : x[i], 1, Integer::sum);
                        }
                        o.append(cb ? "C " : "S ").append(e.getKey()).append(" n=").append(s.size());
                        String[] nm = {" V=", " B=", " VB=", " BV="};
                        for (int i = 0; i < 4; i++) o.append(" ||").append(nm[i]).append(r.get(i).equals(Map.of("ok", s.size())) ? "OK" : r.get(i).toString());
                        o.append('\n');
                    }
                }
            } finally { sp.getMethod("close").invoke(null); }
        } finally { Thread.currentThread().setContextClassLoader(old); Files.writeString(Path.of("/tmp/w/routes.txt"), o); }
    }
}
