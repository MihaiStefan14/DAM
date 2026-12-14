# Vivias DAM - Gestiunea fluxurilor de numerar și Prognoza trezoreriei (VIVIAS INVEST S.R.L.)

Proiectul disciplinei DAM pentru sistemul de gestiune a plăților, casieriei și prognozei
trezoreriei VIVIAS INVEST (**103 clase Java**, dimensionat realist pentru o firmă mică de retail):

| Sprint | Cerință | Proiect-model urmat |
|---|---|---|
| Sprint 2 | Domain Entities + Business Rules (Validation / Computation / Workflow / Prediction) | `msd.t2_c4.spring_domain` |
| Sprint 3 | Persistence Model + Repositories (JPA, Spring Boot) | `msd.t2_c5.springboot_data` |
| Sprint 4 | RESTful Services, DTO Serialization, Spring Data REST & Spring Security | `msd.t3_c7`, `msd.t3_c8`, `msd.t3_c9` |

Modelul de persistență acoperă toate agregatele active din fluxul de business (**15 tabele**:
14 de domeniu pe cele 3 contexte + tabela de securitate `vivias_users`), după eliminarea sub-modulelor
enterprise neutilizate în REST/workflow (`ExtrasCont`/Reconciliere, `DepunereNumerar`, `IncasareCard`,
`AvansSpreDecontare`, wrapper-ul Event-RPC duplicat și `IRegistruCasaDomainService`).

## Corelație cu celelalte livrabile

- **Domeniul** provine din documentația APOO a echipei (`Vivias_Capitolele_1-5_complet.pdf`) și
  din documentul Sprint 1 (User Story 5 - "Închiderea zilei în registrul de casă").
- **Core Domain (`domain.prognoza`)**: modulul complet de prognoză (CU1–CU4): cele 3 metode
  (`DOAR_OBLIGATII`, `MEDIE_MOBILA` pe 8 săptămâni, `SEZONALITATE` pe 15 luni cu trend pe 3 luni),
  evenimente de calendar (`MALL_INCHIS` etc.), încasări cash în `T` și card în `T+1` zi lucrătoare
  net de comision (`1.50%`), lanț de solduri și marcaj `deficit`, recomandări de plată (`T-1` zi lucrătoare),
  monitorizare abateri pe cumulat (15% și 500 lei) și calcul MAPE săptămânal + recomandare metodă după
  cel puțin 3 perioade închise.
- **Supporting Subdomains**:
  - **Casierie și încasări (`domain.casierie`)**: agregatul `RegistruCasa` + `OperatiuneCasa`,
    `RaportZ`, verificarea plafoanelor din Legea nr. 70/2015 (`IVerificarePlafoaneDomainService`)
    și audit AOP (`RegistruCasaAuditView`).
  - **Plăți și relația cu banca (`domain.plati`)**: `Furnizor` (`CIF`/`IBAN`), `FacturaFurnizor`,
    `Plata`, `ObligatieFiscala`, `StatPlata` (`LinieStat`) și scadențar unificat
    (`IScadentarDomainService` cu mutare weekend → luni și conversie BNR).

## Arhitectură și servicii

### Business Rules & Servicii

| Tip / Context | Clase |
|---|---|
| Validare `RegistruCasa` (JSR-380 + domeniu) | `IValidatingRegistruCasaDomainService` / Impl |
| Calcul `RegistruCasa` & Sumar | `ICalculatingRegistruCasaDomainService` / Impl, `IConsolidatingRegistruCasaSumarViewDomainService` / Impl |
| Workflow `RegistruCasa` (CU5) | `IPlanningRegistruCasaBusinessWorkflowService` / Impl |
| Auditare AOP `RegistruCasa` | `IAuditingRegistruCasaBusinessWorkflowService` / Impl + `AuditingRegistruCasaApplicationServiceImpl` |
| Plafoane Legea nr. 70/2015 | `IVerificarePlafoaneDomainService` / Impl (`PlafoaneNumerar`, `RezultatVerificare`) |
| Predicție & MAPE (`Prognoza`) | `ICalculPrognozaDomainService` / Impl (`ParametriPrognoza`, `IstoricInsuficientException`) |
| Workflow `Prognoza` (CU1–CU4) | `IPrognozaBusinessWorkflowService` / Impl |
| Scadențar (`Plati`) | `IScadentarDomainService` / Impl |
| Integrare între contexte (Spring Events) | `CrossContextEventListener` (`ZiCasaInchisaEvent`, `RecomandariPlataEvent`, `PrognozaInvalidataEvent`) |

Configurația Spring este în `org.vivias.spring.AppScanConfig` (`proxyAuditedApplicationService`,
`PlafoaneNumerar.implicit()`, `ParametriPrognoza.implicit()`), cu auto-configurarea standard Spring Boot
pentru Bean Validation (`Validator`).

## Sprint 3 - Persistența

- **Spring Data JPA**: **11 interfețe `JpaRepository`** (10 în `org.vivias.infrastructure` + `IViviasUserRepository` în `org.vivias.security`).
- **(Bonus) Complete JPA Repository**: `IRegistruCasaEntityRepository` / `RegistruCasaEntityRepositoryJPA` (`EntityManager`).
- **15 entități `@Entity`**: cu constrângeri de unicitate în DB (dată registru, dată `RealizatZilnic`, lună `StatPlata`, CIF furnizor, `(idFurnizor, numar)` factură, `username`) și `@Version` pe `Prognoza`.

| Mediu | Bază de date | Configurare |
|---|---|---|
| Aplicație | PostgreSQL (`Vivias`) | `src/main/resources/application.properties` + opțional `application-local.properties` (ignorat de Git) / `DB_URL`, `DB_USERNAME:msd`, `DB_PASSWORD:msd`, `ddl-auto=update` |
| Teste | PostgreSQL (`Vivias`) | `src/test/resources/application.properties` + opțional `application-local.properties`, `ddl-auto=update`, date de test izolate + curățare `finally` |

## Sprint 4 - Servicii RESTful, Data REST și Securitate

Aplicația pornește pe `http://localhost:8088/vivias` (`server.port=8088`, `server.servlet.context-path=/vivias`).

### Serializare DTO și tratarea erorilor
- Adnotări Jackson pe entități și Value Objects: `@JsonManagedReference` / `@JsonBackReference` (nume distincte pentru `registru-operatii`, `prognoza-zile`, `prognoza-recomandari`, `stat-linii`), `@JsonIgnoreProperties(ignoreUnknown = true)`, `@JsonAutoDetect` bazat pe câmpuri și `@JsonIgnore` pe cele 7 metode boolean `@AssertTrue`.
- Record-uri DTO grupate concis în `org.vivias.application.rest.dto` (`ApiErrorDTO`, `CasierieDTOs`, `PrognozaDTOs`).
- `RestExceptionHandler` (`@RestControllerAdvice`): mapează erorile de validare/argumente (`400`), resursele inexistente (`404`) și conflictele de stare / suprapunere / unicitate (`409`).

### Endpoint-uri REST
- **Resource REST (`/rest/data/registre`)**:
  - `RegistruCasaRESTDataController`: `GET`, `GET /{id}`, `GET /data/{data}`, `GET /stare/{stare}`, `POST`, `PUT /{id}`, `DELETE /{id}`.
- **Application Workflow REST-RPC (`/rest/service/**`)**:
  - `CasierieWorkflowRESTController` (`/rest/service/casierie`): fluxul CU5 prin proxy-ul AOP auditat (`deschideInitial`, `deschideUrmator`, `raport-z`, `operatiuni`, `inchide`, `justifica`, `aproba-regularizare`, `sumar`, `audit`) + verificare plafoane Legea nr. 70/2015 (`plafoane/verifica-plata`, `plafoane/verifica-sold`).
  - `PrognozaWorkflowRESTController` (`/rest/service/prognoza`): fluxurile CU1–CU4 (`genereaza`, `/{id}/metoda`, `/{id}/aproba`, `realizat`, `/{id}/invalideaza`, `/{id}/inchide`, `/{id}`) + `/scadentar` (scadențar unificat pe perioadă).
- **Spring Data REST (`/data/**`)**: expune selectiv repository-urile adnotate cu `@RepositoryRestResource` (`registre`, `prognoze`, `furnizori`, `facturi`, `plati`) și ID-urile entităților prin `RestRepositoryConfig` (`spring.data.rest.basePath=/data`, `detection-strategy=annotated`).
- **Integrare prin evenimente (`CrossContextEventListener`)**: conectează automat cele 3 contexte prin `@EventListener`: `Casierie → Prognoză` (`ZiCasaInchisaEvent` actualizează automat `RealizatZilnic` și prognoza activă) și `Prognoză → Plăți` (`RecomandariPlataEvent` generează plăți `PROPUSA` idempotent pe `eventSursaId`, iar `PrognozaInvalidataEvent` le anulează).

### Spring Security (HTTP Basic + JPA + RBAC)
- Utilizatorii sunt stocați în tabela `vivias_users` (`ViviasUser`, parole codificate cu `BCryptPasswordEncoder`) și încărcați de `ViviasUserDetailsServiceImpl` (`ViviasUserInitializer` inițializează rolurile `admin`/`admin123`, `contabil`/`contabil123`, `vanzator`/`vanzator123`):
  - `ADMIN`: acces complet, inclusiv aprobare regularizări și ștergeri (`DELETE /rest/data/**`, `/data/**`).
  - `CONTABIL`: acces la prognoză, scadențar, Data REST (`/data/**` fără `DELETE`) și vizualizare casierie.
  - `VANZATOR`: operațiuni de casierie; blocat (`403`) pe modulele de Plăți/GDPR, Prognoză, aprobări administrator și `DELETE`.

## Teste (36 teste esențiale în 7 clase)

Toate testele sunt în `src/test/java/org/vivias/tests`, structurate concis după modelele profesorului (fără teste triviale de gettere/CRUD duplicat; fiecare test verifică o regulă sau un risc concret și rulează independent):

| Clasă | Tip | Nr. teste | Ce verifică |
|---|---|---|---|
| `Test1_Unit_DomainAndPrognoza` | Unit pur | 12 | `Suma`, `CIF`/`IBAN`, plafoane Legea 70/2015, cele 3 metode (`DOAR_OBLIGATII` prin refuz/flux, `MEDIE_MOBILA`, `SEZONALITATE`), `MALL_INCHIS`, `T+1`, recomandări `T-1`, abateri, MAPE, recomandare 3 perioade |
| `Test2_CasierieServices` | Integrare | 5 | Calcul `soldScriptic` & `SumarView`, validare + rollback tranzacțional, lipsă raport Z, diferență→justificare→aprobare, audit AOP (mutații vs. citiri) |
| `Test3_PrognozaWorkflowAndScadentar` | Integrare | 4 | Scadențar (weekend → luni, `CursBNR`), refuz suprapunere, idempotență `eventSursaId`, închidere CU4 cu MAPE și recomandare metodă |
| `Test4_PersistenceJPA` | Persistență | 4 | `EntityManager` (`persist`/`find`), Bonus `EntityRepositoryJPA` (`getUltimulInchisInainte`, `remove`), `Prognoza` cu `@OrderColumn` EAGER, unicitate dată registru |
| `Test5_CasierieAndPrognozaREST` | REST (`RANDOM_PORT`) | 4 | `404` inexistent, `409` închidere fără raport Z, `genereaza` + `aproba` (`T-1`), `409` suprapunere prognoză |
| `Test6_DataRestAndSecurity` | Data REST & Security | 4 | HAL `/data/**` cu ID expus + `search/byCif` fără ciclu JSON, `401` neautentificat, `403` GDPR/admin pe `vanzator`, `403` pe `DELETE /rest/data/**` & `/data/**` pe `contabil` |
| `Test7_CrossContextEvents` | Integrare Evenimente | 3 | Casierie→Prognoză (`ZiCasaInchisaEvent`), Prognoză→Plăți (`RecomandariPlataEvent` → `PROPUSA`, `PrognozaInvalidataEvent` → `ANULATA`) |

## Rulare

Testele rulează pe baza PostgreSQL configurată (`Vivias`, fără date reziduale după rulare), din folderul `vivias.dam`:

```bash
mvn test
```

Din IntelliJ: click dreapta pe `AllTests` → *Run*. `mvn test` rulează automat toate cele 7 clase individuale.

Aplicația pe PostgreSQL: se creează rolul `msd` (parola `msd`), sau se setează variabilele de mediu `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, apoi se pornește `SpringBootData_ViviasApplication`.

## Tehnologii

Java 25, Spring Boot 4.1.1 (Web MVC, Data JPA, Data REST, Security), Hibernate 7, Jackson 3,
Jakarta Persistence, Bean Validation, Spring Events, Spring AOP, PostgreSQL, JUnit 5.
