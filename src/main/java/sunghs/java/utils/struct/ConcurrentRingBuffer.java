package sunghs.java.utils.struct;

import sunghs.java.utils.exception.InvalidBufferCapacityException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.util.Arrays;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 용량이 고정된 스레드 안전 FIFO 버퍼입니다. 버퍼가 가득 차면 새 항목을 거부하고,
 * 비어 있을 때 pop을 호출하면 null을 반환합니다.<br>
 * Fixed-capacity, thread-safe FIFO. A full buffer rejects new entries, and an
 * empty buffer returns null on pop.
 */
public class ConcurrentRingBuffer<T> {

    private final T[] buffer;
    private final ReentrantLock lock = new ReentrantLock();
    private int head;
    private int tail;
    private int size;

    @SuppressWarnings("unchecked")
    public ConcurrentRingBuffer(final int capacity) {
        if (capacity < 1) {
            throw new InvalidBufferCapacityException();
        }

        buffer = (T[]) new Object[capacity];
    }

    public boolean push(final T data) {
        JavaUtilsException.requireNonNull(data, "data");

        lock.lock();

        try {
            if (size == buffer.length) {
                return false;
            }

            buffer[tail] = data;
            tail = (tail + 1) % buffer.length;
            size++;
            return true;
        } finally {
            lock.unlock();
        }
    }

    public T pop() {
        lock.lock();

        try {
            if (size == 0) {
                return null;
            }

            T data = buffer[head];
            buffer[head] = null;
            head = (head + 1) % buffer.length;
            size--;
            return data;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 인덱스를 용량으로 순환시켜 실제 저장 슬롯을 읽습니다.<br>
     * Reads a physical slot, wrapping the index by capacity.
     */
    public T get(int index) {
        lock.lock();

        try {
            return buffer[Math.floorMod(index, buffer.length)];
        } finally {
            lock.unlock();
        }
    }

    public int getCapacity() {
        return buffer.length;
    }

    public int size() {
        lock.lock();

        try {
            return size;
        } finally {
            lock.unlock();
        }
    }

    public boolean clear() {
        lock.lock();

        try {
            Arrays.fill(buffer, null);
            head = 0;
            tail = 0;
            size = 0;
            return true;
        } finally {
            lock.unlock();
        }
    }
}
