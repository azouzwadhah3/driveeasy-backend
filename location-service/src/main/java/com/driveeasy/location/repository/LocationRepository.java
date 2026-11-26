package com.driveeasy.location.repository;

import com.driveeasy.location.model.Location;
import com.driveeasy.location.model.StatutLocation;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repository en mémoire vive (RAM) pour les locations.
 */
@Repository
public class LocationRepository {

    private final Map<Long, Location> store = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(0);

    @Value("${driveeasy.datasource.seed-enabled:true}")
    private boolean seedEnabled;

    @PostConstruct
    public void initSeedData() {
        if (!seedEnabled) {
            return;
        }
        LocalDate today = LocalDate.now();
        // Location terminée (client 2 - Amira, véhicule 1 - Peugeot 208)
        save(new Location(null, 2L, 1L, today.minusDays(15), today.minusDays(10), today.minusDays(10),
                17900, 18500, new BigDecimal("95.00"), new BigDecimal("451.25"), BigDecimal.ZERO,
                StatutLocation.TERMINEE, LocalDateTime.now().minusDays(16)));

        // Location terminée avec retard (client 3 - Mehdi VIP, véhicule 3 - Hyundai Tucson)
        save(new Location(null, 3L, 3L, today.minusDays(12), today.minusDays(8), today.minusDays(7),
                23800, 24300, new BigDecimal("190.00"), new BigDecimal("969.00"), new BigDecimal("285.00"),
                StatutLocation.TERMINEE, LocalDateTime.now().minusDays(13)));

        // Location en cours (client 1 - Yassine, véhicule 5 - Renault Clio 5 qui a statut LOUE)
        save(new Location(null, 1L, 5L, today.minusDays(2), today.plusDays(3), null,
                41200, null, new BigDecimal("85.00"), new BigDecimal("425.00"), BigDecimal.ZERO,
                StatutLocation.EN_COURS, LocalDateTime.now().minusDays(3)));

        // Réservation future (client 2 - Amira, véhicule 2 - Golf 8)
        save(new Location(null, 2L, 2L, today.plusDays(5), today.plusDays(9), null,
                11200, null, new BigDecimal("145.00"), new BigDecimal("551.00"), BigDecimal.ZERO,
                StatutLocation.RESERVEE, LocalDateTime.now().minusDays(1)));
    }

    public List<Location> findAll() {
        List<Location> list = new ArrayList<>(store.values());
        list.sort(Comparator.comparing(Location::getId).reversed());
        return list;
    }

    public Optional<Location> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    public Location save(Location location) {
        if (location.getId() == null) {
            location.setId(idSequence.incrementAndGet());
        }
        store.put(location.getId(), location);
        return location;
    }

    public boolean hasOverlappingActiveLocation(Long vehiculeId, LocalDate debut, LocalDate fin, Long excludeId) {
        return store.values().stream()
                .filter(l -> l.getVehiculeId().equals(vehiculeId))
                .filter(l -> excludeId == null || !l.getId().equals(excludeId))
                .filter(l -> l.getStatut() == StatutLocation.RESERVEE || l.getStatut() == StatutLocation.EN_COURS)
                .anyMatch(l -> !l.getDateFinPrevue().isBefore(debut) && !l.getDateDebut().isAfter(fin));
    }
}
