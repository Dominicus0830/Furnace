package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipFile;

/**
 * {@link RuntimeShells} 를 돌려 빌드가 만든 껍데기 jar 와 항목 하나하나를 견준다. 다르면 실패한다.
 * 인자: {@link RuntimeShells} 의 앞 넷({@code 결과 jar} 는 작업 폴더에 둔다) + 빌드의 껍데기 jar.
 */
public final class RuntimeShellsCheck {
    private RuntimeShellsCheck() {}

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]).toAbsolutePath();
        FullShells.deleteTree(work);
        Path out = work.resolve("furnace-compat-shells.jar");
        RuntimeShells.main(new String[] {work.resolve("run").toString(), args[1], args[2], args[3], out.toString()});
        Map<String, byte[]> got = entries(out);
        Map<String, byte[]> want = entries(Path.of(args[4]));
        TreeSet<String> differ = new TreeSet<>();
        for (String n : want.keySet()) if (!Arrays.equals(want.get(n), got.get(n))) differ.add(n);
        for (String n : got.keySet()) if (!want.containsKey(n)) differ.add(n);
        if (!differ.isEmpty()) {
            throw new IllegalStateException(differ.size() + " entries differ between the first-start jar and the build jar, e.g. "
                    + differ.stream().limit(10).toList());
        }
        System.out.println("[shells] identical to the build jar: " + got.size() + " entries");
    }

    private static Map<String, byte[]> entries(Path jar) throws IOException {
        Map<String, byte[]> out = new TreeMap<>();
        try (ZipFile z = new ZipFile(jar.toFile())) {
            for (var en = z.entries(); en.hasMoreElements(); ) {
                var e = en.nextElement();
                if (e.isDirectory() || e.getName().equals("META-INF/MANIFEST.MF")) continue;
                out.put(e.getName(), z.getInputStream(e).readAllBytes());
            }
        }
        return out;
    }
}
