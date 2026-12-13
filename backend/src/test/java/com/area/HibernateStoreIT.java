package com.area;

import static org.assertj.core.api.Assertions.assertThat;

import com.area.core.entity.AssetPosition;
import com.area.core.entity.Page;
import com.area.core.port.AssetStore;
import com.area.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

class HibernateStoreIT extends IntegrationTest {

    private static final String ALPHA_ZONE = "Z-01";
    private static final String FIRST_ASSET = "AST-00001";
    private static final String SECOND_ASSET = "AST-00002";
    private static final int BARRIER_TIMEOUT_SECONDS = 10;

    @Autowired
    private AssetStore assets;

    @Autowired
    private TransactionTemplate transaction;

    @Test
    void should_return_only_assets_inside_the_zone_when_reading_by_zone() {
        ingest(report("in-1", FIRST_ASSET, "2026-11-02T06:00:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON)
                + "\n" + report("out-1", SECOND_ASSET, "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));

        Page<AssetPosition> inside = assets.findInZone(ALPHA_ZONE, 10);

        assertThat(inside.items()).extracting(AssetPosition::assetId).containsExactly(FIRST_ASSET);
        assertThat(inside.items().get(0).insideZones()).contains(ALPHA_ZONE);
    }

    @Test
    void should_surface_a_deadlock_as_a_retryable_lock_failure_when_two_transactions_lock_in_opposite_order() {
        ingest(report("seed-1", FIRST_ASSET, "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON)
                + "\n" + report("seed-2", SECOND_ASSET, "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));
        CyclicBarrier bothHoldOneLock = new CyclicBarrier(2);
        List<Callable<Throwable>> transactions = new ArrayList<>();
        transactions.add(() -> lockInOrder(FIRST_ASSET, SECOND_ASSET, bothHoldOneLock));
        transactions.add(() -> lockInOrder(SECOND_ASSET, FIRST_ASSET, bothHoldOneLock));

        List<Throwable> failures = inParallel(transactions).stream().filter(failure -> failure != null).toList();

        assertThat(failures).hasSize(1);
        assertThat(failures.get(0)).isInstanceOf(PessimisticLockingFailureException.class);
    }

    private Throwable lockInOrder(String first, String second, CyclicBarrier bothHoldOneLock) {
        try {
            transaction.executeWithoutResult(status -> {
                assets.registerAndLock(List.of(first));
                await(bothHoldOneLock);
                assets.registerAndLock(List.of(second));
            });
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(BARRIER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
