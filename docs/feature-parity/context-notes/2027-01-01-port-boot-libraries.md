# 1.20.1 의 첫 기동·끄기·라이브러리 고침을 1.21.1 에 옮김 (2027-01-01)

옮긴 것: PR 1768(ProtocolLib·dynmap 첫 기동), 1769(끌 때 플러그인 마지막 저장), 1770(라이브러리를 첫 시작에 모두 받기),
1774(내려간 청크 읽기), 1775(받기 다시 시도).

1.20.1 과 다른 점:
- 라이브러리 목록은 Paper 1.21.1-133 의 `META-INF/libraries.list` 판과 sha256 이다(`plugin/paper-1.21.1-libraries.txt`).
  1.21.1 에는 j2objc 가 없고 jspecify·maven-resolver-named-locks 가 더 있다.
- 받지 않는 것: spark(본체 없이 API 만 보이면 `SparkProvider.get()` 이 실패한다), reflection-rewriter·neoforged 도구(Paper 가 플러그인을
  다시 잇는 내부 도구), paper-mojangapi(그 클래스는 호환 모듈이 싣는다). bungeecord-chat·Configurate 는 Paper 의 판이 Maven Central 에 없어 가까운 판이다.
