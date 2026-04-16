package com.cartsignal.ingestion.repository;

import com.cartsignal.ingestion.domain.WaitingRoomCart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WaitingRoomCartRepository extends JpaRepository<WaitingRoomCart, UUID> {

    Optional<WaitingRoomCart> findByVisitorId(String visitorId);

    List<WaitingRoomCart> findAllByLastUpdatedAtBefore(LocalDateTime threshold);
}
