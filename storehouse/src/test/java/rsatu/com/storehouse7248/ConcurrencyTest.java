package rsatu.com.storehouse7248;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import rsatu.com.storehouse7248.exception.ConflictException;
import rsatu.com.storehouse7248.model.Batch;
import rsatu.com.storehouse7248.model.BatchStatus;
import rsatu.com.storehouse7248.service.StorehouseService;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ConcurrencyTest {

    @Autowired
    private StorehouseService storehouseService;

    @Test
    void concurrentSellsKeepInvariants() throws InterruptedException {
        int initialQuantity = 1000;
        Batch created = storehouseService.addBatch("Велосипед", initialQuantity);
        Long batchId = created.getId();

        int threadCount = 50;
        int operationsPerThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successfulSells = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        for (int i = 0; i < threadCount; i++) {
            pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    for (int j = 0; j < operationsPerThread; j++) {
                        try {
                            storehouseService.sell(batchId, 1);
                            successfulSells.incrementAndGet();
                        } catch (ConflictException e) {
                            conflicts.incrementAndGet();
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS));
        startLatch.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        Batch finalBatch = storehouseService.getBatch(batchId);
        int finalQuantity = finalBatch.getQuantity();

        assertEquals(initialQuantity, successfulSells.get() + finalQuantity);
        assertTrue(finalQuantity >= 0);
        assertEquals(initialQuantity, successfulSells.get());
        assertEquals(threadCount * operationsPerThread - initialQuantity, conflicts.get());
        assertEquals(0, finalQuantity);
        assertEquals(BatchStatus.SOLD_OUT, finalBatch.getStatus());
    }

    @Test
    void concurrentSellAndExpireCheckKeepInvariants() throws InterruptedException {
        int initialQuantity = 100_000;
        Batch created = storehouseService.addBatch("Молоко", initialQuantity, 1L);
        Long batchId = created.getId();

        int sellerThreads = 20;
        int expireThreads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(sellerThreads + expireThreads);
        CountDownLatch readyLatch = new CountDownLatch(sellerThreads + expireThreads);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successfulSells = new AtomicInteger();
        AtomicInteger totalWrittenOff = new AtomicInteger();
        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1300);

        for (int i = 0; i < sellerThreads; i++) {
            pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    while (System.nanoTime() < deadlineNanos) {
                        try {
                            storehouseService.sell(batchId, 1);
                            successfulSells.incrementAndGet();
                        } catch (ConflictException e) {
                            break;
                        }
                        Thread.sleep(10);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        for (int i = 0; i < expireThreads; i++) {
            pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    while (System.nanoTime() < deadlineNanos) {
                        Map<Long, Integer> expired = storehouseService.expireOutdatedWithQuantities();
                        Integer writtenOff = expired.get(batchId);
                        if (writtenOff != null) {
                            totalWrittenOff.addAndGet(writtenOff);
                        }
                        Thread.sleep(10);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS));
        startLatch.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        // Final check in case deadline finished just around 1s mark
        Map<Long, Integer> finalExpired = storehouseService.expireOutdatedWithQuantities();
        Integer finalWrittenOff = finalExpired.get(batchId);
        if (finalWrittenOff != null) {
            totalWrittenOff.addAndGet(finalWrittenOff);
        }

        Batch finalBatch = storehouseService.getBatch(batchId);
        int finalQuantity = finalBatch.getQuantity();

        assertTrue(finalQuantity >= 0);
        assertEquals(BatchStatus.EXPIRED, finalBatch.getStatus());
        assertEquals(0, finalQuantity);
        assertTrue(successfulSells.get() > 0);
        assertTrue(totalWrittenOff.get() > 0);
        assertEquals(initialQuantity, successfulSells.get() + finalQuantity + totalWrittenOff.get());
    }
}
