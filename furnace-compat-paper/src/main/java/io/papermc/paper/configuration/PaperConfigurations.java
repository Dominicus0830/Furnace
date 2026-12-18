package io.papermc.paper.configuration;

/**
 * Paper 설정 파일 묶음 클래스(Paper 1.21.1 서버 쪽 {@code io.papermc.paper.configuration.PaperConfigurations}).
 *
 * <p>Furnace 는 Paper 설정을 {@link GlobalConfiguration}·{@link WorldConfiguration} 손 클래스로 따로 들고 있어 이 클래스의
 * 인스턴스는 만들지 않는다. 형식이 있어야 하는 까닭은 {@code net.minecraft.server.Services} 레코드의 마지막 칸이 이 형식이기
 * 때문이다 — Furnace 의 {@code MinecraftServer.services} 는 그 칸을 {@code null} 로 둔다. 상수 값은 Paper 원문(javap)과 같다.
 */
public class PaperConfigurations extends Configurations<GlobalConfiguration, WorldConfiguration> {

    static final String GLOBAL_CONFIG_FILE_NAME = "paper-global.yml";
    static final String WORLD_DEFAULTS_CONFIG_FILE_NAME = "paper-world-defaults.yml";
    static final String WORLD_CONFIG_FILE_NAME = "paper-world.yml";

    /** 설정 파일 폴더 이름. */
    public static final String CONFIG_DIR = "config";

    private PaperConfigurations() {}
}
