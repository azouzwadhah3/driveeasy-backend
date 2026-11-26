package com.driveeasy.client.controller;

import com.driveeasy.client.dto.CategorieUpdateRequest;
import com.driveeasy.client.dto.ClientRequest;
import com.driveeasy.client.dto.ClientResponse;
import com.driveeasy.client.dto.EligibiliteResponse;
import com.driveeasy.client.exception.BadRequestException;
import com.driveeasy.client.exception.ConflictException;
import com.driveeasy.client.exception.ResourceNotFoundException;
import com.driveeasy.client.model.CategorieClient;
import com.driveeasy.client.model.Client;
import com.driveeasy.client.repository.ClientRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;

/**
 * Contrôleur REST exposant la gestion des clients, leur éligibilité et leur fidélité.
 */
@RestController
@RequestMapping("/clients")
public class ClientController {

    private final ClientRepository repository;
    private final RestClient restClient;

    @Value("${driveeasy.client.age-minimum:21}")
    private int ageMinimum;

    @Value("${driveeasy.client.seuil-fidele:5}")
    private int seuilFidele;

    @Value("${driveeasy.client.seuil-vip:15}")
    private int seuilVip;

    public ClientController(ClientRepository repository, RestClient.Builder restClientBuilder) {
        this.repository = repository;
        this.restClient = restClientBuilder.baseUrl("http://location-service").build();
    }

    @GetMapping
    public List<ClientResponse> getAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String nom,
            @RequestParam(required = false) String cin,
            @RequestParam(required = false) String email) {
        return repository.findAll().stream()
                .filter(c -> {
                    if (q == null || q.isBlank()) return true;
                    String term = q.trim().toLowerCase();
                    return c.getNom().toLowerCase().contains(term)
                            || c.getPrenom().toLowerCase().contains(term)
                            || c.getCin().toLowerCase().contains(term)
                            || c.getEmail().toLowerCase().contains(term);
                })
                .filter(c -> nom == null || nom.isBlank() || c.getNom().toLowerCase().contains(nom.trim().toLowerCase()))
                .filter(c -> cin == null || cin.isBlank() || c.getCin().equalsIgnoreCase(cin.trim()))
                .filter(c -> email == null || email.isBlank() || c.getEmail().equalsIgnoreCase(email.trim()))
                .map(ClientResponse::fromEntity)
                .toList();
    }

    @GetMapping("/{id}")
    public ClientResponse getById(@PathVariable Long id) {
        Client client = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable avec l'id " + id));
        return ClientResponse.fromEntity(client);
    }

    @PostMapping
    public ResponseEntity<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        validateUniqueConstraints(request, null);

        Client client = new Client(
                null,
                request.cin().trim(),
                request.nom().trim(),
                request.prenom().trim(),
                request.dateNaissance(),
                request.email().trim().toLowerCase(),
                request.telephone().trim(),
                request.adresse().trim(),
                request.numeroPermis().trim().toUpperCase(),
                request.dateExpirationPermis(),
                request.categorieClient() != null ? request.categorieClient() : CategorieClient.STANDARD,
                LocalDate.now()
        );

        Client saved = repository.save(client);
        return ResponseEntity.status(HttpStatus.CREATED).body(ClientResponse.fromEntity(saved));
    }

    @PutMapping("/{id}")
    public ClientResponse update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        Client existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable avec l'id " + id));

        validateUniqueConstraints(request, id);

        existing.setCin(request.cin().trim());
        existing.setNom(request.nom().trim());
        existing.setPrenom(request.prenom().trim());
        existing.setDateNaissance(request.dateNaissance());
        existing.setEmail(request.email().trim().toLowerCase());
        existing.setTelephone(request.telephone().trim());
        existing.setAdresse(request.adresse().trim());
        existing.setNumeroPermis(request.numeroPermis().trim().toUpperCase());
        existing.setDateExpirationPermis(request.dateExpirationPermis());
        if (request.categorieClient() != null) {
            existing.setCategorieClient(request.categorieClient());
        }

        return ClientResponse.fromEntity(repository.save(existing));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable avec l'id " + id));

        if (hasActiveLocations(id)) {
            throw new ConflictException("Impossible de supprimer ce client : il possède au moins une location active");
        }
        repository.deleteById(id);
    }

    @GetMapping("/{id}/eligibilite")
    public EligibiliteResponse checkEligibilite(@PathVariable Long id) {
        Client client = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable avec l'id " + id));

        LocalDate today = LocalDate.now();
        int age = Period.between(client.getDateNaissance(), today).getYears();
        boolean ageOk = age >= ageMinimum;
        boolean permisValide = !client.getDateExpirationPermis().isBefore(today);

        boolean eligible = ageOk && permisValide;
        String raison = "Client éligible à la location";
        if (!ageOk && !permisValide) {
            raison = "Âge inférieur à " + ageMinimum + " ans et permis expiré";
        } else if (!ageOk) {
            raison = "Âge minimum requis : " + ageMinimum + " ans (âge actuel : " + age + " ans)";
        } else if (!permisValide) {
            raison = "Permis de conduire expiré depuis le " + client.getDateExpirationPermis();
        }

        return new EligibiliteResponse(
                client.getId(),
                eligible,
                age,
                permisValide,
                client.getCategorieClient(),
                raison
        );
    }

    @PatchMapping("/{id}/categorie")
    public ClientResponse updateCategorie(@PathVariable Long id, @RequestBody CategorieUpdateRequest request) {
        Client client = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable avec l'id " + id));

        if (request.categorieClient() != null) {
            client.setCategorieClient(request.categorieClient());
        } else if (request.nbLocationsTerminees() != null) {
            int count = request.nbLocationsTerminees();
            if (count >= seuilVip) {
                client.setCategorieClient(CategorieClient.VIP);
            } else if (count >= seuilFidele) {
                client.setCategorieClient(CategorieClient.FIDELE);
            } else {
                client.setCategorieClient(CategorieClient.STANDARD);
            }
        } else {
            throw new BadRequestException("Fournir categorieClient ou nbLocationsTerminees");
        }

        return ClientResponse.fromEntity(repository.save(client));
    }

    private void validateUniqueConstraints(ClientRequest request, Long currentId) {
        repository.findByCin(request.cin().trim())
                .ifPresent(found -> {
                    if (currentId == null || !found.getId().equals(currentId)) {
                        throw new ConflictException("Un client avec le CIN " + request.cin() + " existe déjà");
                    }
                });
        repository.findByEmail(request.email().trim())
                .ifPresent(found -> {
                    if (currentId == null || !found.getId().equals(currentId)) {
                        throw new ConflictException("Un client avec l'email " + request.email() + " existe déjà");
                    }
                });
        repository.findByNumeroPermis(request.numeroPermis().trim())
                .ifPresent(found -> {
                    if (currentId == null || !found.getId().equals(currentId)) {
                        throw new ConflictException("Un client avec le numéro de permis " + request.numeroPermis() + " existe déjà");
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private boolean hasActiveLocations(Long clientId) {
        try {
            Map<String, Object> response = restClient.get()
                    .uri("/locations?clientId={id}&size=100", clientId)
                    .retrieve()
                    .body(Map.class);
            if (response == null || !(response.get("content") instanceof List<?> items)) {
                return false;
            }
            return items.stream()
                    .filter(Map.class::isInstance)
                    .map(Map.class::cast)
                    .anyMatch(loc -> {
                        Object statut = loc.get("statut");
                        return "RESERVEE".equals(statut) || "EN_COURS".equals(statut);
                    });
        } catch (Exception ex) {
            return false;
        }
    }
}
