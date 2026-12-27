# 점수판 라이브러리(NMS 상속) — 2026-12-27 1.20.1

BedWars1058 점수판 라이브러리는 `Objective`·`Score`·`PlayerTeam` 을 상속해 객체를 만들고 패킷 생성자에만 넘긴다(서버 점수판에는 안 넣는다).

- 껍데기 세 클래스에 `@NmsInheritable` 을 붙였다(`BodyCopies.PACKET_VALUES` — Paper 몸통이 이미 있어 표시만 모자랐다).
- 패킷 생성자가 없었다: `SetObjective(Objective,int)`·`SetDisplayObjective(int,Objective)`·`SetScore(Method,String,String,int)`·`SetPlayerTeam.create*`(`packet-shim-extras.txt`).
- **함정(Spigot 이름 겹침):** Spigot 서버에서 `b()`(NMS getName)와 플러그인 `getName() { return b(); }` 은 다른 메서드다.
  Mojang 이름으로 바꾸면 하나가 되어 StackOverflowError. 그 클래스 안의 `b()` 호출은 `super.getName()` 으로 보낸다(`SpigotShadowedSupers`).
  다른 클래스에서 `b()` 를 부르면 플러그인 `getName()` 으로 간다(값이 다르게 돌려주는 플러그인이 있으면 여기부터 볼 것).
- 확인: Paper 1.20.1 196 과 나란히 비교 — 사이드바 줄·팀·탭 머리/꼬리가 같다(남은 다름은 움직이는 제목의 찍는 순간).

## TNT 저항(같은 플러그인)

BedWars 는 `BlockBehaviour#explosionResistance` 를 리플렉션으로 바꿔 유리를 TNT 에 안 깨지게 한다. 필드 리다이렉트(`block-core2.spec`,
`port write-final`)로 서버 `BlockInfo` 표를 바꾼다. 서버 전체에 곧바로 적용된다(Paper 와 같음). 다시 켤 때까지 남는다.
