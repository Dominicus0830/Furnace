// 업데이트 폴더(Paper FileProviderSource#checkUpdate): 시작·전체 다시 읽기 때 plugins/update/ 에 같은 이름의 플러그인 jar 가 있으면 바꿔 넣는다.
// 새 파일 내용을 기존 jar 에 덮어쓰고, 새 파일의 이름으로 바꾼 뒤 update/ 쪽은 지운다. 이름은 설명 파일의 name(대소문자 구분)으로 가린다.
package org.domi.furnace.server.plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;

final class PluginUpdates {

    private PluginUpdates() {}

    /**
     * jars 각각에 대해 updateDir 에서 같은 이름의 jar 를 찾아 바꾼다(이름 순 첫 번째). nameOf 는 읽을 수 없으면 null.
     * 새 파일 이름이 다른 jar 와 겹치면 그 파일을 지우지 않게 기존 이름을 둔다.
     */
    static void apply(List<Path> jars, Path updateDir, Function<Path, String> nameOf, Logger log) {
        if (!Files.isDirectory(updateDir)) return;
        for (Path jar : jars) {
            List<Path> updates;
            try (Stream<Path> s = Files.list(updateDir)) {
                updates = s.filter(p -> p.toString().endsWith(".jar") && Files.isRegularFile(p)).sorted().toList();
            } catch (IOException e) {
                log.error(Lang.t("plugin.update-failed", updateDir), e);
                return;
            }
            if (updates.isEmpty()) return;
            String name = nameOf.apply(jar);
            if (name == null) continue;
            for (Path update : updates) {
                if (!name.equals(nameOf.apply(update))) continue;
                try {
                    Files.copy(update, jar, StandardCopyOption.REPLACE_EXISTING);
                    Path renamed = jar.resolveSibling(update.getFileName());
                    if (!renamed.equals(jar) && Files.notExists(renamed)) Files.move(jar, renamed);
                    Files.delete(update);
                    log.info(Lang.t("plugin.updated", name, update.getFileName()));
                } catch (IOException e) {
                    log.error(Lang.t("plugin.update-failed", update), e);
                }
                break;
            }
        }
    }
}
