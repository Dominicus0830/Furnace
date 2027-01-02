# 1.21.3 플러그인 100개 비교의 차이 (2027-01-02, 러너 8156f1cad)

## 고친 것 (1.21.1 에도 있던 것)

| 어디서 보였나 | 원인 | 고침 |
|---|---|---|
| 여러 시나리오의 `WrapperAwareSerializer` NPE 경고 | `PaperAdventure` 가 생성자에 `null` 공급자를 넘겼다. Paper 생성자에서 옮겨 온 칸 채우기가 그 공급자를 만져 NPE | `null` 대신 부르면 알리는 공급자 |
| PlugManX `/plugman reload` "Failed to unload" | Paper 서버로 보고 `PaperPluginManagerImpl.instanceManager` 의 `plugins`·`lookupNames`, `LaunchEntryPointHandler` 의 제공자 저장소를 리플렉션으로 만진다 | 같은 이름의 칸·클래스. 목록은 등록소를 보이는 살아 있는 보기, 빼면 내려감(`PluginManager#unload`) |

PlugManX 가 내릴 때 `SafeClassDefiner` 껍데기를 만져 `Unsupported NMS call` 경고 한 줄이 남는다. PlugManX 가 잡고 넘어가며 다시 불러오기는 된다.

## 서버 탓이 아닌 것 (다시 볼 필요 없음)

- coreprotect `-62` 캐기: 두 서버 모두 플러그인이 취소한다(검사 모드). 봇이 캔 자리를 미리 비우는 것과 서버의 정정이 도착하는 순서만 다르다.
- chunkyborder 위치·안내 문구, grimac `PacketOrderO`·`TickTimer`: 다시 돌리면 사라지거나 두 서버가 뒤바뀐다(12-25 결과에서는 `TickTimer` 가 Paper 쪽에 찍혔다).
- oneblock `/ob version` 색: 플러그인이 무작위로 고른다(`ChatColor.values()[rnd]`).
- voicechat `incompatible_version`: 봇이 보내는 버전이 18 이다. Paper 쪽은 UDP 포트가 겹쳐 꺼져 비교가 안 된다.
- imageframe 언어 파일: 바깥 서버가 502 를 줬다.
- orbitalstrike 조합법 오류: 두 서버가 같은 조합법을 거절한다(로그 문구만 다름).
- multiverse·mvinventories·mvportals 의 블록·몹: 새로 만든 월드의 씨앗이 매번 다르다.
- `§#RRGGBB` 대소문자: 보이는 색은 같다(전송 표기만 다름).
