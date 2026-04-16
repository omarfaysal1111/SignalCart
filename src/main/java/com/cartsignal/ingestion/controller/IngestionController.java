package com.cartsignal.ingestion.controller;

import com.cartsignal.ingestion.dto.TrackerEventRequest;
import com.cartsignal.ingestion.service.IngestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/track")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class IngestionController {

    private final IngestionService ingestionService;

    /**
     * Receives cart activity events from storefront tracker scripts.
     * Responds with 200 OK immediately so the tracker does not block page rendering.
     */
    @PostMapping("/abandonment")
    public ResponseEntity<Void> trackAbandonmentEvent(@RequestBody TrackerEventRequest request) {
        log.debug("Received tracker event for visitorId={}", request.getVisitorId());
        ingestionService.handleTrackerEvent(
                request.getVisitorId(),
                request.getEmail(),
                request.getCartValue(),
                request.getSource()
        );
        return ResponseEntity.ok().build();
    }
}
