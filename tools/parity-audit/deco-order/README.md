# 바닐라 실서버에서 장식 순서까지 맞춘 지형 정답 뽑기

worldgen-oracle 은 청크를 정해진 순서로 장식하는데, 벚나무 숲처럼 이웃 청크로 많이 넘치는 곳은 실서버와 몇 칸 어긋난다. 그런 칸은 실서버의 저장본과 그때의 장식 순서를 함께 쓴다.

1. `javac -cp asm.jar *.java` 뒤 `Premain-Class: DecoAgent` 를 적은 jar 로 묶는다. 이름은 Mojang 이름을 쓰므로 서버도 Mojang 이름 jar 로 켠다(vanilla-extract 캐시의 `work/server-mojmap.jar` 와 `work/libs`).
2. 새 폴더에서 `java -javaagent:deco.jar -cp <deco.jar:asm:server-mojmap:libs> net.minecraft.server.Main --nogui`. `server.properties` 에 `level-seed`, `generate-structures=false`.
3. 켜지면 `gamerule randomTickSpeed 0`, `tick freeze`, 찾는 청크 둘레 3×3 을 `forceload add`, 몇 초 뒤 `save-all flush`, `stop`. 장식 순서는 `deco.txt` 에 남는다.
4. `BLOCKS_JSON=<판>/generated/reports/blocks.json python3 -I mca2fixture.py <시드> <x> <z> <서버 폴더> <정답 파일>`. 찍힌 순서에서 ±3 청크 안의 것을 시험에 적는다.

1.20.1 에는 `tick freeze` 가 없다. 같은 에이전트로 `LevelTicks.tick`·`ServerLevel.tickChunk`·`tickNonPassenger`·`runBlockEvents`·`Level.tickBlockEntities` 의 몸통을 비워 멈추고, `LevelChunk.postProcessGeneration` 의 `FluidState.tick` 호출을 빼면 흐른 물·용암도 없다.

바닐라 jar 와 저장본은 커밋하지 않는다.
