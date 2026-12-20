package org.domi.furnace.server.data;

import java.util.List;
import java.util.Map;

/**
 * 다시 읽히는 데이터(레시피·발전 과제) 표의 원문 한 벌. 표 순서의 id 전부, 그중 앞에서부터 데이터 팩에서 읽은 수,
 * 원문 JSON(데이터 팩 파일에서 읽은 id 만). 표가 바뀌기 전까지 같은 객체 — 플러그인 다리는 이 객체가 같으면 다시 읽지 않는다.
 */
public record JsonSources(List<String> order, int fromPacks, Map<String, String> json) {}
