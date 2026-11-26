# DriveEasy — Backend Microservices

Plateforme de location de véhicules basée sur une architecture microservices **Spring Boot 3.x / Spring Cloud**, avec stockage **100 % en mémoire vive (RAM)**, découverte de services **Eureka**, configuration centralisée **Spring Cloud Config**, passerelle **Spring Cloud Gateway** et traçage distribué **Zipkin**.

## Architecture et Ports

| Service | Rôle | Port |
| --- | --- | --- |
| `service-registry` | Annuaire Eureka Server | `8761` |
| `config-server` | Configuration centralisée (profil `native` / `git`) | `8888` |
| `vehicule-service` | Gestion du parc automobile et disponibilités (RAM) | `8081` |
| `client-service` | Gestion des clients, éligibilité et fidélité (RAM) | `8082` |
| `location-service` | Cycle de vie des locations, tarification, statistiques (RAM) | `8083` |
| `api-gateway` | Point d'entrée unique, routage `lb://`, CORS, filtre global | `8080` |
| `zipkin` | Traçage distribué (Docker `openzipkin/zipkin`) | `9411` |

## Prérequis

- **Java 21** (JDK 21+)
- **Maven 3.9+**
- **Docker** (pour Zipkin)

## Lancement pas à pas

### 1. Démarrer Zipkin (Docker)

```bash
docker compose up -d
```

Interface Zipkin : <http://localhost:9411>

### 2. Compiler l'ensemble du projet

```bash
mvn clean package -DskipTests
```

### 3. Démarrer les services dans l'ordre recommandé

Ouvrir 6 terminaux (ou lancer les JARs générés dans `target/`) :

1. **Service Registry (Eureka)** :
   ```bash
   cd service-registry && mvn spring-boot:run
   ```
   Tableau de bord Eureka : <http://localhost:8761>

2. **Config Server** (attendre que Eureka soit démarré) :
   ```bash
   cd config-server && mvn spring-boot:run
   ```

3. **Microservices métier** (après démarrage de Config Server) :
   ```bash
   cd vehicule-service && mvn spring-boot:run
   cd client-service && mvn spring-boot:run
   cd location-service && mvn spring-boot:run
   ```

4. **API Gateway** :
   ```bash
   cd api-gateway && mvn spring-boot:run
   ```

## Routes exposées via l'API Gateway (`http://localhost:8080`)

- `/api/vehicules/**` → `vehicule-service` (`StripPrefix=1`)
- `/api/clients/**` → `client-service` (`StripPrefix=1`)
- `/api/locations/**` → `location-service` (`StripPrefix=1`)

## Traçage distribué

Pour générer une trace complète dans Zipkin, envoyer `POST /api/locations/simulation` avec un client, un véhicule et une période valides. `location-service` interroge alors `client-service` pour l'éligibilité et `vehicule-service` pour le véhicule. Dans Zipkin (`http://localhost:9411`), rechercher le service `api-gateway` pour voir les spans de ces quatre services dans la même trace.

## Jeux de données préchargés en RAM

- **6 véhicules** (Peugeot 208, VW Golf 8, Hyundai Tucson, Tesla Model 3, Renault Clio 5, Dacia Duster)
- **5 clients** (STANDARD, FIDELE, VIP, dont 1 permis expiré et 1 client < 21 ans pour tester l'éligibilité)
- **4 locations** (2 terminées, 1 en cours, 1 réservée)
