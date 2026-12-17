package joptsimple;

/**
 * jopt-simple 의 명령줄 옵션 묶음 대역(컴파일 전용, jar·시험 실행 경로에 안 들어간다). Paper 의 {@code DedicatedServerProperties}·{@code Settings}
 * 생성자가 이 형식을 서명에 받아서, 호환 계층이 그 생성자에 {@code null}(옵션 없음 — Paper 도 그때는 파일 값만 쓴다)을 넘기는 코드를 컴파일하는 데만 쓴다.
 * 서명에만 나오므로 실행 때 진짜 클래스가 없어도 링크된다.
 */
public class OptionSet {}
