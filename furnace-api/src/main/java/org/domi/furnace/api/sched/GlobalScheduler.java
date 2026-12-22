// 특정 region에 속하지 않는 전역 작업 스케줄러
package org.domi.furnace.api.sched;

public interface GlobalScheduler extends TaskScheduler {

    /**
     * 전역 스레드에서: region 빌림 구간을 연다(try-with-resources 로 닫는다). 구간 안에서 region 이 가진 상태(블록·엔티티)를
     * 소유 스레드 전용 동기 API(Block#data·Block#set·World#blockNow·spawnEntityNow·nearbyEntitiesNow·Internals#entityNow 등)로
     * 만지면 ThreadOwnershipException 대신, 그 region 이 지금 도는 틱을 마치기를 기다렸다가 구간이 닫힐 때까지 빌려 온다.
     * 빌린 region 은 그 동안 틱을 쉬고 이 스레드가 그 소유 스레드가 된다. 만지지 않은 region 은 그대로 병렬로 돈다.
     * <p>
     * 옛 "주 스레드 하나가 모든 월드를 만진다" 코드(Bukkit 동기 작업·명령)를 위한 것이다. 새 코드는 region 스케줄러를 쓴다.
     * 겹쳐 열어도 되고 가장 바깥 구간이 닫힐 때 모두 돌려준다. 전역 스레드가 아니면 아무것도 빌리지 않는 빈 구간이다.
     * Paper 의 주 스레드처럼 그 region 의 틱이 길어도 끝날 때까지 기다린다(1초 넘게 기다리면 경고 한 줄). 그 region 스레드가 이 스레드를 기다리는 중이면
     * (전역 결과를 막고 기다림·이 스레드가 쥔 잠금을 기다림·빌려 주기로 못 푸는 고리) 곧바로 포기하고 예전처럼 ThreadOwnershipException. 알아챌 수 없는
     * 고리에 대비한 안전망 한도({@code furnace.primaryBorrowWaitMillis}, 기본 60000)를 넘어도 포기한다. 한 구간에서 못 빌린 region 은 다시 기다리지 않는다.
     * 닫지 않은 손잡이는 그 전역 작업이 끝날 때 경고와 함께 서버가 닫는다(빌린 region 을 돌려준다).
     */
    default RegionAccess openRegionAccess() { return RegionAccess.NONE; }

    /**
     * {@link #openRegionAccess()} 와 같되 빌리러 기다리는 합을 {@code maxWaitMillis} 로 줄인다(서버의 보통 한도보다 길게는 안 된다).
     * 누군가 이 전역 작업의 끝을 기다리고 있어 오래 멈추면 안 될 때 쓴다. 이미 열린 구간 안에서 부르면 바깥 구간의 한도가 그대로다.
     */
    default RegionAccess openRegionAccess(long maxWaitMillis) { return openRegionAccess(); }

    /** {@link #openRegionAccess()} 의 닫는 손잡이. 연 스레드에서 닫는다. */
    @FunctionalInterface
    interface RegionAccess extends AutoCloseable {
        RegionAccess NONE = () -> {};

        @Override
        void close();

        /** 아직 열린 구간인가(닫았거나 서버가 강제로 닫았으면 false). 빈 손잡이는 false. */
        default boolean isOpen() { return false; }
    }
}
