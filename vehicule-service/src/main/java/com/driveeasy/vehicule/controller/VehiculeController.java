package com.driveeasy.vehicule.controller;

import com.driveeasy.vehicule.dto.StatutUpdateRequest;
import com.driveeasy.vehicule.dto.VehiculeRequest;
import com.driveeasy.vehicule.dto.VehiculeResponse;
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
    public List<VehiculeResponse> getAll(
            @RequestParam(required = false) CategorieVehicule categorie,
            @RequestParam(required = false) Carburant carburant,
            @RequestParam(required = false) StatutVehicule statut,
            @RequestParam(required = false) BigDecimal prixMax) {
        return repository.findAll().stream()
                .filter(v -> categorie == null || v.getCategorie() == categorie)
                .filter(v -> carburant == null || v.getCarburant() == carburant)
                .filter(v -> statut == null || v.getStatut() == statut)
                .filter(v -> prixMax == null || v.getPrixJournalier().compareTo(prixMax) <= 0)
                .map(VehiculeResponse::fromEntity)
                .toList();
    }

    @GetMapping("/disponibles")
    public List<VehiculeResponse> getDisponibles(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin) {
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new BadRequestException("La date de fin doit être postérieure ou égale à la date de début");
        }
        return repository.findAll().stream()
                .filter(v -> v.getStatut() == StatutVehicule.DISPONIBLE)
                .map(VehiculeResponse::fromEntity)
                .toList();
    }

    @GetMapping("/{id}")
    public VehiculeResponse getById(@PathVariable Long id) {
        Vehicule vehicule = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));
        return VehiculeResponse.fromEntity(vehicule);
    }

    @PostMapping
    public ResponseEntity<VehiculeResponse> create(@Valid @RequestBody VehiculeRequest request) {
        validateBusinessRules(request, null);

        Vehicule vehicule = new Vehicule(
                null,
                request.immatriculation().trim().toUpperCase(),
                request.marque().trim(),
                request.modele().trim(),
                request.categorie(),
                request.annee(),
                request.couleur().trim(),
                request.carburant(),
                request.boite(),
                request.nbPlaces(),
                request.kilometrage(),
                request.prixJournalier(),
                request.statut() != null ? request.statut() : StatutVehicule.DISPONIBLE,
                request.imageUrl()
        );

        Vehicule saved = repository.save(vehicule);
        return ResponseEntity.status(HttpStatus.CREATED).body(VehiculeResponse.fromEntity(saved));
    }

    @PutMapping("/{id}")
    public VehiculeResponse update(@PathVariable Long id, @Valid @RequestBody VehiculeRequest request) {
        Vehicule existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));

        validateBusinessRules(request, id);

        existing.setImmatriculation(request.immatriculation().trim().toUpperCase());
        existing.setMarque(request.marque().trim());
        existing.setModele(request.modele().trim());
        existing.setCategorie(request.categorie());
        existing.setAnnee(request.annee());
        existing.setCouleur(request.couleur().trim());
        existing.setCarburant(request.carburant());
        existing.setBoite(request.boite());
        existing.setNbPlaces(request.nbPlaces());
        existing.setKilometrage(request.kilometrage());
        existing.setPrixJournalier(request.prixJournalier());
        if (request.statut() != null) {
            existing.setStatut(request.statut());
        }
        existing.setImageUrl(request.imageUrl());

        return VehiculeResponse.fromEntity(repository.save(existing));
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
    public VehiculeResponse updateStatut(@PathVariable Long id, @Valid @RequestBody StatutUpdateRequest request) {
        Vehicule existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Véhicule introuvable avec l'id " + id));

        existing.setStatut(request.statut());
        if (request.kilometrage() != null) {
            if (request.kilometrage() < existing.getKilometrage()) {
                throw new BadRequestException("Le nouveau kilométrage ne peut pas être inférieur au kilométrage actuel");
            }
            existing.setKilometrage(request.kilometrage());
        }
        return VehiculeResponse.fromEntity(repository.save(existing));
    }

    private void validateBusinessRules(VehiculeRequest request, Long currentId) {
        int currentYear = Year.now().getValue();
        if (request.annee() > currentYear) {
            throw new BadRequestException("L'année du véhicule (" + request.annee() + ") ne peut pas dépasser l'année courante (" + currentYear + ")");
        }
        repository.findByImmatriculation(request.immatriculation().trim())
                .ifPresent(found -> {
                    if (currentId == null || !found.getId().equals(currentId)) {
                        throw new ConflictException("Un véhicule avec l'immatriculation " + request.immatriculation() + " existe déjà");
                    }
                });
    }
}
