// 실린 네이티브 압축 파일이 이 기계에서 읽히고 java.util.zip 과 서로 푸는지 본다(.github/workflows/native-compress.yml).
//   javac -cp <netty-common.jar:netty-buffer.jar> -d out <NativeDeflate.java> LoadCheck.java
//   java -cp <같은 jar:out:furnace-server/src/main/resources> LoadCheck <gzip 파일>
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import org.domi.furnace.server.compress.NativeDeflate;

public class LoadCheck {
    public static void main(String[] a) throws Exception {
        if (!NativeDeflate.available()) throw new AssertionError("not loaded: " + NativeDeflate.failure());
        Random r = new Random(1);
        for (int i = 0; i < 500; i++) {
            byte[] d = new byte[r.nextInt(300_000)];
            int alphabet = 1 + r.nextInt(200);
            for (int k = 0; k < d.length; k++) d[k] = (byte) r.nextInt(alphabet);
            check(d);
        }
        byte[] chunk;
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(Files.readAllBytes(Path.of(a[0]))))) { chunk = in.readAllBytes(); }
        check(chunk);
        double nat = 1e18, jav = 1e18;
        int nl = 0, jl = 0;
        for (int round = 0; round < 5; round++) {
            long t = System.nanoTime();
            for (int i = 0; i < 200; i++) nl = NativeDeflate.deflate(chunk, -1).length;
            nat = Math.min(nat, (System.nanoTime() - t) / 200e3);
            t = System.nanoTime();
            for (int i = 0; i < 200; i++) jl = zlib(chunk).length;
            jav = Math.min(jav, (System.nanoTime() - t) / 200e3);
        }
        System.out.printf("OK %s java=%s chunk %d B: native %.0f us %d B, zlib %.0f us %d B%n",
                NativeDeflate.platform(), System.getProperty("java.vm.version"), chunk.length, nat, nl, jav, jl);
    }

    static void check(byte[] d) throws Exception {
        byte[] z = NativeDeflate.deflate(d, -1);
        if (!Arrays.equals(d, new InflaterInputStream(new ByteArrayInputStream(z)).readAllBytes())) throw new AssertionError("zlib cannot read libdeflate output");
        if (!Arrays.equals(d, NativeDeflate.inflate(zlib(d)))) throw new AssertionError("libdeflate cannot read zlib output");
    }

    static byte[] zlib(byte[] d) {
        Deflater f = new Deflater();
        f.setInput(d);
        f.finish();
        byte[] o = new byte[d.length + d.length / 100 + 100];
        int n = f.deflate(o);
        f.end();
        return Arrays.copyOf(o, n);
    }
}
