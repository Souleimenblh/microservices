# Service API Gateway (AWD Platform)

Microservice **API Gateway** basé sur **Spring Cloud Gateway (WebFlux / Netty)**, **Netflix Eureka Discovery Client**, **Spring Cloud LoadBalancer**, et **Springdoc OpenAPI**.

---

## 1. Objectif du service

Le microservice `gateway` constitue le point d’entrée unique (Reverse Proxy & Edge Service) de la plateforme de recrutement AWD. Ses responsabilités principales sont :
1. **Routage centralisé** : Aiguillage des requêtes entrantes vers les microservices cibles (`candidat` et `job`).
2. **Réécriture d'URL (`RewritePath` et `SetPath`)** : Masquage des chemins internes des microservices (ex. `/candidat/**` vers `/api/candidates/**` et `/jobs/**` vers `/api/jobs/**`).
3. **Équilibrage de charge (Load Balancing)** : Répartition dynamique des requêtes entre les instances enregistrées auprès d'Eureka (`lb://candidat`, `lb://job`).
4. **Agrégation de documentation (Swagger/OpenAPI)** : Regroupement des spécifications OpenAPI de tous les microservices sur un portail unique `/swagger-ui.html`.
5. **Résilience (Circuit Breaker)** : Isolation des pannes via Resilience4j pour le service candidat (mode dégradé / fallback).

---

## 2. Architecture globale

```mermaid
flowchart TD
    Client["Client / Frontend / Postman"]
    
    subgraph Edge ["Zone Edge (Port 8085)"]
        Gateway["Spring Cloud Gateway\n(gateway - 8085)"]
    end
    
    subgraph Registry ["Service Discovery (Port 8761)"]
        Eureka["Eureka Server\n(Eureka-server)"]
    end
    
    subgraph Microservices ["Microservices Métier"]
        Candidat1["Candidat Instance 1\n(candidature - 8081)"]
        Candidat2["Candidat Instance 2\n(candidature - 8091)"]
        JobService["Job Service\n(job - 8082)"]
    end
    
    subgraph Storage ["Base de Données"]
        MySQL[("MySQL Database\n(3306)")]
    end

    Client -->|Requêtes HTTP /candidat, /jobs, /swagger-ui.html| Gateway
    Gateway -.->|Discovery & Heartbeat| Eureka
    Candidat1 -.->|Enregistrement CANDIDAT| Eureka
    Candidat2 -.->|Enregistrement CANDIDAT| Eureka
    JobService -.->|Enregistrement JOB| Eureka
    
    Gateway -->|lb://candidat (Random LB)| Candidat1
    Gateway -->|lb://candidat (Random LB)| Candidat2
    Gateway -->|lb://job (Round Robin LB)| JobService
    
    Candidat1 --> MySQL
    Candidat2 --> MySQL
    JobService --> MySQL
```

---

## 3. Ordre de démarrage recommandé

Pour que l'ensemble du système fonctionne de manière optimale, démarrer les composants dans l'ordre suivant :
1. **MySQL Server** (port `3306`) : S'assurer que les bases `candidat` et `job` existent.
2. **Eureka Server** (`microservices/Eureka-server/Eureka-server/`, port `8761`).
3. **Microservices métiers** :
   - `candidature` (instance principale, port `8081`)
   - `job` (port `8082`)
   - (Optionnel) `candidature` (deuxième instance, port `8091`)
4. **API Gateway** (`microservices/gateway/`, port `8085`).

---

## 4. Profils Spring disponibles

Le microservice Gateway implémente des profils Spring configurables pour isoler les modes de routage et fonctionnalités :

| Profil | Description | Configuration |
|---|---|---|
| `dynamic` **(par défaut)** | Routage dynamique via Eureka (`lb://candidat`, `lb://job`) défini en YAML (`application.yaml`). | Découverte automatique d'instances, équilibrage dynamique. |
| `dynamic-java` | Équivalent du routage dynamique via Eureka, déclaré par programmation Java (`GatewayDynamicJavaRoutesConfig`). | `RouteLocatorBuilder` avec `lb://`. |
| `static-yaml` | Routage statique sans Eureka défini en YAML vers `http://localhost:8081` et `http://localhost:8082`. | Utile hors ligne / environnements sans registre. |
| `static-java` | Routage statique sans Eureka défini par programmation Java (`GatewayStaticJavaRoutesConfig`). | `RouteLocator` Java avec URIs statiques. |
| `circuitbreaker` | Active le filtre Circuit Breaker Resilience4j sur `/candidat/**` et le contrôleur réactif de fallback `/fallback/candidat`. | Retourne un JSON dégradé si le service candidat est indisponible. |

Activation d'un profil au démarrage :
```bash
# Exemple : exécuter avec le profil static-yaml
mvn -f gateway/pom.xml spring-boot:run -Dspring-boot.run.profiles=static-yaml

# Exemple : exécuter avec le profil circuitbreaker combiné au routage dynamique
mvn -f gateway/pom.xml spring-boot:run -Dspring-boot.run.profiles=dynamic,circuitbreaker
```

---

## 5. Démarrage de deux instances du service Candidat

Pour tester l'équilibrage de charge, lancer deux instances du service candidat sur des ports distincts :

**Instance 1 (Port 8081) :**
```bash
mvn -f candidature/pom.xml spring-boot:run
```

**Instance 2 (Port 8091) :**
```bash
mvn -f candidature/pom.xml spring-boot:run -Dspring-boot.run.arguments=--server.port=8091
```

Vérifier sur Eureka (`http://localhost:8761`) que l'application `CANDIDAT` affiche `2` instances enregistrées (`(2) - ...:8081, ...:8091`).

---

## 6. Réponse aux Questions du Workshop

### Question 2.b – Algorithme d'équilibrage par défaut observé

Lors de l'envoi de requêtes successives à travers la Gateway sans configuration spécifique de LoadBalancer, Spring Cloud LoadBalancer applique par défaut l'algorithme **Round Robin** (alternance stricte `8081` → `8091` → `8081` → `8091`...).

Extrait des logs Reactor Netty / Spring Cloud Gateway (`logging.level.reactor.netty.http.client=DEBUG`) :
```text
DEBUG r.netty.http.client.HttpClientConnect : [conn-1] Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
DEBUG r.netty.http.client.HttpClientConnect : [conn-2] Handler is being applied: {uri=http://192.168.1.7:8091/api/candidates/1, method=GET}
DEBUG r.netty.http.client.HttpClientConnect : [conn-3] Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
DEBUG r.netty.http.client.HttpClientConnect : [conn-4] Handler is being applied: {uri=http://192.168.1.7:8091/api/candidates/1, method=GET}
```
L'alternance régulière 1-sur-2 prouve l'algorithme Round Robin natif de Spring Cloud LoadBalancer.

`[CAPTURE À INSÉRER : Capture d'écran de la console Gateway montrant l'alternance Round Robin]`

---

### Question 3 – Stratégies Spring Cloud LoadBalancer & Configuration Random pour Candidat

#### 1. Synthèse des stratégies Spring Cloud LoadBalancer
Spring Cloud LoadBalancer propose plusieurs stratégies de sélection d'instance :
- **Round Robin (`RoundRobinLoadBalancer`)** : Algorithme par défaut. Parcourt la liste des instances saines de façon séquentielle et cyclique.
- **Random (`RandomLoadBalancer`)** : Sélectionne une instance aléatoirement parmi les instances disponibles avec une distribution uniforme (`ThreadLocalRandom`).
- **Weighted / Response-Time Weighted** : Ajuste la probabilité de sélection en fonction de métriques (ex. temps de réponse moyen ou poids pondéré).
- **Zone Avoidance / Same-Zone Preference** : Privilégie les instances déployées dans la même zone de disponibilité (zone géographique/datacenter) que le client pour minimiser la latence réseau inter-zones.

#### 2. Configuration isolée de RandomLoadBalancer (service Candidat uniquement)
Pour appliquer `RandomLoadBalancer` **uniquement** au service `candidat` sans impacter `job` :
1. La classe `CandidatLoadBalancerConfig` déclare le bean `ReactorLoadBalancer<ServiceInstance>` retournant `RandomLoadBalancer`.
   - **Piège évité** : Cette classe n'a **PAS** d'annotation `@Configuration` et n'est pas scannée comme bean global.
2. L'annotation `@LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class)` est portée par une classe de configuration séparée (`LoadBalancerConfiguration`).

#### 3. Preuve par les logs d'exécution réelle
Voici l'extrait direct des logs de la Gateway lors de 10 requêtes consécutives sur `http://localhost:8085/candidat/1` :
```text
2026-11-27T14:51:31.128 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
2026-11-27T14:51:31.457 DEBUG [gateway] [ctor-http-nio-5] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8091/api/candidates/1, method=GET}
2026-11-27T14:51:31.678 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
2026-11-27T14:51:31.871 DEBUG [gateway] [ctor-http-nio-5] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8091/api/candidates/1, method=GET}
2026-11-27T14:51:32.056 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
2026-11-27T14:51:32.242 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}  <-- Répétition aléatoire 8081
2026-11-27T14:51:32.521 DEBUG [gateway] [ctor-http-nio-5] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8091/api/candidates/1, method=GET}
2026-11-27T14:51:32.725 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}
2026-11-27T14:51:32.912 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}  <-- Répétition aléatoire 8081
2026-11-27T14:51:33.114 DEBUG [gateway] [ctor-http-nio-3] r.netty.http.client.HttpClientConnect : Handler is being applied: {uri=http://192.168.1.7:8081/api/candidates/1, method=GET}  <-- Répétition aléatoire 8081
```
Séquence observée des ports : `8081, 8091, 8081, 8091, 8081, 8081, 8091, 8081, 8081, 8081`. La présence de séries répétées (notamment 3 fois `8081` d'affilée) démontre sans ambiguïté le comportement aléatoire (`RandomLoadBalancer`), là où le service `job` conserve une distribution Round Robin stricte.

`[CAPTURE À INSÉRER : Capture d'écran des logs montrant la distribution Random pour Candidat]`

---

## 7. Agrégation OpenAPI (Swagger UI)

La Gateway WebFlux intègre `springdoc-openapi-starter-webflux-ui:2.8.9`.
Elle expose un portail Swagger UI unique à l'adresse :
👉 **`http://localhost:8085/swagger-ui.html`**

Dans le sélecteur déroulant en haut à droite, deux définitions sont disponibles :
- **Candidat** : pointe vers `/candidat/v3/api-docs` (réécrit vers `/v3/api-docs` du service candidat).
- **Job** : pointe vers `/jobs/v3/api-docs` (réécrit vers `/v3/api-docs` du service job).

`[CAPTURE À INSÉRER : Capture d'écran de l'interface Swagger UI sur le port 8085 montrant le menu déroulant Candidat / Job]`

---

## 8. Collection Postman

Une collection Postman conforme à la spécification v2.1 est fournie dans :
`microservices/gateway/postman/Atelier_API_Gateway.postman_collection.json`

### Contenu de la collection :
- Variable de collection : `{{gateway}}` = `http://localhost:8085`
- Requêtes :
  - `GET {{gateway}}/candidat` (avec test d'assertion HTTP 200 et tableau JSON)
  - `GET {{gateway}}/candidat/1` (avec assertion HTTP 200/404)
  - `GET {{gateway}}/candidat/v3/api-docs` (avec assertion HTTP 200 et schéma OpenAPI)
  - `GET {{gateway}}/jobs` (avec test d'assertion HTTP 200 et tableau JSON)
  - `GET {{gateway}}/jobs/1` (avec assertion HTTP 200/404)
  - `GET {{gateway}}/jobs/v3/api-docs` (avec assertion HTTP 200 et schéma OpenAPI)
  - `GET {{gateway}}/actuator/health` (avec assertion HTTP 200 et status UP)
  - `GET {{gateway}}/swagger-ui.html` (avec assertion HTTP 200/302)

### Importation dans Postman :
1. Ouvrir Postman.
2. Cliquer sur **Import** en haut à gauche.
3. Sélectionner le fichier `gateway/postman/Atelier_API_Gateway.postman_collection.json`.
4. Lancer les requêtes ou exécuter le **Collection Runner**.

`[CAPTURE À INSÉRER : Capture d'écran du runner Postman avec tous les tests au vert]`

---

## 9. Bonus – Circuit Breaker (Resilience4j)

Le bonus Circuit Breaker est implémenté et accessible sous le profil Spring `circuitbreaker` :
- **Filtre Gateway** : `SpringCloudCircuitBreakerResilience4JFilterFactory` (`name=candidatCB`, `fallbackUri=forward:/fallback/candidat`).
- **Contrôleur de Fallback WebFlux** : `com.awd.gateway.fallback.FallbackController` répondant avec :
  ```json
  {
    "message": "Service Candidat temporairement indisponible",
    "degraded": true
  }
  ```
- **Protocole de test** :
  1. Démarrer la Gateway avec le profil `circuitbreaker` :
     ```bash
     mvn -f gateway/pom.xml spring-boot:run -Dspring-boot.run.profiles=dynamic,circuitbreaker
     ```
  2. Arrêter les instances de `candidature`.
  3. Effectuer un appel `GET http://localhost:8085/candidat/1`.
  4. Constater la réponse immédiate du Fallback (HTTP 503) contenant le message dégradé sans timeout bloquant.
