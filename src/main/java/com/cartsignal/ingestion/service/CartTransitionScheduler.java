package com.cartsignal.ingestion.service;

import com.cartsignal.communication.service.EmailRecoveryService;
import com.cartsignal.ingestion.domain.AbandonedCart;
import com.cartsignal.ingestion.domain.WaitingRoomCart;
import com.cartsignal.ingestion.repository.AbandonedCartRepository;
import com.cartsignal.ingestion.repository.WaitingRoomCartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Scheduled job that moves stale {@link WaitingRoomCart} records into the
 * {@link AbandonedCart} table and then triggers a recovery email for each one.
 *
 * <h3>Transaction boundary design</h3>
 * The {@code @Scheduled} entry-point ({@link #run()}) is intentionally
 * <em>not</em> annotated with {@code @Transactional}. The DB work is isolated
 * inside {@link #promoteStaleCartsToAbandoned()}, which commits before this method
 * returns. Email generation then executes <strong>after the commit</strong>, so a
 * failure in the email layer never rolls back a successful DB promotion.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CartTransitionScheduler {

    private final WaitingRoomCartRepository waitingRoomCartRepository;
    private final AbandonedCartRepository   abandonedCartRepository;
    private final EmailRecoveryService      emailRecoveryService;

    // ── Tuning constants ────────────────────────────────────────────────────
    /** How long a cart must be inactive (in seconds) before it is abandoned.
     *  Keep at 10 s for local dev; use 30–60 min in production. */
    private static final long ABANDONMENT_THRESHOLD_SECONDS = 10;

    /** How often the scheduler fires (milliseconds). */
    private static final long SCHEDULER_RATE_MS = 5_000;
    // ────────────────────────────────────────────────────────────────────────

    /**
     * Entry-point called by Spring's task scheduler every
     * {@value #SCHEDULER_RATE_MS} ms. Not transactional — see class Javadoc.
     */
    @Scheduled(fixedRate = SCHEDULER_RATE_MS)
    public void run() {
        List<AbandonedCart> promoted = promoteStaleCartsToAbandoned();

        if (promoted.isEmpty()) {
            return;
        }

        dispatchRecoveryEmails(promoted);
    }

    // ── DB promotion (own transaction) ──────────────────────────────────────

    /**
     * Finds every {@link WaitingRoomCart} inactive beyond the threshold,
     * persists them as {@link AbandonedCart} records, and deletes the originals.
     *
     * @return the newly saved {@link AbandonedCart} list, or an empty list if
     *         nothing was stale
     */
    @Transactional
    protected List<AbandonedCart> promoteStaleCartsToAbandoned() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(ABANDONMENT_THRESHOLD_SECONDS);

        List<WaitingRoomCart> staleCarts =
                waitingRoomCartRepository.findAllByLastUpdatedAtBefore(threshold);

        if (staleCarts.isEmpty()) {
            log.debug("Scheduler tick: no stale carts found.");
            return Collections.emptyList();
        }

        log.info("Scheduler: {} stale cart(s) found — promoting to abandoned_carts.", staleCarts.size());

        LocalDateTime now = LocalDateTime.now();
        List<AbandonedCart> abandonedCarts = staleCarts.stream()
                .map(cart -> AbandonedCart.builder()
                        .visitorId(cart.getVisitorId())
                        .email(cart.getEmail())
                        .cartValue(cart.getCartValue())
                        .source(cart.getSource())
                        .abandonedAt(now)
                        .build())
                .toList();

        abandonedCartRepository.saveAll(abandonedCarts);
        waitingRoomCartRepository.deleteAll(staleCarts);

        log.info("Scheduler: DB promotion committed — {} cart(s) saved to abandoned_carts.", abandonedCarts.size());

        return abandonedCarts;
    }

    // ── Email dispatch (outside transaction) ────────────────────────────────

    /**
     * Sends a recovery email for each promoted cart.
     *
     * <p>Each cart is processed independently: a failure on one cart is logged
     * and skipped rather than aborting the remaining notifications.
     * Carts without an email address are skipped with a warning.
     *
     * @param carts the list returned by {@link #promoteStaleCartsToAbandoned()}
     */
    private void dispatchRecoveryEmails(List<AbandonedCart> carts) {
        int sent = 0, skipped = 0, failed = 0;

        for (AbandonedCart cart : carts) {
            if (cart.getEmail() == null || cart.getEmail().isBlank()) {
                log.warn("Skipping recovery email for visitorId={} — no email address captured.",
                        cart.getVisitorId());
                skipped++;
                continue;
            }

            try {
                emailRecoveryService.processAndLogEmail(cart);
                sent++;
            } catch (Exception ex) {
                log.error("Failed to send recovery email for visitorId={}: {}",
                        cart.getVisitorId(), ex.getMessage(), ex);
                failed++;
            }
        }

        log.info("Email dispatch complete — sent={} skipped={} failed={}", sent, skipped, failed);
    }
}
