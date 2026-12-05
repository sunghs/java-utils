package sunghs.java.utils.reconciliation;

import java.lang.management.ManagementFactory;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

/**
 * 정렬된 생성형 입력으로 실행 시간, 힙 샘플, GC를 측정하는 독립 실행 도구입니다.<br>
 * Measures runtime, sampled heap, and GC with generated sorted inputs.
 */
public final class ReconcileBenchmark {

    private ReconcileBenchmark() {
    }

    public record Row(int id, Object value) {
    }

    private static Iterable<Row> rows(int start, int count, int mismatchEvery, int depth) {
        return () -> IntStream.range(start, Math.addExact(start, count))
            .mapToObj(id -> {
                Object value = mismatchEvery > 0 && id % mismatchEvery == 0 ? -1 : id;
                for (int i = 0; i < depth; i++) {
                    value = java.util.Map.of("value", value);
                }
                return new Row(id, value);
            })
            .iterator();
    }

    public static void main(String[] args) throws InterruptedException {
        int sourceSize = Integer.parseInt(args[0]);
        int targetSize = Integer.parseInt(args[1]);
        ReconcileStrategy strategy = ReconcileStrategy.valueOf(args[2]);
        ResultMode mode = ResultMode.valueOf(args[3]);
        boolean functions = Boolean.parseBoolean(args[4]);
        int mismatchEvery = Integer.parseInt(args[5]);
        int depth = Integer.parseInt(args[6]);
        int repetitions = Integer.parseInt(args[7]);

        for (int iteration = 0; iteration <= repetitions; iteration++) {
            // 첫 실행은 워밍업에만 사용합니다.
            // Use the first run as a warmup.
            run(iteration, sourceSize, targetSize, strategy, mode, functions, mismatchEvery, depth);
        }
    }

    private static void run(int iteration, int sourceSize, int targetSize, ReconcileStrategy strategy,
                            ResultMode mode, boolean functions, int mismatchEvery, int depth)
            throws InterruptedException {
        var builder = Reconciler.builder(rows(0, sourceSize, 0, depth),
                rows(0, targetSize, mismatchEvery, depth))
            .strategy(strategy)
            .resultMode(mode);

        if (functions) {
            builder.key(Row::id, Row::id).fieldMapping("value", Row::value, Row::value);
        } else {
            builder.key("id").include("value");
        }

        var memory = ManagementFactory.getMemoryMXBean();
        long baseline = memory.getHeapMemoryUsage().getUsed();
        AtomicLong peak = new AtomicLong(baseline);
        Thread sampler = Thread.ofPlatform().unstarted(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                peak.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max);
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });

        long gcCount = gcTotal(false);
        long gcMillis = gcTotal(true);
        sampler.start();
        long start = System.nanoTime();
        long elapsed;
        try {
            var result = builder.compare();
            elapsed = System.nanoTime() - start;
            if (!result.getSummary().complete()) {
                throw new IllegalStateException("Benchmark input did not complete");
            }
        } finally {
            peak.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max);
            sampler.interrupt();
            sampler.join();
        }

        if (iteration > 0) {
            double seconds = elapsed / 1e9;
            System.out.printf(Locale.ROOT, "%d,%d,%s,%s,%s,%d,%d,%d,%.3f,%.0f,%.2f,%.2f,%d,%d%n",
                sourceSize, targetSize, strategy, mode, functions, mismatchEvery, depth, iteration,
                seconds * 1000, ((long) sourceSize + targetSize) / seconds, baseline / 1048576.0,
                peak.get() / 1048576.0, gcTotal(false) - gcCount, gcTotal(true) - gcMillis);
        }
    }

    private static long gcTotal(boolean time) {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
            .mapToLong(bean -> Math.max(0, time ? bean.getCollectionTime() : bean.getCollectionCount()))
            .sum();
    }
}
