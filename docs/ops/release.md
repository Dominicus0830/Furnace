# 공개 빌드 릴리스 순서

이름·태그 규칙은 `version-tags.md`. **SHIM 100% 에 도달하고 도미니코가 시작을 말하기 전에는 아래를 하지 않는다.**

배포 저장소(Furnace-MC/Furnace)는 `claude` 이름·표시가 든 커밋을 받지 않는다. 작성자는 `Dominicus0830 <dev@dominicus.kr>`. 클라우드에서는 쓰기가 안 되므로 PC 에서 한다. `claude/*`, `CLAUDE.md`, `docs/`, `ci.yml` 은 올리지 않는다.

## 처음 한 번
1. 옛 `1.21.1` 태그와 브랜치를 지운다(둘 다 `main` 의 조상이라 코드는 남는다. 지우기 전에 `git merge-base --is-ancestor` 로 확인한다). `main`, `oracle`, `tools` 는 둔다.
2. 그 태그·브랜치를 가리키는 링크(README, 웹)가 있는지 찾아 고친다.

## 릴리스마다
1. 개발 저장소 기준 브랜치의 전체 시험이 초록인 커밋을 고른다.
2. 배포 저장소 `main` 에 소스 스냅샷을 커밋하고 올린다.
3. 번호를 정한다: `tools/release/furnace-tag.sh next-build 1.21.1` → 이름 `1.21.1-ember.<번호>`.
4. 배포 저장소의 그 커밋에 주석 태그를 단다: `git tag -a <이름> -m <이름>` (아직 올리지 않는다).
5. 그 체크아웃에서 jar 를 만든다(`version-tags.md` 7절의 서명표 먼저):
   ```
   tools/compat/sig-tables.sh
   ./gradlew -PrequireFullShells :furnace-server:releaseJar
   ```
   산출물 `furnace-server/build/release/furnace-<이름>.jar`. 필요한 도구가 배포 저장소에 없으면 같은 내용의 개발 저장소 커밋에서 `-PfurnaceBuildVersion=<이름>` 을 붙여 만든다(이때 `Git-Commit` 은 개발 저장소 값).
6. **공개 전 확인:** jar 안에 Mojang 서버의 코드·자산·데이터가 들어 있으면 올리지 않고 도미니코에게 묻는다(`unzip -l` 로 목록 확인).
7. jar 를 켜서 `/version` 이 이름을 그대로 말하는지, 평소 쓰는 플러그인이 켜지는지 본다.
8. 태그를 올리고 GitHub 릴리스를 만든다. ember·smelt 는 사전 릴리스로 표시한다:
   ```
   git push origin refs/tags/<이름>
   gh release create <이름> furnace-server/build/release/furnace-<이름>.jar --title "Furnace <이름>" --prerelease --notes-file <바뀐 점>
   ```
   안정 버전은 `--prerelease` 를 빼야 한다.

## 다음 마크 버전으로 넘어갈 때
`main` 이 넘어가기 직전 커밋에 `<MC>` 태그를 달고, 거기서 `ver/<MC>` 를 만든다.
