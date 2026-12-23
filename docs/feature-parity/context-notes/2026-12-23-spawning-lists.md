# 자연 스폰 셈·청크 목록을 이으며 알게 된 것 (2026-12-23)

- `synchronized` 안에서 region 을 빌리지 않는다. 다른 region 스레드가 같은 잠금을 기다리는 채로 제 region 을 쥐고 있으면 서로 멈춘다. 먼저 빌리고, 잠금은 `tryLock` 으로만 잡는다.
- Paper 의 짝(`ChunkAndHolder`)은 목록에서 같은 객체인지로 찾는다. 자리(`ChunkHolder`)는 부를 때마다 만드는 보기라, 짝을 청크에 하나만 두어야 "들어 있는가"가 맞는다.
- Paper 는 자연 스폰·청크 생성으로 나온 몹만 센다(`count-all-mobs-for-spawning` 기본 거짓). 시험에서 몹을 만들 때 이유를 NATURAL 로 주지 않으면 0 으로 센다.
