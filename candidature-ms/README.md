# Candidature Microservice (`candidature`)

Links candidates (`CANDIDAT`) and job offers (`JOB`) synchronously via **OpenFeign** and **Eureka** service discovery.

## Architecture & Ports

| Service | Eureka Name | Port | Database |
|---|---|---|---|
| Eureka Server | — | `8761` | — |
| `candidat` (`candidature/` dir) | `CANDIDAT` | `8081` | MySQL (`candidat`) |
| `job` (`job/` dir) | `JOB` | `8082` | MySQL (`job`) |
| `candidature` (`candidature-ms/` dir) | `CANDIDATURE` | `8085` | H2 (`candidaturedb`) |

## Startup Order
1. MySQL
2. Eureka Server (`8761`)
3. `candidat` (`8081`) and `job` (`8082`) — wait until `CANDIDAT` and `JOB` appear in Eureka
4. `candidature` (`8085`)

## Endpoints (`/mic3/candidature`)

| Method | Path | Description |
|---|---|---|
| `GET` | `/candidat/{id}` | Demo endpoint: fetches candidate from `CANDIDAT` |
| `GET` | `/applications` | List applications (optional `?candidateId=&jobId=`) |
| `GET` | `/applications/{id}` | Get enriched application (candidate + job) |
| `POST` | `/applications` | Create application (201 Created) |
| `PUT` | `/applications/{id}` | Update `motivation` and/or `applicationDate` |
| `DELETE` | `/applications/{id}` | Delete application (204 No Content) |

## Business Rules (on `POST /applications`)
1. Candidate must exist in `CANDIDAT` (else `404`).
2. Job must exist in `JOB` (else `404`).
3. Job must have `available == true` (else `409`).
4. Candidate can apply only once per job (else `409`).
5. `applicationDate` cannot be in the future (defaults to today; else `400`).

## Error Mapping

| Situation | HTTP Status |
|---|---|
| Candidate / Job / Application not found | `404 Not Found` |
| Job unavailable or duplicate application | `409 Conflict` |
| Validation error or future `applicationDate` | `400 Bad Request` |
| Remote JSON decode error | `502 Bad Gateway` |
| Remote service down / absent from Eureka | `503 Service Unavailable` |

## Sample Request

```bash
curl -X POST http://localhost:8085/mic3/candidature/applications \
  -H "Content-Type: application/json" \
  -d '{
    "candidateId": 1,
    "jobId": 1,
    "motivation": "Je suis très motivé pour ce poste."
  }'
```
