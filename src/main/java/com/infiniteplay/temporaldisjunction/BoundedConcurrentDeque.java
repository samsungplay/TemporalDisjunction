package com.infiniteplay.temporaldisjunction;

import java.util.Deque;
import java.util.Iterator;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;

public class BoundedConcurrentDeque<T>{
    private final ConcurrentLinkedDeque<T> deque = new ConcurrentLinkedDeque<>();
    private final AtomicInteger size = new AtomicInteger(0);
    private final int maxSize;

    public BoundedConcurrentDeque(int maxSize) {
        this.maxSize = maxSize;
    }

    public void addFirst(T value) {
        deque.addFirst(value);
        if (size.incrementAndGet() > maxSize) {
            T removed = deque.pollLast();
            if (removed != null) size.decrementAndGet(); // maintain count
        }
    }

    public void addLast(T value) {
        deque.addLast(value);
        if (size.incrementAndGet() > maxSize) {
            T removed = deque.pollFirst();
            if (removed != null) size.decrementAndGet();
        }
    }

    public T pollFirst() {
        T val = deque.pollFirst();
        if (val != null) size.decrementAndGet();
        return val;
    }

    public T pollLast() {
        T val = deque.pollLast();
        if (val != null) size.decrementAndGet();
        return val;
    }

    public Deque<T> getDeque() {
        return deque;
    }


    public int size() {
        return size.get(); // O(1) size
    }
}
