package sunghs.java.utils.struct;

import java.util.HashSet;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.InvalidBufferCapacityException;
import sunghs.java.utils.exception.MissingArgumentException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 링 버퍼 용량, FIFO 순서, 여러 스레드의 동시 입력을 확인합니다.<br>
 * Exercises ring capacity, FIFO ordering, and concurrent producers.
 */
class ConcurrentRingBufferTest {

    /**
     * 슬롯 하나인 버퍼가 데이터를 잃지 않고 빈 상태와 가득 찬 상태 사이를 전환합니다.<br>
     * A one-slot buffer transitions between empty and full without losing data.
     */
    @Test
    void distinguishesFullFromEmpty() {
        var buffer = new ConcurrentRingBuffer<Integer>(1);
        assertEquals(1, buffer.getCapacity());
        assertNull(buffer.pop());
        assertTrue(buffer.push(10));
        assertFalse(buffer.push(20));
        assertEquals(10, buffer.pop());
        assertTrue(buffer.push(20));
        assertEquals(20, buffer.pop());
        assertEquals(0, buffer.size());
    }

    /**
     * 슬롯을 재사용해도 FIFO 순서가 유지되며 버퍼를 비울 수 있습니다.<br>
     * A recycled slot preserves FIFO order and the buffer can be cleared.
     */
    @Test
    void wrapsAndClearsSlots() {
        var buffer = new ConcurrentRingBuffer<Integer>(2);
        assertTrue(buffer.push(10));
        assertTrue(buffer.push(20));
        assertEquals(10, buffer.pop());
        assertTrue(buffer.push(30));
        assertEquals(30, buffer.get(2));
        assertEquals(20, buffer.pop());
        assertTrue(buffer.clear());
        assertNull(buffer.pop());
        assertThrows(MissingArgumentException.class, () -> buffer.push(null));
        assertThrows(InvalidBufferCapacityException.class, () -> new ConcurrentRingBuffer<>(0));
    }

    /**
     * 입력과 꺼내기를 동시에 수행해도 삽입된 값은 각각 한 번씩 전달됩니다.<br>
     * Concurrent pushes and pops deliver each accepted value once.
     */
    @Test
    void preservesValuesUnderConcurrentAccess() throws Exception {
        int count = 32;
        var buffer = new ConcurrentRingBuffer<Integer>(count);
        var pool = Executors.newFixedThreadPool(4);
        try {
            var writes = new java.util.ArrayList<Future<Boolean>>();
            for (int index = 0; index < count; index++) {
                int value = index;
                writes.add(pool.submit(() -> buffer.push(value)));
            }
            for (var write : writes) {
                assertTrue(write.get(5, TimeUnit.SECONDS));
            }
            var reads = new java.util.ArrayList<Future<Integer>>();
            for (int index = 0; index < count; index++) {
                reads.add(pool.submit(buffer::pop));
            }
            var seen = new HashSet<Integer>();
            for (var read : reads) {
                int value = read.get(5, TimeUnit.SECONDS);
                assertTrue(value >= 0 && value < count);
                assertTrue(seen.add(value));
            }
            assertNull(buffer.pop());
        } finally {
            pool.shutdownNow();
        }
    }
}
