package net.minecraft;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Collector;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * 바닐라 {@code net.minecraft.Util} 의 순수 보조 함수들(Mojang 이름 shim, 효과·프로필·속성 묶음). FAWE 의 감시 스레드가 {@link #getMillis} 를 부르고,
 * 여러 플러그인이 목록·난수 보조를 쓴다. 난수를 쓰는 함수({@code shuffle}·{@code getRandom}…)는 바닐라와 같은 순서로 {@link RandomSource} 를 부른다.
 * 실행기(백그라운드·IO·내려받기)와 IDE 멈춤 보조는 바닐라(Paper) 바이트코드대로 둔다. OS 판별·파일 안전 교체·데이터 고치기(DFU) 쪽 함수는 두지 않았다(부르면 없는 멤버).
 */
public class Util {

    public static final int LINEAR_LOOKUP_THRESHOLD = 8;
    public static final long NANOS_PER_MILLI = 1000000L;
    public static final UUID NIL_UUID = new UUID(0L, 0L);

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(Util.class);
    /** 바닐라 BACKGROUND_EXECUTOR("Main", -1): Paper 는 일꾼 수를 {@code Paper.WorkerThreadCount} 로 고른다. 클래스를 처음 건드릴 때 만든다(데몬 스레드). */
    private static final java.util.concurrent.ExecutorService BACKGROUND_EXECUTOR = makeExecutor("Main", -1);
    private static final java.util.concurrent.ExecutorService IO_POOL = makeIoExecutor("IO-Worker-", false);
    private static final java.util.concurrent.ExecutorService DOWNLOAD_POOL = makeIoExecutor("Download-", true);
    /** Paper PROFILE_EXECUTOR: 프로필 조회 일꾼 두 개. 처음 맡길 때 스레드가 생기고, 서버가 꺼질 때 붙잡지 않게 데몬이다(Paper 는 프로세스를 강제로 끝낸다). */
    public static final java.util.concurrent.ExecutorService PROFILE_EXECUTOR = java.util.concurrent.Executors.newFixedThreadPool(2, new java.util.concurrent.ThreadFactory() {
        private final java.util.concurrent.atomic.AtomicInteger count = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public Thread newThread(Runnable run) {
            Thread t = new Thread(run);
            t.setName("Profile Lookup Executor #" + count.getAndIncrement());
            t.setDaemon(true);
            t.setUncaughtExceptionHandler((thread, e) -> LOGGER.error("Uncaught exception in thread {}", thread.getName(), e));
            return t;
        }
    });
    /** 바닐라 thePauser: IDE 에서 멈출 때 쓰는 소비자(기본은 아무것도 안 함). 서버는 IDE 가 아니라 {@link #logAndPauseIfInIde} 가 부르지 않는다. */
    private static Consumer<String> thePauser = s -> {};
    private static final DateTimeFormatter FILENAME_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");

    public Util() {}

    // ---- 시간

    /** 바닐라: 단조 시계의 밀리초({@code getNanos() / 1_000_000}). 시각이 아니라 간격 재기용이다. */
    public static long getMillis() { return getNanos() / NANOS_PER_MILLI; }

    public static long getNanos() { return System.nanoTime(); }

    public static long getEpochMillis() { return java.time.Instant.now().toEpochMilli(); }

    /** {@code 2026-11-23_21.05.00} 꼴(지금 시각, 시스템 시간대). */
    public static String getFilenameFormattedDateTime() { return FILENAME_DATE_TIME_FORMATTER.format(ZonedDateTime.now()); }

    // ---- 이름·오류

    /** 바닐라: {@code type.unregistered_sadface} 또는 {@code type.<이름공간>.<경로, / 를 . 로>}. */
    public static String makeDescriptionId(String type, ResourceLocation id) {
        return id == null ? type + ".unregistered_sadface" : type + "." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    /** 바닐라: 가장 안쪽 원인의 메시지, 없으면 그 예외의 toString. */
    public static String describeError(Throwable t) {
        if (t.getCause() != null) return describeError(t.getCause());
        return t.getMessage() != null ? t.getMessage() : t.toString();
    }

    // ---- 만들기·합치기

    public static <T> T make(Supplier<T> supplier) { return supplier.get(); }

    public static <T> T make(T value, Consumer<? super T> initializer) {
        initializer.accept(value);
        return value;
    }

    public static <T> Optional<T> ifElse(Optional<T> optional, Consumer<T> present, Runnable absent) {
        if (optional.isPresent()) present.accept(optional.get());
        else absent.run();
        return optional;
    }

    public static <T> Predicate<T> allOf(List<? extends Predicate<T>> predicates) {
        List<? extends Predicate<T>> copy = List.copyOf(predicates);
        return switch (copy.size()) {
            case 0 -> t -> true;
            case 1 -> copy.get(0);
            case 2 -> copy.get(0).and(copy.get(1));
            default -> t -> {
                for (Predicate<T> p : copy) if (!p.test(t)) return false;
                return true;
            };
        };
    }

    public static <T> Predicate<T> anyOf(List<? extends Predicate<T>> predicates) {
        List<? extends Predicate<T>> copy = List.copyOf(predicates);
        return switch (copy.size()) {
            case 0 -> t -> false;
            case 1 -> copy.get(0);
            case 2 -> copy.get(0).or(copy.get(1));
            default -> t -> {
                for (Predicate<T> p : copy) if (p.test(t)) return true;
                return false;
            };
        };
    }

    public static <T> List<T> copyAndAdd(List<T> list, T value) { return ImmutableList.<T>builderWithExpectedSize(list.size() + 1).addAll(list).add(value).build(); }

    public static <T> List<T> copyAndAdd(T value, List<T> list) { return ImmutableList.<T>builderWithExpectedSize(list.size() + 1).add(value).addAll(list).build(); }

    /** 같은 키가 있으면 새 값이 이긴다(바닐라 buildKeepingLast). */
    public static <K, V> Map<K, V> copyAndPut(Map<K, V> map, K key, V value) {
        return ImmutableMap.<K, V>builderWithExpectedSize(map.size() + 1).putAll(map).put(key, value).buildKeepingLast();
    }

    public static <T> Collector<T, ?, List<T>> toMutableList() { return java.util.stream.Collectors.toCollection(java.util.ArrayList::new); }

    public static <K, V> Collector<Map.Entry<? extends K, ? extends V>, ?, Map<K, V>> toMap() { return java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue); }

    // ---- 목록 찾기

    public static <T> T lastOf(List<T> list) { return list.get(list.size() - 1); }

    /** 바닐라: 목록이 8개 미만이면 선형 찾기, 아니면 해시 표(없으면 -1). */
    public static <T> ToIntFunction<T> createIndexLookup(List<T> list) {
        int size = list.size();
        if (size < LINEAR_LOOKUP_THRESHOLD) return list::indexOf;
        Object2IntMap<T> map = new Object2IntOpenHashMap<>(size);
        map.defaultReturnValue(-1);
        for (int i = 0; i < size; i++) map.put(list.get(i), i);
        return map;
    }

    /** 같은 객체(==)로 찾는다. 바닐라: 8개 미만이면 선형, 아니면 동일성 해시 표(없으면 -1). */
    public static <T> ToIntFunction<T> createIndexIdentityLookup(List<T> list) {
        int size = list.size();
        if (size < LINEAR_LOOKUP_THRESHOLD) {
            return t -> {
                for (int i = 0; i < size; i++) if (list.get(i) == t) return i;
                return -1;
            };
        }
        Map<T, Integer> map = new IdentityHashMap<>(size);
        for (int i = 0; i < size; i++) map.put(list.get(i), i);
        return t -> map.getOrDefault(t, -1);
    }

    /** 바닐라: 목록에서 value 다음 원소(순환하지 않는다). value 가 null 이거나 없으면 처음 원소로 시작해 마지막을 돌려준다. */
    public static <T> T findNextInIterable(Iterable<T> iterable, T current) {
        var it = iterable.iterator();
        T first = it.next();
        if (current != null) {
            T seen = first;
            while (true) {
                if (seen == current) {
                    if (it.hasNext()) return it.next();
                    break;
                }
                if (it.hasNext()) seen = it.next();
                else break;
            }
        }
        return first;
    }

    /** 대칭인가: width×height 격자(행 우선)가 좌우로 뒤집어도 같은지. */
    public static <T> boolean isSymmetrical(int width, int height, List<T> list) {
        if (width == 1) return true;
        int half = width / 2;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < half; x++) {
                int mirror = width - 1 - x;
                T a = list.get(x + y * width);
                T b = list.get(mirror + y * width);
                if (!a.equals(b)) return false;
            }
        }
        return true;
    }

    /** 코드포인트 offset 만큼 간 UTF-16 위치(서로게이트 쌍을 한 칸으로 센다). 음수 offset 은 뒤로. */
    public static int offsetByCodepoints(String text, int cursor, int offset) {
        int length = text.length();
        if (offset >= 0) {
            for (int i = 0; cursor < length && i < offset; i++) {
                if (Character.isHighSurrogate(text.charAt(cursor++)) && cursor < length && Character.isLowSurrogate(text.charAt(cursor))) cursor++;
            }
        } else {
            for (int i = offset; cursor > 0 && i < 0; i++) {
                cursor--;
                if (Character.isLowSurrogate(text.charAt(cursor)) && cursor > 0 && Character.isHighSurrogate(text.charAt(cursor - 1))) cursor--;
            }
        }
        return cursor;
    }

    // ---- 난수(바닐라와 같은 호출 순서)

    /** 뒤에서부터: {@code for (i = size; i > 1; i--) swap(i - 1, random.nextInt(i))}. */
    public static <T> void shuffle(ObjectArrayList<T> list, RandomSource random) {
        for (int i = list.size(); i > 1; i--) {
            int j = random.nextInt(i);
            list.set(i - 1, list.set(j, list.get(i - 1)));
        }
    }

    public static <T> List<T> shuffledCopy(T[] array, RandomSource random) {
        ObjectArrayList<T> copy = new ObjectArrayList<>(array);
        shuffle(copy, random);
        return copy;
    }

    public static <T> List<T> toShuffledList(Stream<T> stream, RandomSource random) {
        ObjectArrayList<T> list = stream.collect(ObjectArrayList.toList());
        shuffle(list, random);
        return list;
    }

    public static <T> T getRandom(List<T> list, RandomSource random) { return list.get(random.nextInt(list.size())); }

    public static <T> T getRandom(T[] array, RandomSource random) { return array[random.nextInt(array.length)]; }

    public static int getRandom(int[] array, RandomSource random) { return array[random.nextInt(array.length)]; }

    public static <T> Optional<T> getRandomSafe(List<T> list, RandomSource random) { return list.isEmpty() ? Optional.empty() : Optional.of(getRandom(list, random)); }

    // ---- 실행기(바닐라·Paper 바이트코드)

    public static java.util.concurrent.ExecutorService backgroundExecutor() { return BACKGROUND_EXECUTOR; }

    public static java.util.concurrent.ExecutorService ioPool() { return IO_POOL; }

    public static java.util.concurrent.ExecutorService nonCriticalIoPool() { return DOWNLOAD_POOL; }

    /** 바닐라: 백그라운드와 IO 실행기만 끈다(3초 기다린 뒤 shutdownNow). */
    public static void shutdownExecutors() {
        shutdownExecutor(BACKGROUND_EXECUTOR);
        shutdownExecutor(IO_POOL);
    }

    private static void shutdownExecutor(java.util.concurrent.ExecutorService service) {
        service.shutdown();
        boolean done;
        try {
            done = service.awaitTermination(3L, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            done = false;
        }
        if (!done) service.shutdownNow();
    }

    /** Paper makeExecutor: 일꾼 수 = min(8, 코어/2 에서 정한 값), {@code Paper.WorkerThreadCount} 가 덮는다, 0 이하면 호출 스레드에서 바로 돌린다. */
    private static java.util.concurrent.ExecutorService makeExecutor(String name, int priority) {
        int cores = Runtime.getRuntime().availableProcessors() / 2;
        int threads;
        if (cores <= 4) threads = cores <= 2 ? 1 : 2;
        else if (cores <= 8) threads = Math.max(3, cores - 2);
        else threads = cores * 2 / 3;
        threads = Math.min(8, threads);
        threads = Integer.getInteger("Paper.WorkerThreadCount", threads);
        if (threads <= 0) return com.google.common.util.concurrent.MoreExecutors.newDirectExecutorService();
        java.util.concurrent.atomic.AtomicInteger ids = new java.util.concurrent.atomic.AtomicInteger(1);
        return new java.util.concurrent.ThreadPoolExecutor(threads, threads, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
                    // Paper ServerWorkerThread: "Worker-<이름>-<번호>", 우선순위 5+priority, 데몬
                    Thread t = new Thread(r, "Worker-" + name + "-" + ids.getAndIncrement());
                    t.setPriority(5 + priority);
                    t.setDaemon(true);
                    t.setUncaughtExceptionHandler(Util::onThreadException);
                    return t;
                });
    }

    private static java.util.concurrent.ExecutorService makeIoExecutor(String prefix, boolean daemon) {
        java.util.concurrent.atomic.AtomicInteger ids = new java.util.concurrent.atomic.AtomicInteger(1);
        return java.util.concurrent.Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setName(prefix + ids.getAndIncrement());
            t.setDaemon(daemon);
            t.setUncaughtExceptionHandler(Util::onThreadException);
            return t;
        });
    }

    /**
     * 바닐라 onThreadException: 처리 못 한 예외를 "Caught exception in thread …" 로 남긴다. 바닐라는 ReportedException 이면 보고서를 찍고 서버를 끄지만
     * (System.exit(-1)), 호환 계층 일꾼 스레드의 예외로 서버를 끄지는 않는다 — 그 가지만 기록으로 바꿨다.
     */
    public static void onThreadException(Thread thread, Throwable throwable) {
        if (throwable instanceof java.util.concurrent.CompletionException) throwable = throwable.getCause();
        LOGGER.error(String.format(java.util.Locale.ROOT, "Caught exception in thread %s", thread), throwable);
    }

    // ---- IDE 멈춤(서버는 IDE 가 아니다: SharedConstants.IS_RUNNING_IN_IDE 는 늘 거짓; pauseInIde 는 0-other.links 의 줄이 채운다)

    public static void logAndPauseIfInIde(String message) { LOGGER.error(message); }

    public static void logAndPauseIfInIde(String message, Throwable throwable) { LOGGER.error(message, throwable); }

    public static void setPause(Consumer<String> pauser) { thePauser = pauser; }

    private static void timerHackLoop() {
        try {
            while (true) Thread.sleep(2147483647L);
        } catch (InterruptedException e) {
            LOGGER.warn("Timer hack thread interrupted, that really should not happen");
        }
    }

    /** 바닐라 startTimerHackThread: 끝나지 않는 데몬 스레드(윈도 타이머 해상도 때문에 바닐라가 둔다). */
    public static void startTimerHackThread() {
        // 익명 클래스를 쓰지 않는다: Util$1 같은 이름은 Paper 의 안쪽 클래스(껍데기)와 겹친다
        Thread thread = new Thread(Util::timerHackLoop, "Timer hack thread");
        thread.setDaemon(true);
        thread.setUncaughtExceptionHandler(Util::onThreadException);
        thread.start();
    }
}
