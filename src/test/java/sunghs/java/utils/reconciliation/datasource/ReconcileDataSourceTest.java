package sunghs.java.utils.reconciliation.datasource;

import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.ReconciliationExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 입력 어댑터의 크기, 순회와 리소스 소유권 계약을 검증합니다.<br>
 * Verifies size, iteration, and ownership contracts of the input adapters.
 */
class ReconcileDataSourceTest {

    @Test
    void collectionReportsSizeAndCanOpenIndependentCursors() throws Exception {
        var source = ReconcileDataSource.fromIterable(List.of(7, 8));
        assertEquals(OptionalLong.of(2), source.size());

        try (var first = source.open(); var second = source.open()) {
            assertEquals(7, first.next());
            assertTrue(first.hasNext());
            assertEquals(8, first.next());
            assertFalse(first.hasNext());
            assertEquals(7, second.next());
        }
    }

    @Test
    void iterableDoesNotConsumeRowsWhileReportingUnknownSize() throws Exception {
        AtomicInteger opens = new AtomicInteger();
        ReconcileDataSource<Integer> source = ReconcileDataSource.fromIterable(() -> {
            opens.incrementAndGet();
            return List.of(3).iterator();
        });

        assertTrue(source.size().isEmpty());
        assertEquals(0, opens.get());
        try (var cursor = source.open()) {
            assertEquals(3, cursor.next());
        }
        assertEquals(1, opens.get());
    }

    @Test
    void streamOpensOnceAndClosesOnce() throws Exception {
        AtomicInteger closes = new AtomicInteger();
        var source = ReconcileDataSource.fromStream(Stream.of("record").onClose(closes::incrementAndGet));
        assertTrue(source.size().isEmpty());
        assertEquals(0, closes.get());

        var cursor = source.open();
        try (cursor) {
            assertEquals("record", cursor.next());
            assertEquals("reconciliation.source.already-opened",
                assertThrows(ReconciliationExecutionException.class, source::open).getCode());
            assertEquals(0, closes.get());
        }
        cursor.close();
        assertEquals(1, closes.get());
    }

    @Test
    void failedStreamOpenClosesTheStream() {
        AtomicInteger closes = new AtomicInteger();
        Stream<String> stream = Stream.of("record").onClose(closes::incrementAndGet);
        stream.iterator();
        var source = ReconcileDataSource.fromStream(stream);

        assertThrows(IllegalStateException.class, source::open);
        assertEquals(1, closes.get());
        assertThrows(ReconciliationExecutionException.class, source::open);
    }

    @Test
    void iteratorCloseFailureIsVisibleAndIsNotRetried() throws Exception {
        FailingCloseIterator rows = new FailingCloseIterator();
        var source = ReconcileDataSource.fromIterator(rows);
        var cursor = source.open();

        assertTrue(source.size().isEmpty());
        assertEquals(19, cursor.next());
        assertThrows(IOException.class, cursor::close);
        cursor.close();
        assertEquals(1, rows.closes);
        assertThrows(ReconciliationExecutionException.class, source::open);
    }

    /**
     * 종료할 때 오류를 발생시키는 테스트 반복자입니다.<br>
     * A test iterator that fails when closed.
     */
    private static final class FailingCloseIterator implements Iterator<Integer>, AutoCloseable {
        private final Iterator<Integer> rows = List.of(19).iterator();
        private int closes;

        @Override
        public boolean hasNext() {
            return rows.hasNext();
        }

        @Override
        public Integer next() {
            return rows.next();
        }

        @Override
        public void close() throws IOException {
            closes++;
            throw new IOException("test close failure");
        }
    }
}
