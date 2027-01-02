# SNBT 바닐라 기준 파일 뽑기

`furnace-server/src/test/resources/snbt/vanilla-tagparser-1.21.8.tsv` 를 만드는 작은 하니스다(바닐라 jar 는 커밋하지 않는다).

1. `tools/cloud/prepare-shim-env.sh 1.21.8` — `~/.cache/furnace-vanilla-extract/1.21.8/work/` 에 `server-mojmap.jar` 와 `libs/` 가 생긴다.
2. `javac -cp <그 jar 들> -d out Dump.java`, `java -cp out:<그 jar 들> Dump 입력.txt 출력.tsv`(입력은 한 줄에 한 개).
3. `OK`·`ERR` 줄을 그대로 옮긴다. 오류 문구는 en_us 영어다(시험은 바닐라 언어 파일을 읽은 채로 견준다).

2027-01-02 에 무작위 입력을 섞은 8만 줄로 견주어 값·읽은 위치·오류 키·오류 위치가 모두 같았다.
