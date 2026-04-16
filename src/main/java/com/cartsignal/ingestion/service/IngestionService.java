package com.cartsignal.ingestion.service;

import com.cartsignal.ingestion.domain.WaitingRoomCart;
import com.cartsignal.ingestion.repository.WaitingRoomCartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngestionService {

    private final WaitingRoomCartRepository waitingRoomCartRepository;

    /**
     * Upsert pattern: refresh an existing waiting-room record or create a new one.
     * Email is only updated when a non-blank value is provided, preserving any
     * previously captured email even if the visitor's next event omits it.
     */
    @Transactional
    public void handleTrackerEvent(String visitorId, String email, Double cartValue, String source) {
        Optional<WaitingRoomCart> existing = waitingRoomCartRepository.findByVisitorId(visitorId);

        if (existing.isPresent()) {
            WaitingRoomCart cart = existing.get();
            if (StringUtils.hasText(email)) {
                cart.setEmail(email);
            }
            cart.setCartValue(cartValue);
            cart.setLastUpdatedAt(LocalDateTime.now());
            waitingRoomCartRepository.save(cart);
            log.debug("Updated WaitingRoomCart for visitorId={}", visitorId);
        } else {
            WaitingRoomCart newCart = WaitingRoomCart.builder()
                    .visitorId(visitorId)
                    .email(email)
                    .cartValue(cartValue)
                    .source(source)
                    .lastUpdatedAt(LocalDateTime.now())
                    .build();
            waitingRoomCartRepository.save(newCart);
            log.debug("Created new WaitingRoomCart for visitorId={}", visitorId);
        }
    }
}
