package com.driveeasy.vehicule.repository;

import com.driveeasy.vehicule.model.Boite;
import com.driveeasy.vehicule.model.Carburant;
import com.driveeasy.vehicule.model.CategorieVehicule;
import com.driveeasy.vehicule.model.StatutVehicule;
import com.driveeasy.vehicule.model.Vehicule;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repository en mémoire vive (RAM) pour les véhicules.
 */
@Repository
public class VehiculeRepository {

    private final Map<Long, Vehicule> store = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(0);

    @Value("${driveeasy.datasource.seed-enabled:true}")
    private boolean seedEnabled;

    @PostConstruct
    public void initSeedData() {
        if (!seedEnabled) {
            return;
        }
        save(new Vehicule(null, "198-TUN-4521", "Peugeot", "208", CategorieVehicule.CITADINE, 2023,
                "Blanc Nacré", Carburant.ESSENCE, Boite.MANUELLE, 5, 18500, new BigDecimal("95.00"),
                StatutVehicule.DISPONIBLE, "https://images.unsplash.com/photo-1541899481282-d53bffe3c35d?w=600"));
        save(new Vehicule(null, "215-TUN-7890", "Volkswagen", "Golf 8", CategorieVehicule.BERLINE, 2024,
                "Gris Indium", Carburant.HYBRIDE, Boite.AUTOMATIQUE, 5, 11200, new BigDecimal("145.00"),
                StatutVehicule.DISPONIBLE, "https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=600"));
        save(new Vehicule(null, "221-TUN-3312", "Hyundai", "Tucson", CategorieVehicule.SUV, 2024,
                "Noir Phantom", Carburant.DIESEL, Boite.AUTOMATIQUE, 5, 24300, new BigDecimal("190.00"),
                StatutVehicule.DISPONIBLE, "https://images.unsplash.com/photo-1519641471654-76ce0107ad1b?w=600"));
        save(new Vehicule(null, "230-TUN-9045", "Tesla", "Model 3", CategorieVehicule.BERLINE, 2025,
                "Bleu Outremer", Carburant.ELECTRIQUE, Boite.AUTOMATIQUE, 5, 6400, new BigDecimal("240.00"),
                StatutVehicule.DISPONIBLE, "https://images.unsplash.com/photo-1560958089-b8a1929cea89?w=600"));
        save(new Vehicule(null, "204-TUN-1187", "Renault", "Clio 5", CategorieVehicule.CITADINE, 2022,
                "Rouge Flamme", Carburant.ESSENCE, Boite.MANUELLE, 5, 41200, new BigDecimal("85.00"),
                StatutVehicule.LOUE, "https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=600"));
        save(new Vehicule(null, "212-TUN-6634", "Dacia", "Duster", CategorieVehicule.SUV, 2023,
                "Vert Kaki", Carburant.DIESEL, Boite.MANUELLE, 5, 52000, new BigDecimal("130.00"),
                StatutVehicule.MAINTENANCE, "https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?w=600"));
    }

    public List<Vehicule> findAll() {
        List<Vehicule> list = new ArrayList<>(store.values());
        list.sort(Comparator.comparing(Vehicule::getId));
        return list;
    }

    public Optional<Vehicule> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    public Optional<Vehicule> findByImmatriculation(String immatriculation) {
        return store.values().stream()
                .filter(v -> v.getImmatriculation().equalsIgnoreCase(immatriculation))
                .findFirst();
    }

    public Vehicule save(Vehicule vehicule) {
        if (vehicule.getId() == null) {
            vehicule.setId(idSequence.incrementAndGet());
        }
        store.put(vehicule.getId(), vehicule);
        return vehicule;
    }

    public void deleteById(Long id) {
        store.remove(id);
    }
}
