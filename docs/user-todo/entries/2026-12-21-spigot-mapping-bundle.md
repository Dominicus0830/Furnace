# Spigot 이름 대응표를 서버 jar 에 넣음 (2026-12-21, 도미니코 결정 "넣자")

- 넣은 것: PaperMC dev-bundle 의 `mojang+yarn-spigot-reobf.tiny` 를 gzip 한 약 0.8MB 자원. 출처·라이선스 판단은 `docs/policy/licensing.md` 의 "Spigot 이름 대응표 번들" 항. 이름·서술자만 들어 있다.
- 효과: 인터넷·Spigot 사이트(hub.spigotmc.org)가 막힌 서버에서도 nightcore 같은 Spigot 이름 플러그인이 켜진다. 처음 켤 때 받는 기다림도 없다.
- 예비 경로: 번들을 못 풀면 예전처럼 내려받기(`plugins.compat.nms.spigot-mappings=download`).
- 안 하려면: 자원 파일을 지우면 된다(코드는 없으면 자동으로 받기로 넘어간다).
