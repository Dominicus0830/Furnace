# ItemMeta 컴포넌트 문자열·모험 모드 블록 목록 (가정 확인)

- `getAsComponentString()`·`getAsString()` 은 `[키=SNBT,…]`(minecraft: 접두 생략, 지운 컴포넌트는 `!키={}`)로 냈다. Paper 의 출력 틀과 글자 단위로 같은지는 Paper jar 로 확인 못 했다(가정). 안 하면: 이 문자열을 파싱하는 플러그인에서만 차이가 난다. 추천: 러너에서 Paper 로 한 번 대조.
- `getDestroyableKeys`·`getPlaceableKeys` 는 직접 지정한 블록만 낸다(태그 `#…` 는 뺌).
