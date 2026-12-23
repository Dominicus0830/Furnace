# 투사체: 바닐라·Paper 1.21.1 실서버 대조

- 클라우드에서도 Paper jar(fill-data.papermc.io)를 받아 `-Dpaperclip.patchonly=true` 로 돌리면 바닐라 서버 jar 까지 `cache/` 에 생긴다. 둘 다 stdin 명령으로 몰 수 있고, 시험 플러그인은 `libraries/` 를 클래스패스로 컴파일한다.
- 바닐라 `Fireball.hurt` 는 거짓 — 화살은 불덩이에 튕겨 남는다(눈덩이는 사라진다).
- Paper 발사기 `launchProjectile` 은 삼지창·AbstractArrow·Fireball·LargeFireball·WitherSkull·DragonFireball·BreezeWindCharge 를 거절한다.
- Paper 삼지창은 `getDamage()` 8.0 이고 그 값으로 친다(바닐라는 상수 8).
- 취소한 발사도 돌려받은 객체는 지워진 상태로 계속 읽고 쓸 수 있고, 스폰 이벤트 도중 `isDead()` 는 거짓이다.
- 플레이어·좀비·발사기에서 종류별 위치·속도·이벤트 순서를 견준 결과, 무작위 흩어짐 말고는 같다.
