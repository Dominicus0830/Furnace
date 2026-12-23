# 서버 설정값을 바꾸는 메서드 (2026-12-23)

`MinecraftServer` 의 세터는 필드 하나를 바꾸는 한 줄짜리다. 몸통은 Paper 것을 그대로 쓰고, 필드를 서버 값에 이었다.

| 메서드 | 바꾸면 | 파일 |
|---|---|---|
| `setFlightAllowed` | 다음 틱의 날기 검사부터 새 값. `Bukkit.getAllowFlight()` 도 같다 | 그대로. `/reload` 하면 파일 값으로 돌아간다 |
| `setPvpAllowed` | 읽는 값만 바뀐다. 월드의 PVP 는 월드마다 따로다(Paper 와 같음) | 그대로. `/reload` 하면 파일 값으로 돌아간다 |
| `setUsesAuthentication` | 그 뒤에 시작하는 로그인부터 정품 확인을 하거나 하지 않는다 | 그대로 |
| `setPreventProxyConnections` | 그 뒤의 정품 확인부터 접속 주소를 견주거나 견주지 않는다 | 그대로 |
| `initializeKeyPair` | 새 로그인 열쇠. 로그인하는 중이던 사람은 이미 받은 열쇠로 끝낸다 | 없음 |
| `setPort`·`setLocalIp` | 읽는 값만 바뀐다. 듣는 소켓은 그대로다(Paper 와 같음) | 그대로 |
| `setSingleplayerProfile`·`setId` | 값만 든다. 전용 서버에서는 플러그인이 넣기 전까지 null | 없음 |

로그인하는 중에 열쇠가 바뀌는 자리는 바닐라와 다르다. 바닐라는 답이 왔을 때 새 열쇠로 풀어 그 사람을 끊고, Furnace 는 보낸 열쇠로 풀어 들여보낸다.
