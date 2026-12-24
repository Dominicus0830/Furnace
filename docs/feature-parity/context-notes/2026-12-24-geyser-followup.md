# Geyser 시험 남은 것 둘 (12-24)

## 접속 위치 +0.05
접속할 때 y 에 0.05 를 더했다(저장된 위치가 있어도). 바닐라 `placeNewPlayer` 와 Paper 1.21.1-133 에는 없고, 착지 전에 나가면 접속마다 쌓였다. 뺐다.
네더 문 시험이 기대하던 -59.7 은 이 0.05 가 문 안 상대 위치로 커진 값이었다(바닥이면 -60.0).

## Geyser 압축 끄개 예외
- 원인: Paper 는 Mojang 이름 플러그인의 `Class.forName` 에 든 Spigot 이름도 푼다(1.21.1-133 에서 확인). Geyser 는 `PacketLoginOutSuccess` 를 그렇게 찾는다.
  `SpigotClassAliases` 가 서버 jar 의 이름표로 클래스 이름만 푼다.
- 이름이 풀리면 끄개가 켜져 `compress`·`decompress` 처리기를 떼는데, Furnace 는 압축 알림을 이미 보낸 뒤라 접속이 끊겼다.
  → 플러그인이 넘긴 메모리 채널은 압축하지 않는다.
- 남은 차이: Paper 는 멤버 이름(필드·메서드)도 푼다. Furnace 는 `paper-plugin.yml`·Spigot 이름 jar 만 멤버까지 푼다.
