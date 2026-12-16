# ItemMeta food·tool 컴포넌트 — 확인 없이 정한 것

- Paper 1.21.1 CraftFoodComponent·CraftToolComponent 를 javap 로 읽고 맞췄다(직렬화 키 food/tool, 별칭 Food·FoodEffect·Tool·ToolRule, 검사 문구, 기본값 food 0/0/false/1.6, tool 규칙 없음/1.0/1).
- 저장 모양(`minecraft:food`·`minecraft:tool` SNBT)은 기본값과 같은 칸을 생략한다. 서버가 같은 컴포넌트를 다르게 적으면(칸 순서·생략) 메타 비교가 다를 수 있다 — 서버 쪽 인코더와 대조하지 않았다.
- toString 문구는 Paper 의 FoodProperties 문자열을 못 따라 한다(핸들이 없다).
- JukeboxPlayableComponent·ItemMeta jukebox 3개는 JukeboxSong(레지스트리) 클래스가 없어 아직 안 했다.
