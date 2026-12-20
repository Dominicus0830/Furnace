# 표지판 앞·뒷면 글과 밀랍 필드 (12-20)

Paper `SignBlockEntity` 의 `frontText`·`backText`(SignText)·`isWaxed` 를 서버 표지판에 이었다(`block-entity.spec`, 손 대상 `NmsSignTexts`).

- 월드의 보기: 서버 표지판의 같은 이름 필드를 그 칸 주인 스레드에서 읽고 쓴다. 서버 `NamedBlockEntityFields` 가 서버 `SignText` 를
  저장 꼴 API NBT(`messages`·`filtered_messages`·`color`·`has_glowing_text`)로 주고받는다. 쓰기는 Paper 필드 대입처럼 값만 바꾼다(갱신 패킷은 Paper 몸통의 markUpdated 가 보낸다).
- 떨어진 표지판: 저장 꼴의 `front_text`·`back_text`·`is_waxed` 를 읽고 쓴다(없으면 새 표지판의 빈 면).
- 같은 객체: 바닐라 SignText 는 불변이고 `setText` 가 `!=` 로 바뀜을 본다. 보기마다 마지막에 주고받은 (저장 꼴, 객체) 짝을 기억해 서버 값이 그대로면 같은 객체를 돌려준다
  — 같은 객체를 다시 넣으면 바닐라처럼 거짓.
- `SignText` 는 ref 줄(Paper 껍데기가 이긴다). 얇은 껍데기로 컴파일하는 시험은 Paper 몸통 메서드를 반사로 부른다.
- Bukkit `BlockState#update(force, applyPhysics=false)` 는 Furnace 에서 지원하지 않는다(늘 이웃 갱신) — 시험은 `update(true)`.

시험: `SignShellTest`(전체 껍데기) — 서버·Bukkit 글이 NMS 에 보이고, NMS 로 쓴 글·색·빛남·밀랍이 Bukkit 에 보이며, 월드 밖 표지판이 자기 내용으로 돈다.
