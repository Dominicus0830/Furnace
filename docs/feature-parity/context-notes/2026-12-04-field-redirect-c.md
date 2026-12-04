# 인스턴스 필드 리다이렉트 1단계 — PR C (2026-12-04)

설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 4장. 형식: `furnace-compat-paper/src/shimspec/README.md` "인스턴스 필드 리다이렉트".

- 명세 `이름 => C.m 읽기검사 [write]`. 읽기검사는 `pure|read=any|read=snapshot|read=owner|port`(반드시), `write` 는 그 뒤. `port` 는 필드 줄 전용 — 이식 다리 P2 가 쓴다(대상 스텁이 서버 쪽에서 검사, 접근자에 검사 없음). 이 PR 에는 실제 줄이 없다(줄은 영역 2 의 PR E, 메뉴는 이식 다리 P2).
- 색인 `META-INF/furnace/field-redirects.tsv` 는 접근자 **클래스 이름까지** 싣는다(시험이 대역 접근자를 쓸 수 있고, 나중에 영역별 접근자로 나눠도 연결기는 그대로).
- 연결기: (이름, 서술자)가 색인에 있을 때만 해석한다 — 다른 필드 명령은 해시 조회 한 번. 해석은 JVMS 5.4.3.2 순서, 각 클래스에서 **색인 먼저**(shim 은 그 필드를 선언하지 않는다). 플러그인 클래스는 jar 머리(`NmsClassTransformer.JarHeads`, 필요할 때 jar 를 열어 읽고 기억), 나머지는 호환 로더. 둘 다 못 읽는 클래스를 지나면 덫(조용히 두지 않음 — 검토 3).
- 함정: 자기 하위 클래스를 소유로 쓰는 클래스(`((MyNpc) e).hurtTime = 1`)는 상수 풀에 `net/minecraft/` 가 없을 수 있다 → 변환기 첫 거름에 리다이렉트 이름을 더했다.
- 함정: 시작 보고서는 필드 읽기·쓰기를 한 심볼로 셌다. 읽기 전용 리다이렉트에 쓰기는 덫이므로 **리다이렉트 이름일 때만** 쓰기를 따로 센다(다른 필드의 개수는 그대로 — `NmsLinkerTest` 의 보고 개수 시험).
- 접근자 null 검사: JVM 의 GETFIELD/PUTFIELD 처럼 NullPointerException(소유 규칙 `NmsEntityOwner` 는 null 이면 IllegalArgumentException 이라 검사 앞에 둔다). 빌드 시험의 "첫 호출" 은 `NullPointerException.<init>` 을 건너 본다.
- 가정(이전부터): Spigot 이름 jar 에서 플러그인 하위 클래스가 물려받은 필드를 쓰면(`this.aK`) `SpigotRemapper` 가 소유가 플러그인 클래스라 이름을 바꾸지 않는다 — 리다이렉트도 닿지 않는다. 필드뿐 아니라 메서드도 같은 한계.
- 비용(`FieldRedirectBench`, 같은 기계, 주인 region 스레드): 바로 읽기 0.69ns, 검사 없는 접근자 0.36ns(정적 호출·null 검사가 다 인라인), `read=owner` 접근자 4.35ns. 차이는 전부 `NmsEntityOwner.check`(이미 모든 read=owner 생성 몸통이 내는 값). PrintInlining: check·`furnaceHandleOrNull`·`isOwnedByCurrentThread`·`RegionBorrow.claimEntity` 까지 inline(hot), 형식 표본은 단형(CraftPig·MobHandle). 여러 엔티티 종류가 섞이면 `furnaceHandle` 자리가 다형이 될 수 있다(가정 — 실측 없음).
