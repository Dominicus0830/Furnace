package org.domi.furnace.tools.extract;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;

/** 내려받기 + sha1 확인 + 캐시. 이미 받은 파일의 sha1 이 맞으면 다시 받지 않는다. 결과는 캐시 폴더에만 둔다(커밋 금지). */
public final class Downloader {
    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    public String text(String url) throws IOException {
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) throw new IOException("내려받기 실패 " + r.statusCode() + ": " + url);
            return r.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("내려받기 중단: " + url, e);
        }
    }

    /** url 을 target 으로. sha1 이 주어지면 일치할 때만 받아들인다. */
    public Path file(String url, String sha1, Path target) throws IOException {
        if (Files.isRegularFile(target) && (sha1 == null || sha1(target).equalsIgnoreCase(sha1))) return target;
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".part");
        IOException last = null;
        for (int attempt = 0; attempt < 6; attempt++) {   // 인터넷이 잠깐 끊겨도 넘어가게(첫 기동 때도 돈다): 1·2·4·8·16초
            try {
                if (attempt > 0) Thread.sleep(1000L << (attempt - 1));
                HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                int code = r.statusCode();
                try (InputStream in = r.body()) {
                    if (code == 200) Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                }
                if (code != 200) {
                    last = new IOException("내려받기 실패 " + code + ": " + url);
                    if (code != 429 && code < 500) throw last;   // 없는 파일 등은 다시 해도 같다
                    continue;
                }
                if (sha1 != null && !sha1(tmp).equalsIgnoreCase(sha1)) {
                    Files.deleteIfExists(tmp);
                    last = new IOException("sha1 이 맞지 않는다: " + url);
                    continue;
                }
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                return target;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("내려받기 중단: " + url, e);
            } catch (IOException e) {
                if (e == last) throw e;
                last = e;
            }
        }
        throw last;
    }

    public static String sha1(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
