// 시험용: 다른 패키지 시험이 furnace.properties 내용으로 WorldSettings 를 만든다.
package org.domi.furnace.server.world;

public final class WorldSettingsAccess {

    private WorldSettingsAccess() {}

    public static WorldSettings from(java.util.Properties p) { return WorldSettings.from(p); }
}
