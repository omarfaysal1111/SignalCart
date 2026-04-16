package com.cartsignal.ingestion.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class TrackerEventRequest {

    private String visitorId;

    /** Optional — may be null if the visitor has not yet provided an email. */
    private String email;

    private Double cartValue;

    private String source;
}
