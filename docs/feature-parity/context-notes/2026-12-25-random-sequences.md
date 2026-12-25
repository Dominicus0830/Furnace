# 전리품 난수 순서 저장(random_sequences.dat)

- 바닐라 1.21.1 `RandomSequences` 는 **난수를 뽑았을 때만** dirty 다. 시퀀스 만들기·`/random reset`·`reset *`(시드 규칙 변경 포함)만으로는 저장되지 않아, 저장 뒤 reset 만 하고 끄면 그 reset 은 사라진다. Furnace 도 그대로 둔다.
- 바닐라 1.21.3 은 `DimensionDataStorage.set` 이 새로 만든 저장값을 dirty 로 표시한다. 그래서 **1.21.3 에서는 파일이 없으면 새 월드에도 빈 파일을 쓴다**(`RandomSequences.open` 에서 파일이 없을 때 dirty 를 세워야 함). 저장 모양은 두 판이 같다. 1.21.3 내용은 디컴파일 코드로만 확인했다.
- 1.21.1 `Raids()` 는 처음부터 저장 대상이라 새 월드도 `raids.dat`(DIM-1 포함)·`raids_end.dat` 이 생긴다.
- 대조: 바닐라·Furnace 1.21.1 서버를 같은 시드로 띄워 콘솔에서 `random value`·`random reset`·`loot insert` 를 다시 켜 가며 돌렸고, 나온 값·상자 내용·저장 파일의 상태 값이 모두 같았다. 콘솔에서 상자에 넣는 `loot insert <위치> loot <표>` 를 쓰면 접속자 없이 전리품 난수 순서를 견줄 수 있다.
