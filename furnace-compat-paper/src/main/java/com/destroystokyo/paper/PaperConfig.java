package com.destroystokyo.paper;

/**
 * 1.19 이전의 Paper 설정 클래스 이름. Paper 1.19 부터는 빈 클래스로만 남아 있다(값은 {@code io.papermc.paper.configuration}).
 *
 * <p>플러그인이 "Paper 서버인가"를 이 이름의 유무로 본다 — {@code io.papermc.paper.configuration.Configuration} 을 함께 보는
 * PaperLib 과 달리 이것 하나만 보는 플러그인도 있어서, Paper 처럼 빈 클래스로 둔다.
 */
@Deprecated(forRemoval = true)
public class PaperConfig {
}
