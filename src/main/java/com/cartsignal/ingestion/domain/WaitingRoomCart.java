package com.cartsignal.ingestion.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "waiting_room_carts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaitingRoomCart {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(unique = true, nullable = false)
    private String visitorId;

    @Column(nullable = true)
    private String email;

    private Double cartValue;

    private String source;

    private LocalDateTime lastUpdatedAt;
}
