package sunghs.java.utils.reconciliation.datasource;

import java.util.Collection;
import java.util.Iterator;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import sunghs.java.utils.exception.JavaUtilsException;
import sunghs.java.utils.exception.ReconciliationExecutionException;

/**
 * 비교할 입력을 순회할 커서를 여는 팩터리입니다.<br>
 * Opens a cursor over rows to reconcile.
 *
 * @param <T> 입력 행 타입<br>
 *     input row type
 */
@FunctionalInterface
public interface ReconcileDataSource<T> {

    /**
     * 커서를 열고 종료 책임을 비교 엔진에 넘깁니다.
     * 커서 생성 중 실패할 경우 팩터리가 부분적으로 획득한 리소스를 정리합니다.<br>
     * Opens a cursor and transfers its ownership to the comparison engine.
     * The factory must clean up resources acquired before a failed open.
     *
     * @return 입력 커서<br>
     *     input cursor
     * @throws Exception 입력을 열 수 없는 경우<br>
     *     if the input cannot be opened
     */
    ReconcileCursor<T> open() throws Exception;

    /**
     * 입력을 소비하지 않고 전체 행 수를 반환합니다.<br>
     * Reports the total row count without consuming the input.
     *
     * @return 행 수를 모르면 빈 값<br>
     *     empty when the row count is unknown
     */
    default OptionalLong size() {
        return OptionalLong.empty();
    }

    /**
     * 각 실행에서 새 반복자를 얻습니다. 실행 중에는 입력을 변경하지 않아야 하며
     * 재실행하려면 iterable이 반복자를 다시 제공할 수 있어야 합니다.<br>
     * Obtains an iterator for each run. The input must remain unchanged during a run,
     * and rerunning requires an iterable that can supply a fresh iterator.
     *
     * @param rows 입력 iterable<br>
     *     input iterable
     * @param <T> 입력 행 타입<br>
     *     input row type
     * @return iterable을 여는 데이터 소스<br>
     *     data source that opens the iterable
     */
    static <T> ReconcileDataSource<T> fromIterable(Iterable<? extends T> rows) {
        JavaUtilsException.requireNonNull(rows, "rows");

        if (rows instanceof Collection<?> collection) {
            return new ReconcileDataSource<>() {
                @Override
                public ReconcileCursor<T> open() {
                    return iteratorCursor(rows.iterator());
                }

                @Override
                public OptionalLong size() {
                    return OptionalLong.of(collection.size());
                }
            };
        }

        return () -> iteratorCursor(rows.iterator());
    }

    /**
     * 반복자를 한 번만 소비합니다. 커서를 열면 닫을 수 있는 반복자의 종료 책임을
     * 엔진에 넘깁니다.<br>
     * Consumes an iterator once. Opening the cursor transfers responsibility for
     * closing a closeable iterator to the engine.
     *
     * @param rows 입력 반복자<br>
     *     input iterator
     * @param <T> 입력 행 타입<br>
     *     input row type
     * @return 일회용 데이터 소스<br>
     *     single-use data source
     */
    static <T> ReconcileDataSource<T> fromIterator(Iterator<? extends T> rows) {
        JavaUtilsException.requireNonNull(rows, "rows");

        AtomicBoolean opened = new AtomicBoolean();
        return () -> {
            claim(opened);
            return iteratorCursor(rows);
        };
    }

    /**
     * 스트림을 순차적으로 한 번만 소비합니다. 커서를 열기 전에는 호출자가 스트림을
     * 소유합니다. 커서를 여는 시점부터 엔진이 종료를 책임집니다.<br>
     * Consumes a stream once in sequential order. The caller owns the stream
     * until a cursor is opened, at which point the engine takes ownership.
     *
     * @param rows 입력 스트림<br>
     *     input stream
     * @param <T> 입력 행 타입<br>
     *     input row type
     * @return 일회용 데이터 소스<br>
     *     single-use data source
     */
    static <T> ReconcileDataSource<T> fromStream(Stream<? extends T> rows) {
        JavaUtilsException.requireNonNull(rows, "rows");

        AtomicBoolean opened = new AtomicBoolean();
        return () -> {
            claim(opened);
            try {
                return cursor(rows.sequential().iterator(), rows::close);
            } catch (RuntimeException | Error failure) {
                try {
                    rows.close();
                } catch (RuntimeException | Error closeFailure) {
                    if (failure != closeFailure) {
                        failure.addSuppressed(closeFailure);
                    }
                }
                throw failure;
            }
        };
    }

    private static void claim(AtomicBoolean opened) {
        if (!opened.compareAndSet(false, true)) {
            throw new ReconciliationExecutionException("reconciliation.source.already-opened", null);
        }
    }

    private static <T> ReconcileCursor<T> iteratorCursor(Iterator<? extends T> rows) {
        return cursor(rows, rows instanceof AutoCloseable closeable ? closeable : () -> {});
    }

    private static <T> ReconcileCursor<T> cursor(Iterator<? extends T> rows, AutoCloseable resource) {
        JavaUtilsException.requireNonNull(rows, "iterator");

        return new ReconcileCursor<>() {
            private boolean closed;

            @Override
            public boolean hasNext() {
                return rows.hasNext();
            }

            @Override
            public T next() {
                return rows.next();
            }

            @Override
            public void close() throws Exception {
                if (!closed) {
                    closed = true;
                    resource.close();
                }
            }
        };
    }
}
