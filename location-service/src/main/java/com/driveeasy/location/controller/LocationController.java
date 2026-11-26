package com.driveeasy.location.controller;

import com.driveeasy.location.exception.BadRequestException;
import com.driveeasy.location.exception.ConflictException;
import com.driveeasy.location.exception.ResourceNotFoundException;
import com.driveeasy.location.model.Location;
import com.driveeasy.location.model.StatutLocation;
import com.driveeasy.location.repository.LocationRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Contrôleur REST orchestrant le cycle de vie complet des locations.
 */
@RestController
@RequestMapping("/locations")
public class LocationController {

    private static final Logger log = LoggerFactory.getLogger(LocationController.class);

    private final LocationRepository repository;
    private final RestClient clientServiceClient;
    private final RestClient vehiculeServiceClient;

    @Value("${driveeasy.location.remise-fidele:0.05}")
    private BigDecimal remiseFidele;

    @Value("${driveeasy.location.remise-vip:0.10}")
    private BigDecimal remiseVip;

    @Value("${driveeasy.location.penalite-retard-multiplicateur:1.5}")
    private BigDecimal penaliteMultiplicateur;

    @Value("${driveeasy.location.coefficient-standard:1.0}")
    private BigDecimal coeffStandard;

    @Value("${driveeasy.location.coefficient-fidele:1.0}")
    private BigDecimal coeffFidele;

    @Value("${driveeasy.location.coefficient-vip:1.0}")
    private BigDecimal coeffVip;

    public LocationController(LocationRepository repository, RestClient.Builder restClientBuilder) {
        this.repository = repository;
        this.clientServiceClient = restClientBuilder.baseUrl("http://client-service").build();
        this.vehiculeServiceClient = restClientBuilder.baseUrl("http://vehicule-service").build();
    }

    @GetMapping
    public Map<String, Object> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) StatutLocation statut,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long vehiculeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin) {

        List<Location> filtered = repository.findAll().stream()
                .filter(l -> statut == null || l.getStatut() == statut)
                .filter(l -> clientId == null || l.getClientId().equals(clientId))
                .filter(l -> vehiculeId == null || l.getVehiculeId().equals(vehiculeId))
                .filter(l -> dateDebut == null || !l.getDateFinPrevue().isBefore(dateDebut))
                .filter(l -> dateFin == null || !l.getDateDebut().isAfter(dateFin))
                .toList();

        int totalElements = filtered.size();
        int totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 1;
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", filtered.subList(fromIndex, toIndex));
        result.put("page", page);
        result.put("size", size);
        result.put("totalElements", totalElements);
        result.put("totalPages", totalPages);
        return result;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Long id) {
        Location l = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location introuvable avec l'id " + id));

        Map<String, Object> client = fetchClientSafe(l.getClientId());
        Map<String, Object> vehicule = fetchVehiculeSafe(l.getVehiculeId());

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("id", l.getId());
        detail.put("clientId", l.getClientId());
        detail.put("vehiculeId", l.getVehiculeId());
        detail.put("dateDebut", l.getDateDebut());
        detail.put("dateFinPrevue", l.getDateFinPrevue());
        detail.put("dateRetourEffectif", l.getDateRetourEffectif());
        detail.put("kmDepart", l.getKmDepart());
        detail.put("kmRetour", l.getKmRetour());
        detail.put("prixJournalierApplique", l.getPrixJournalierApplique());
        detail.put("montantTotal", l.getMontantTotal());
        detail.put("penalite", l.getPenalite());
        detail.put("statut", l.getStatut());
        detail.put("dateCreation", l.getDateCreation());
        detail.put("client", client);
        detail.put("vehicule", vehicule);
        return detail;
    }

    @PostMapping("/simulation")
    public Map<String, Object> simulate(@Valid @RequestBody Location request) {
        validateDates(request.getDateDebut(), request.getDateFinPrevue());
        Map<String, Object> eligibilite = fetchEligibilite(request.getClientId());
        Map<String, Object> vehicule = fetchVehiculeOrThrow(request.getVehiculeId());

        boolean eligible = Boolean.TRUE.equals(eligibilite.get("eligible"));
        String raison = String.valueOf(eligibilite.getOrDefault("raison", ""));
        String categorie = String.valueOf(eligibilite.getOrDefault("categorieClient", "STANDARD"));
        BigDecimal prixJournalier = new BigDecimal(String.valueOf(vehicule.get("prixJournalier")));

        return computePricing(request.getDateDebut(), request.getDateFinPrevue(), prixJournalier, categorie, eligible, raison);
    }

    @PostMapping
    public ResponseEntity<Location> create(@Valid @RequestBody Location request) {
        validateDates(request.getDateDebut(), request.getDateFinPrevue());

        Map<String, Object> eligibilite = fetchEligibilite(request.getClientId());
        if (!Boolean.TRUE.equals(eligibilite.get("eligible"))) {
            throw new BadRequestException("Client non éligible : " + eligibilite.get("raison"));
        }

        Map<String, Object> vehicule = fetchVehiculeOrThrow(request.getVehiculeId());
        String statutVehicule = String.valueOf(vehicule.get("statut"));
        if ("MAINTENANCE".equals(statutVehicule) || "LOUE".equals(statutVehicule)) {
            throw new ConflictException("Le véhicule n'est pas disponible (statut actuel : " + statutVehicule + ")");
        }

        if (repository.hasOverlappingActiveLocation(request.getVehiculeId(), request.getDateDebut(), request.getDateFinPrevue(), null)) {
            throw new ConflictException("Le véhicule est déjà réservé ou loué sur cette période");
        }

        String categorie = String.valueOf(eligibilite.getOrDefault("categorieClient", "STANDARD"));
        BigDecimal prixJournalier = new BigDecimal(String.valueOf(vehicule.get("prixJournalier")));
        int kmDepart = ((Number) vehicule.getOrDefault("kilometrage", 0)).intValue();

        Map<String, Object> pricing = computePricing(
                request.getDateDebut(), request.getDateFinPrevue(), prixJournalier, categorie, true, "OK");

        Location location = new Location(
                null,
                request.getClientId(),
                request.getVehiculeId(),
                request.getDateDebut(),
                request.getDateFinPrevue(),
                null,
                kmDepart,
                null,
                prixJournalier,
                (BigDecimal) pricing.get("montantTotal"),
                BigDecimal.ZERO,
                StatutLocation.RESERVEE,
                LocalDateTime.now()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(repository.save(location));
    }

    @PatchMapping("/{id}/depart")
    public Location depart(@PathVariable Long id) {
        Location location = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location introuvable avec l'id " + id));

        if (location.getStatut() != StatutLocation.RESERVEE) {
            throw new ConflictException("Seule une location au statut RESERVEE peut démarrer");
        }

        Map<String, Object> vehicule = fetchVehiculeOrThrow(location.getVehiculeId());
        String statutVehicule = String.valueOf(vehicule.get("statut"));
        if (!"DISPONIBLE".equals(statutVehicule)) {
            throw new ConflictException("Le véhicule doit être DISPONIBLE pour démarrer la location (actuel : " + statutVehicule + ")");
        }

        // Passage du véhicule à LOUE avec compensation en cas d'erreur
        updateVehiculeStatut(location.getVehiculeId(), "LOUE", null);
        try {
            location.setKmDepart(((Number) vehicule.getOrDefault("kilometrage", location.getKmDepart())).intValue());
            location.setStatut(StatutLocation.EN_COURS);
            return repository.save(location);
        } catch (Exception ex) {
            log.error("Erreur lors du démarrage de la location {}, compensation du statut véhicule", id, ex);
            updateVehiculeStatutSafe(location.getVehiculeId(), "DISPONIBLE", null);
            throw ex;
        }
    }

    @PatchMapping("/{id}/retour")
    public Location retour(@PathVariable Long id, @RequestBody Map<String, Object> request) {
        Location location = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location introuvable avec l'id " + id));

        if (location.getStatut() != StatutLocation.EN_COURS) {
            throw new ConflictException("Seule une location EN_COURS peut être retournée");
        }

        Object kmObj = request.get("kmRetour");
        if (kmObj == null) {
            throw new BadRequestException("Le kilométrage de retour est obligatoire");
        }
        int kmRetour = ((Number) kmObj).intValue();
        if (kmRetour < 0) {
            throw new BadRequestException("Le kilométrage ne peut pas être négatif");
        }
        if (kmRetour < location.getKmDepart()) {
            throw new BadRequestException("Le kilométrage de retour (" + kmRetour
                    + ") ne peut pas être inférieur au kilométrage de départ (" + location.getKmDepart() + ")");
        }

        Object dateRetourObj = request.get("dateRetourEffectif");
        LocalDate dateRetour = dateRetourObj != null ? LocalDate.parse(String.valueOf(dateRetourObj)) : LocalDate.now();
        long joursRetard = Math.max(0, ChronoUnit.DAYS.between(location.getDateFinPrevue(), dateRetour));
        BigDecimal penalite = location.getPrixJournalierApplique()
                .multiply(penaliteMultiplicateur)
                .multiply(BigDecimal.valueOf(joursRetard))
                .setScale(2, RoundingMode.HALF_UP);

        // Libération du véhicule avec mise à jour du kilométrage
        updateVehiculeStatut(location.getVehiculeId(), "DISPONIBLE", kmRetour);
        try {
            location.setDateRetourEffectif(dateRetour);
            location.setKmRetour(kmRetour);
            location.setPenalite(penalite);
            location.setMontantTotal(location.getMontantTotal().add(penalite).setScale(2, RoundingMode.HALF_UP));
            location.setStatut(StatutLocation.TERMINEE);
            Location saved = repository.save(location);

            // Mise à jour automatique de la fidélité client
            long nbTerminees = repository.findAll().stream()
                    .filter(l -> l.getClientId().equals(location.getClientId()) && l.getStatut() == StatutLocation.TERMINEE)
                    .count();
            updateClientCategorieSafe(location.getClientId(), (int) nbTerminees);

            return saved;
        } catch (Exception ex) {
            log.error("Erreur lors du retour de la location {}, compensation du statut véhicule", id, ex);
            updateVehiculeStatutSafe(location.getVehiculeId(), "LOUE", null);
            throw ex;
        }
    }

    @PatchMapping("/{id}/annulation")
    public Location annulation(@PathVariable Long id) {
        Location location = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location introuvable avec l'id " + id));

        if (location.getStatut() != StatutLocation.RESERVEE) {
            throw new ConflictException("Seule une réservation au statut RESERVEE peut être annulée");
        }

        location.setStatut(StatutLocation.ANNULEE);
        return repository.save(location);
    }

    @GetMapping("/statistiques")
    public Map<String, Object> getStatistiques() {
        List<Location> all = repository.findAll();

        BigDecimal chiffreAffairesTotal = all.stream()
                .filter(l -> l.getStatut() == StatutLocation.TERMINEE || l.getStatut() == StatutLocation.EN_COURS)
                .map(Location::getMontantTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDate debutMois = LocalDate.now().withDayOfMonth(1);
        BigDecimal chiffreAffairesMois = all.stream()
                .filter(l -> l.getStatut() == StatutLocation.TERMINEE || l.getStatut() == StatutLocation.EN_COURS)
                .filter(l -> !l.getDateDebut().isBefore(debutMois))
                .map(Location::getMontantTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Map<String, Object>> vehicules = fetchAllVehiculesSafe();
        long totalVehicules = vehicules.size();
        long vehiculesLoues = vehicules.stream().filter(v -> "LOUE".equals(v.get("statut"))).count();
        long vehiculesDisponibles = vehicules.stream().filter(v -> "DISPONIBLE".equals(v.get("statut"))).count();
        long vehiculesMaintenance = vehicules.stream().filter(v -> "MAINTENANCE".equals(v.get("statut"))).count();

        double tauxOccupation = totalVehicules > 0
                ? Math.round(((double) vehiculesLoues / totalVehicules) * 10000.0) / 100.0
                : 0.0;

        Map<Long, Long> countByVehicule = all.stream()
                .filter(l -> l.getStatut() != StatutLocation.ANNULEE)
                .collect(Collectors.groupingBy(Location::getVehiculeId, Collectors.counting()));

        List<Map<String, Object>> topVehicules = countByVehicule.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(5)
                .map(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("vehiculeId", entry.getKey());
                    item.put("nbLocations", entry.getValue());
                    vehicules.stream()
                            .filter(v -> entry.getKey().equals(((Number) v.get("id")).longValue()))
                            .findFirst()
                            .ifPresent(v -> item.put("label", v.get("marque") + " " + v.get("modele")));
                    return item;
                })
                .toList();

        Map<String, Long> parStatut = all.stream()
                .collect(Collectors.groupingBy(l -> l.getStatut().name(), Collectors.counting()));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("chiffreAffairesTotal", chiffreAffairesTotal);
        stats.put("chiffreAffairesMois", chiffreAffairesMois);
        stats.put("tauxOccupation", tauxOccupation);
        stats.put("totalVehicules", totalVehicules);
        stats.put("vehiculesDisponibles", vehiculesDisponibles);
        stats.put("vehiculesLoues", vehiculesLoues);
        stats.put("vehiculesMaintenance", vehiculesMaintenance);
        stats.put("totalLocations", all.size());
        stats.put("locationsParStatut", parStatut);
        stats.put("topVehicules", topVehicules);
        return stats;
    }

    private void validateDates(LocalDate dateDebut, LocalDate dateFinPrevue) {
        if (dateFinPrevue.isBefore(dateDebut)) {
            throw new BadRequestException("La date de fin prévue doit être postérieure ou égale à la date de début");
        }
    }

    private Map<String, Object> computePricing(LocalDate debut, LocalDate fin, BigDecimal prixJournalier,
                                               String categorie, boolean eligible, String message) {
        long nbJours = Math.max(1, ChronoUnit.DAYS.between(debut, fin));
        BigDecimal coeff = switch (categorie) {
            case "FIDELE" -> coeffFidele;
            case "VIP" -> coeffVip;
            default -> coeffStandard;
        };
        BigDecimal remise = switch (categorie) {
            case "FIDELE" -> remiseFidele;
            case "VIP" -> remiseVip;
            default -> BigDecimal.ZERO;
        };

        BigDecimal montantBrut = prixJournalier
                .multiply(BigDecimal.valueOf(nbJours))
                .multiply(coeff)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal montantRemise = montantBrut.multiply(remise).setScale(2, RoundingMode.HALF_UP);
        BigDecimal montantTotal = montantBrut.subtract(montantRemise).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nbJours", nbJours);
        result.put("prixJournalier", prixJournalier);
        result.put("categorieClient", categorie);
        result.put("coefficientCategorie", coeff);
        result.put("remisePourcent", remise.multiply(BigDecimal.valueOf(100)));
        result.put("montantBrut", montantBrut);
        result.put("montantRemise", montantRemise);
        result.put("montantTotal", montantTotal);
        result.put("eligible", eligible);
        result.put("message", message);
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchEligibilite(Long clientId) {
        try {
            return clientServiceClient.get()
                    .uri("/clients/{id}/eligibilite", clientId)
                    .retrieve()
                    .body(Map.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Client introuvable avec l'id " + clientId);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchVehiculeOrThrow(Long vehiculeId) {
        try {
            return vehiculeServiceClient.get()
                    .uri("/vehicules/{id}", vehiculeId)
                    .retrieve()
                    .body(Map.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Véhicule introuvable avec l'id " + vehiculeId);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchClientSafe(Long clientId) {
        try {
            return clientServiceClient.get().uri("/clients/{id}", clientId).retrieve().body(Map.class);
        } catch (Exception ex) {
            return Map.of("id", clientId, "indisponible", true);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchVehiculeSafe(Long vehiculeId) {
        try {
            return vehiculeServiceClient.get().uri("/vehicules/{id}", vehiculeId).retrieve().body(Map.class);
        } catch (Exception ex) {
            return Map.of("id", vehiculeId, "indisponible", true);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchAllVehiculesSafe() {
        try {
            List<Map<String, Object>> list = vehiculeServiceClient.get().uri("/vehicules").retrieve().body(List.class);
            return list != null ? list : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void updateVehiculeStatut(Long vehiculeId, String statut, Integer kilometrage) {
        Map<String, Object> body = new HashMap<>();
        body.put("statut", statut);
        if (kilometrage != null) {
            body.put("kilometrage", kilometrage);
        }
        vehiculeServiceClient.patch()
                .uri("/vehicules/{id}/statut", vehiculeId)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private void updateVehiculeStatutSafe(Long vehiculeId, String statut, Integer kilometrage) {
        try {
            updateVehiculeStatut(vehiculeId, statut, kilometrage);
        } catch (Exception ex) {
            log.warn("Impossible de compenser le statut du véhicule {} vers {}", vehiculeId, statut, ex);
        }
    }

    private void updateClientCategorieSafe(Long clientId, int nbLocationsTerminees) {
        try {
            clientServiceClient.patch()
                    .uri("/clients/{id}/categorie", clientId)
                    .body(Map.of("nbLocationsTerminees", nbLocationsTerminees))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Impossible de mettre à jour la catégorie du client {}", clientId, ex);
        }
    }
}
