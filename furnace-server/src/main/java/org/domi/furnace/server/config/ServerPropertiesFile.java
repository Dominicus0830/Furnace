// 바닐라 DedicatedServerSettings — server.properties 의 현재 값과 파일 경로를 쥐고, 값이 바뀌면(white-list 등) 파일을 다시 쓴다.
package org.domi.furnace.server.config;

import java.nio.file.Path;
import java.util.Properties;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.dedicated.DedicatedServerSettings")
public final class ServerPropertiesFile {

    private final Path source;
    private volatile ServerProperties properties;

    public ServerPropertiesFile(Path source) {
        this.source = source;
        this.properties = ServerProperties.fromFile(source);
    }

    public ServerProperties get() { return properties; }

    public Path path() { return source; }

    public void forceSave() { properties.store(source); }

    /** 파일을 다시 읽는다(/reload config — Paper CraftServer.reload 처럼 새 값으로 바꾼다). 저장하지 않는다. 새 값을 돌려준다. */
    public synchronized ServerProperties reload() {
        var raw = ServerProperties.loadFromFile(source);
        // 비밀 값 줄이 없는 파일을 다시 읽을 때마다 새로 만들지 않는다
        raw.putIfAbsent("management-server-secret", properties.managementServerSecret);
        properties = new ServerProperties(raw);
        return properties;
    }

    /** 바뀐 Properties 로 다시 해석하고 저장한다. 예: update(p -> p.whiteList.with(true)). */
    public synchronized ServerPropertiesFile update(java.util.function.Function<ServerProperties, Properties> op) {
        properties = new ServerProperties(op.apply(properties));
        forceSave();
        return this;
    }
}
