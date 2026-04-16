package com.cartsignal.ingestion.repository;

import com.cartsignal.ingestion.domain.AbandonedCart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AbandonedCartRepository extends JpaRepository<AbandonedCart, UUID> {
}
