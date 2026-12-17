# ref 틀 인스턴스 필드 (2026-12-17)

- 계기: 손 Craft 코드(CraftMerchantRecipe 등)가 Paper 처럼 `MerchantOffer` 공개 필드(uses·maxUses·xp…)를 바로 읽고 쓴다. ref 줄은 생성자는 12-05 부터 받았지만 인스턴스 필드는 잠금(`ShimLock`)이 거절했다.
- 바꾼 것: 잠금 거절을 지우고, 틀은 인스턴스 필드를 Paper 접근 그대로(final 유지 + 초기화 블록 기본값) 낸다. 값이 있는지는 전체 껍데기 빌드의 `ShellRefChecks` 검사 2 가 본다 —
  선언 클래스가 전체 껍데기, Paper 생성자 전부 몸통 복사로 살아 있음, 호환 클래스가 상속하지 않음, 리다이렉트·`@bound` 없음(몸통 복사의 Paper 필드 읽기 규칙과 같다).
- 함정: 껍데기 인스턴스 필드는 몸통 복사 뒤에도 `@NmsShellMember` 표지가 남는다(조각이 넣는 정적 필드만 표지를 뗀다). 그래서 검사 2 는 필드 표지 대신 생성자 표지로 본다.
- 시험: `ShellRefTest.instanceFieldsAreUsableOnceThePaperConstructorsAreCopied`·`instanceFieldsOfClassesHandShimsExtendStopTheBuild`, `ShimLockTest`.
