# furnace-datafix

옛 판으로 저장된 월드·플레이어 데이터를 읽을 때 올리는 변환기.

- `src/vendor/java`: [PaperMC/DataConverter](https://github.com/PaperMC/DataConverter)(GPL-3.0)를 가져와 고친 것. **손으로 고치지 않는다.**
  `tools/datafix/vendor.sh <DataConverter 클론>` 이 `tools/datafix/UPSTREAM` 의 커밋을 복사하고 이름을 바꾼 뒤 `dataconverter.patch` 를 붙인다.
  고칠 것이 있으면 vendor 파일을 고친 다음 `tools/datafix/vendor.sh --repatch <클론>` 으로 patch 를 다시 만든다.
- `src/main/java`: 우리 NBT 에 잇는 다리(`types/nbt`), 바닐라·Mojang 라이브러리 이름의 대역(`shim`), 서버가 부르는 `DataConverterImpl`.

서버(`furnace-server`)는 이 모듈을 컴파일 때 보지 않는다. jar 째로 서버 jar 의 `META-INF/furnace/datafix/` 에 실리고,
옛 데이터를 처음 만났을 때만 꺼내 올린다(`server/datafix/DataUpgradeLoader`).

## 다음 판으로 올릴 때
1. `UPSTREAM` 을 그 마크 판을 다루는 DataConverter 커밋으로 바꿔 `vendor.sh` 를 돈다.
2. `OlderDataVersionException.MIN_READABLE` 을 그 판 바닐라의 마지막 픽서 스키마로 바꾼다(그 아래만 올린다).
3. `DataUpgradeTest` 와 바닐라 대조(`tools/datafix/compare/run.py <전 판> <새 판> --work <빈 폴더>`, 앞 판의 `sample-commands-<판>.txt` 필요)를 돈다.
