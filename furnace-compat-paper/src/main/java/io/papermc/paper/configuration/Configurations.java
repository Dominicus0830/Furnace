package io.papermc.paper.configuration;

/**
 * Paper 설정 파일 묶음의 상위 클래스(Paper 1.21.1 서버 쪽 {@code io.papermc.paper.configuration.Configurations}).
 *
 * <p>{@link PaperConfigurations} 의 상위 계층을 Paper 와 같게 맞추려고 둔다(계층이 다르면 이 형식을 쓰는 Paper 몸통 복사를 검증기가
 * 거절한다). Furnace 는 설정을 {@link GlobalConfiguration}·{@link WorldConfiguration} 으로 따로 읽어 인스턴스를 만들지 않는다.
 *
 * @param <G> 전역 설정 형식
 * @param <W> 월드 설정 형식
 */
public abstract class Configurations<G, W> {

    /** 월드 기본값 설정의 이름(Paper 원문과 같은 값). */
    public static final String WORLD_DEFAULTS = "__world_defaults__";

    Configurations() {}
}
