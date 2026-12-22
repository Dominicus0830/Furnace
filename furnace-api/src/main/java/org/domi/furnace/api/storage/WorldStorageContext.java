// 저장 백엔드를 열 때 서버가 주는 월드 정보.
package org.domi.furnace.api.storage;

import java.nio.file.Path;

/**
 * @param worldName 월드 이름(기본 월드는 server.properties {@code level-name}, 추가 월드는 {@code WorldCreator#name})
 * @param levelKey  레벨(차원) 키(minecraft:overworld, minecraft:the_nether, …)
 * @param seed      그 차원의 생성 시드
 * @param directory 바닐라라면 region/·entities/·poi/ 가 놓일 차원 폴더(기본 오버월드는 월드 폴더, 네더는 {@code DIM-1}). level.dat·data/
 *                  같은 다른 파일은 백엔드와 상관없이 여기 남는다
 */
public record WorldStorageContext(String worldName, String levelKey, long seed, Path directory) {}
