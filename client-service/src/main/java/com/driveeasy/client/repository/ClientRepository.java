package com.driveeasy.client.repository;

import com.driveeasy.client.model.CategorieClient;
import com.driveeasy.client.model.Client;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repository en mémoire vive (RAM) pour les clients.
 */
@Repository
public class ClientRepository {

    private final Map<Long, Client> store = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(0);

    @Value("${driveeasy.datasource.seed-enabled:true}")
    private boolean seedEnabled;

    @PostConstruct
    public void initSeedData() {
        if (!seedEnabled) {
            return;
        }
        save(new Client(null, "11223344", "Alikhoud", "Mouhammed", LocalDate.of(1995, 5, 14),
                "mouhammed.alikhoud@email.com", "+216 55 123 456", "12 Avenue Habib Bourguiba, Tunis",
                "PERMIS-TN-9012", LocalDate.of(2028, 10, 15), CategorieClient.STANDARD, LocalDate.of(2025, 1, 10)));
        save(new Client(null, "22334455", "Chaabenn", "Mouhammed Nathir", LocalDate.of(1991, 9, 22),
                "mouhammed.nathirchaabenn@email.com", "+216 98 654 321", "45 Rue de la Liberté, Ariana",
                "PERMIS-TN-4421", LocalDate.of(2029, 3, 20), CategorieClient.FIDELE, LocalDate.of(2024, 3, 5)));
        save(new Client(null, "33445566", "Taycir", "Mouhammed", LocalDate.of(1987, 2, 8),
                "mouhammed.taycir@email.com", "+216 22 778 899", "8 Impasse des Jasmins, La Marsa",
                "PERMIS-TN-7788", LocalDate.of(2030, 12, 31), CategorieClient.VIP, LocalDate.of(2023, 6, 18)));
        save(new Client(null, "44556677", "Ben Romthan", "Karim", LocalDate.of(1998, 11, 30),
                "karim.ben.romthan@email.com", "+216 50 332 110", "19 Rue Ibn Khaldoun, Sousse",
                "PERMIS-TN-3310", LocalDate.of(2024, 6, 1), CategorieClient.STANDARD, LocalDate.of(2025, 2, 1)));
        save(new Client(null, "55667788", "Manaa", "Nacim", LocalDate.of(2007, 4, 12),
                "nacim.manaa@email.com", "+216 53 445 667", "3 Rue de Carthage, Bizerte",
                "PERMIS-TN-1199", LocalDate.of(2029, 8, 10), CategorieClient.STANDARD, LocalDate.of(2026, 1, 15)));
    }

    public List<Client> findAll() {
        List<Client> list = new ArrayList<>(store.values());
        list.sort(Comparator.comparing(Client::getId));
        return list;
    }

    public Optional<Client> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    public Optional<Client> findByCin(String cin) {
        return store.values().stream()
                .filter(c -> c.getCin().equalsIgnoreCase(cin))
                .findFirst();
    }

    public Optional<Client> findByEmail(String email) {
        return store.values().stream()
                .filter(c -> c.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    public Optional<Client> findByNumeroPermis(String numeroPermis) {
        return store.values().stream()
                .filter(c -> c.getNumeroPermis().equalsIgnoreCase(numeroPermis))
                .findFirst();
    }

    public Client save(Client client) {
        if (client.getId() == null) {
            client.setId(idSequence.incrementAndGet());
        }
        store.put(client.getId(), client);
        return client;
    }

    public void deleteById(Long id) {
        store.remove(id);
    }
}
