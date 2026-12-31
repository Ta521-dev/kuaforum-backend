package com.kuaforum.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SalonRepository extends JpaRepository<Salon, Integer> {
    Optional<Salon> findByOwnerId(Integer ownerId);
}