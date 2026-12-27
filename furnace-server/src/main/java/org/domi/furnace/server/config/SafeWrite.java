// 설정 파일 갈아 끼우기: 임시 파일에 다 쓴 뒤 바꾸므로 중간에 꺼져도 반쪽 파일이 남지 않는다. 바로 가기(심볼릭 링크)는 가리키는 파일을 바꾸고 파일 권한은 지킨다
// (furnace.properties 에는 비밀 값이 있을 수 있다). 파일 하나만 마운트한 컨테이너처럼 바꿔 끼울 수 없는 곳에서는 그 자리에 덮어쓴다.
package org.domi.furnace.server.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;

public final class SafeWrite {

    private SafeWrite() {}

    public static void replace(Path file, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (!Files.exists(file)) {
            Files.write(file, bytes);
            return;
        }
        Path real = file.toRealPath();
        Path tmp = null;
        try {
            tmp = Files.createTempFile(real.getParent(), "." + real.getFileName(), ".tmp");   // 주인만 읽는 권한으로 만들어진다
            Files.write(tmp, bytes);
            var view = Files.getFileAttributeView(tmp, PosixFileAttributeView.class);
            if (view != null) view.setPermissions(Files.getPosixFilePermissions(real));
            Files.move(tmp, real, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.write(real, bytes);
        } finally {
            if (tmp != null) Files.deleteIfExists(tmp);
        }
    }
}
