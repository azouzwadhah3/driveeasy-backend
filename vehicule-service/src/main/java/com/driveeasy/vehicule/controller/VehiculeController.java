package com.driveeasy.vehicule.controller;

import com.driveeasy.vehicule.exception.BadRequestException;
import com.driveeasy.vehicule.exception.ConflictException;
import com.driveeasy.vehicule.exception.ResourceNotFoundException;
import com.driveeasy.vehicule.model.Carburant;
import com.driveeasy.vehicule.model.CategorieVehicule;
import com.driveeasy.vehicule.model.StatutVehicule;
import com.driveeasy.vehicule.model.Vehicule;
import com.driveeasy.vehicule.repository.VehiculeRepository;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Map;

/**
 * Contrôleur REST exposant les opérations CRUD et métier sur les véhicules.
 */
@RestController
@RequestMapping("/vehicules")
public class VehiculeController {

    private final VehiculeRepository repository;

    public VehiculeController(VehiculeRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Vehicule> getAll(
            @RequestParam(required = false) CategorieVehicule categorie,
            @RequestParam(required = false) Carburant carburant,
            @RequestParam(required = false) StatutVehicule statut,
            @RequestParam(required = false) BigDecimal prixMax) {
        return repository.findAll().stream()
                .filter(v -> categorie == null || v.getCategorie() == categorie)
                .filter(v -> carburant == null || v.getCarburant() == carburant)
                .filter(v -> statut == null || v.getStatut() == statut)
                .filter(v -> prixMax == null || v.getPrixJournalier().compareTo(prixMax) <= 0)
                .toList();
    }

    @GetMapping("/disponibles")
    public List<Vehicule> getDisponibles(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin) {
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new BadRequestException("La date de fin doit être postérieure ou égale à la date de début");
        }
        return repository.findAll().stream()
                .filter(v -> v.getStatut() == StatutVehicule.DISPONIBLE)
                .toList();
    }

    @GetMapping("/{id}")
    public Vehicule getById(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));
    }

    @PostMapping
    public ResponseEntity<Vehicule> create(@Valid @RequestBody Vehicule request) {
        validateBusinessRules(request, null);

        Vehicule vehicule = new Vehicule(
                null,
                request.getImmatriculation().trim().toUpperCase(),
                request.getMarque().trim(),
                request.getModele().trim(),
                request.getCategorie(),
                request.getAnnee(),
                request.getCouleur().trim(),
                request.getCarburant(),
                request.getBoite(),
                request.getNbPlaces(),
                request.getKilometrage(),
                request.getPrixJournalier(),
                request.getStatut() != null ? request.getStatut() : StatutVehicule.DISPONIBLE,
                request.getImageUrl()
        );

        Vehicule saved = repository.save(vehicule);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public Vehicule update(@PathVariable Long id, @Valid @RequestBody Vehicule request) {
        Vehicule existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));

        validateBusinessRules(request, id);

        existing.setImmatriculation(request.getImmatriculation().trim().toUpperCase());
        existing.setMarque(request.getMarque().trim());
        existing.setModele(request.getModele().trim());
        existing.setCategorie(request.getCategorie());
        existing.setAnnee(request.getAnnee());
        existing.setCouleur(request.getCouleur().trim());
        existing.setCarburant(request.getCarburant());
        existing.setBoite(request.getBoite());
        existing.setNbPlaces(request.getNbPlaces());
        existing.setKilometrage(request.getKilometrage());
        existing.setPrixJournalier(request.getPrixJournalier());
        if (request.getStatut() != null) {
            existing.setStatut(request.getStatut());
        }
        existing.setImageUrl(request.getImageUrl());

        return repository.save(existing);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        Vehicule existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));

        if (existing.getStatut() == StatutVehicule.LOUE) {
            throw new ConflictException("Impossible de supprimer un véhicule actuellement loué");
        }
        repository.deleteById(id);
    }

    @PatchMapping("/{id}/statut")
    public Vehicule updateStatut(@PathVariable Long id, @RequestBody Map<String, Object> request) {
        Vehicule existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));

        Object statutObj = request.get("statut");
        if (statutObj == null) {
            throw new BadRequestException("Le statut est obligatoire");
        }
        try {
            existing.setStatut(StatutVehicule.valueOf(String.valueOf(statutObj)));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Statut invalide : " + statutObj);
        }

        if (request.get("kilometrage") != null) {
            int nouveauKm = ((Number) request.get("kilometrage")).intValue();
            if (nouveauKm < existing.getKilometrage()) {
                throw new BadRequestException("Le nouveau kilométrage ne peut pas être inférieur au kilométrage actuel");
            }
            existing.setKilometrage(nouveauKm);
        }
        return repository.save(existing);
    }

    private void validateBusinessRules(Vehicule request, Long currentId) {
        int currentYear = Year.now().getValue();
        if (request.getAnnee() > currentYear) {
            throw new BadRequestException("L'année du véhicule (" + request.getAnnee() + ") ne peut pas dépasser l'année courante (" + currentYear + ")");
        }
        repository.findByImmatriculation(request.getImmatriculation().trim())
                .ifPresent(found -> {
                    if (currentId == null || !found.getId().equals(currentId)) {
                        throw new ConflictException("Un véhicule avec l'immatriculation " + request.getImmatriculation() + " existe déjà");
                    }
                });
    }
}
