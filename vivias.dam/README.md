# Vivias DAM - Gestiunea fluxurilor de numerar și Prognoza trezoreriei (VIVIAS INVEST S.R.L.)

Proiectul disciplinei DAM pentru sistemul de gestiune a plăților, casieriei și prognozei
trezoreriei VIVIAS INVEST, construit incremental, sprint cu sprint:

| Sprint | Cerință | Proiect-model urmat |
|---|---|---|
| Sprint 2 | Domain Entities + Business Rules (Validation / Computation / Workflow / Prediction) | `msd.t2_c4.spring_domain` |
| Sprint 3 | Persistence Model + Repositories (JPA, Spring Boot) | `msd.t2_c5.springboot_data` |
| Sprint 4 | RESTful Services, DTO Serialization, Spring Data REST & Spring Security | `msd.t3_c7`, `msd.t3_c8`, `msd.t3_c9` |

Sprint 3 continuă Sprint 2 în același proiect: entitățile, regulile de business și serviciile
de domeniu/aplicație lucrează cu baza de date. Modelul de persistență acoperă toate agregatele
din documentația APOO (`Vivias_Capitolele_1-5_complet.pdf`, Figurile 6.a - 6.c), în 20 de tabele.

## Corelație cu celelalte livrabile

- **Domeniul** provine din documentația APOO a echipei (`Vivias_Capitolele_1-5_complet.pdf`) și
  din documentul Sprint 1 (User Story 5 - "Închiderea zilei în registrul de casă").
- **Core Domain (`domain.prognoza`)**: modulul complet de prognoză (CU1–CU4): cele 3 metode
  (`DOAR_OBLIGATII`, `MEDIE_MOBILA` pe 8 săptămâni, `SEZONALITATE` pe 15 luni cu trend pe 3 luni),
  evenimente de calendar (`MALL_INCHIS` etc.), încasări cash în `T` și card în `T+1` zi lucrătoare
  net de comision, lanț de solduri și marcaj `deficit`, recomandări de plată (`T-1` zi lucrătoare),
  monitorizare abateri pe cumulat (15% și 500 lei) și calcul MAPE săptămânal + recomandare metodă după
  cel puțin 3 perioade închise.
- **Supporting Subdomains**:
  - **Casierie și încasări (`domain.casierie`)**: agregatul `RegistruCasa` + `OperatiuneCasa`,
    `AvansSpreDecontare`, `DepunereNumerar`, `IncasareCard`, verificarea plafoanelor din Legea nr. 70/2015
    (`IVerificarePlafoaneDomainService`) și audit AOP (`RegistruCasaAuditView`).
  - **Plăți și relația cu banca (`domain.plati`)**: `Furnizor`, `FacturaFurnizor`, `Plata`,
    `ObligatieFiscala`, `StatPlata`, `ExtrasCont`, `IncasareAsteptata`, scadențar unificat
    (`IScadentarDomainService` cu mutare weekend → luni și conversie BNR) și reconciliere automată
    (`IReconciliereDomainService`).

### Ce e la fel ca în APOO și ce e adaptat pentru DAM Sprint 3

| APOO (Figurile 6.a–6.c / CU1–CU8) | Implementare DAM |
|---|---|
| `Prognoza`, `RegistruCasa`, `Plata`, restul agregatelor | identice ca structură, stări și invarianți |
| `Shared Kernel`: `Suma`, `Perioada`, `EvenimentDomeniu` | în `org.vivias.domain.shared` (`Suma` cu enum `Moneda` + `@Convert(MonedaConverter)`, scale 2 `HALF_UP`) |
| `CalculPrognozaService`, `ScadentarService`, `ReconciliereService`, `VerificarePlafoaneService` | implementate în `org.vivias.domain.services` |
| Fluxurile CU1–CU4 (`Prognoza`) și CU5 (`RegistruCasa`) | servicii de workflow `@Transactional` în `org.vivias.application.services` |
| Outbox / JMS între contexte | publicare prin `ApplicationEventPublisher` (Spring Events) + idempotență prin `eventSursaId` |
| Identificatori tipați (`IdFactura`, `IdPartener`) | `Long` `@GeneratedValue` (conform cerinței Sprint 3 JPA) |

## Arhitectură și servicii

### Business Rules & Servicii

| Tip / Context | Clase |
|---|---|
| Validare `RegistruCasa` (JSR-380 + domeniu) | `IValidatingRegistruCasaDomainService` / Impl |
| Calcul `RegistruCasa` | `ICalculatingRegistruCasaDomainService` / Impl (`soldScriptic`, `diferenta`, `propunereDepunere`) |
| View sumar `RegistruCasa` | `IConsolidatingRegistruCasaSumarViewDomainService` / Impl |
| Workflow `RegistruCasa` (Facade & Event-based) | `IPlanningRegistruCasaBusinessWorkflowService` / Impl & `PlanningRegistruCasaEventWorkflowServiceImpl` |
| Auditare AOP `RegistruCasa` | `IAuditingRegistruCasaBusinessWorkflowService` / Impl + `AuditingRegistruCasaApplicationServiceImpl` |
| Plafoane Legea nr. 70/2015 | `IVerificarePlafoaneDomainService` / Impl (`PlafoaneNumerar`, `RezultatVerificare`) |
| Predicție & MAPE (`Prognoza`) | `ICalculPrognozaDomainService` / Impl (`ParametriPrognoza`, `IstoricInsuficientException`) |
| Workflow `Prognoza` (CU1–CU4) | `IPrognozaBusinessWorkflowService` / Impl |
| Scadențar & Reconciliere (`Plati`) | `IScadentarDomainService` / Impl, `IReconciliereDomainService` / Impl |

Configurația Spring este în `org.vivias.spring.AppScanConfig` (`proxyAuditedApplicationService`,
`PlafoaneNumerar.implicit()`, `ParametriPrognoza.implicit()`), cu auto-configurarea standard Spring Boot
pentru Bean Validation (`Validator`).

## Sprint 3 - Persistența

- **Spring Data JPA**: 15 interfețe `JpaRepository` în `org.vivias.infrastructure`.
- **(Bonus) Complete JPA Repository**: `IRegistruCasaEntityRepository` / `RegistruCasaEntityRepositoryJPA` (`EntityManager`).
- **20 entități `@Entity`**: cu constrângeri de unicitate în DB (dată registru, dată `RealizatZilnic`, dată `ExtrasCont`, lună `StatPlata`, CIF furnizor, `(idFurnizor, numar)` factură) și `@Version` pe `Prognoza`.

| Mediu | Bază de date | Configurare |
|---|---|---|
| Aplicație | PostgreSQL | `src/main/resources/application.properties` (`DB_URL`, `DB_USERNAME:msd`, `DB_PASSWORD:msd`), `ddl-auto=update` |
| Teste | H2 în memorie (mod PostgreSQL) | `src/test/resources/application.properties`, `ddl-auto=create-drop` |

## Sprint 4 - Servicii RESTful, Data REST și Securitate

Aplicația pornește pe `http://localhost:8088/vivias` (`server.port=8088`, `server.servlet.context-path=/vivias`).

### Serializare DTO și tratarea erorilor
- Adnotări Jackson pe entități și Value Objects: `@JsonManagedReference` / `@JsonBackReference` (nume distincte pentru `registru-operatii`, `prognoza-zile`, `prognoza-recomandari`, `stat-linii`, `extras-tranzactii`), `@JsonIgnoreProperties(ignoreUnknown = true)`, `@JsonAutoDetect` bazat pe câmpuri și `@JsonIgnore` pe metodele boolean `@AssertTrue`.
- Record-uri DTO dedicate pentru cereri și răspunsuri în `org.vivias.application.rest.dto`.
- `RestExceptionHandler` (`@RestControllerAdvice`): mapează erorile de validare/argumente (`400`), resursele inexistente (`404`) și conflictele de stare / suprapunere / unicitate (`409`).

### Endpoint-uri REST
- **Resource REST (`/rest/data/**`)**:
  - `RegistruCasaRESTDataController` (`/rest/data/registre`): `GET`, `GET /{id}`, `GET /data/{data}`, `GET /stare/{stare}`, `POST`, `PUT /{id}`, `DELETE /{id}`.
  - `PrognozaRESTDataController` (`/rest/data/prognoze`): `GET`, `GET /{id}`, `GET /stare/{stare}`, `DELETE /{id}`.
  - `PlatiRESTDataController` (`/rest/data/furnizori`, `/facturi`, `/plati`): CRUD, schimbare IBAN furnizor, propunere/aprobare/anulare plată.
- **Application Workflow REST-RPC (`/rest/service/**`)**:
  - `CasierieWorkflowRESTController` (`/rest/service/casierie`): fluxul CU5 prin proxy-ul AOP auditat (`deschideInitial`, `deschideUrmator`, `raport-z`, `operatiuni`, `inchide`, `justifica`, `aproba-regularizare`, `sumar`, `audit`) + verificare plafoane Legea nr. 70/2015 (`plafoane/verifica-plata`, `plafoane/verifica-sold`).
  - `PrognozaWorkflowRESTController` (`/rest/service/prognoza`): fluxurile CU1–CU4 (`genereaza`, `/{id}/metoda`, `/{id}/aproba`, `realizat`, `/{id}/invalideaza`, `/{id}/inchide`, `/{id}`).
  - `PlatiServiceRESTController` (`/rest/service/plati/scadentar`): scadențar unificat pe perioadă.
- **Spring Data REST (`/data/**`)**: expune selectiv repository-urile adnotate cu `@RepositoryRestResource` (`registre`, `prognoze`, `furnizori`, `facturi`, `plati`) și ID-urile entităților prin `RestRepositoryConfig` (`spring.data.rest.basePath=/data`, `detection-strategy=annotated`).

### Spring Security (HTTP Basic + JPA + RBAC)
- Utilizatorii sunt stocați în tabela `vivias_users` (`ViviasUser`, parole codificate cu `BCryptPasswordEncoder`) și încărcați de `ViviasUserDetailsServiceImpl` (`ViviasUserInitializer` inițializează rolurile `admin`/`admin123`, `contabil`/`contabil123`, `vanzator`/`vanzator123`):
  - `ADMIN`: acces complet, inclusiv aprobare regularizări, aprobare plăți și ștergere registre.
  - `CONTABIL`: acces la prognoză, plăți, furnizori, facturi, scadențar, Data REST și vizualizare casierie.
  - `VANZATOR`: operațiuni de casierie; blocat (`403`) pe modulele de Plăți/GDPR, Prognoză și aprobări administrator.

## Teste (227 teste atomice în 20 clase)

Toate testele sunt în `src/test/java/org/vivias/tests`, structurate atomic (un `@Test` per
funcționalitate/regulă concretă) și complet independente (rulabile individual sau în ordine aleatorie):

| Clasă | Tip | Nr. teste | Ce verifică |
|---|---|---|---|
| `TestUnit_SharedAndValueObjects` | Unit pur | 22 | `Suma`, `Perioada`, `CIF`, `IBAN`, `CursBNR`, `Abatere` |
| `TestUnit_PrognozaPrediction` | Unit pur | 30 | Metode predicție (`DOAR_OBLIGATII`, `MEDIE_MOBILA`, `SEZONALITATE`), calendar, `T+1`, recomandări, MAPE, recomandare metodă |
| `TestUnit_CasierieSiPlatiDomain` | Unit pur | 22 | Plafoane Legea 70/2015, `AvansSpreDecontare`, `DepunereNumerar`, `IncasareCard`, `Plata`, `FacturaFurnizor`, `ReconciliereDomainService` |
| `Test1_SimpleDomainService` | Integrare | 3 | `IRegistruCasaDomainService` cu date izolate |
| `Test2_ComputingDomainServices` | Integrare | 9 | Calcul sold scriptic, diferențe PLUS/MINUS, card exclus, depunere, monede, `SumarView` |
| `Test3_BusinessWorkflowService` | Integrare | 21 | Scenarii CU5, validare pe toate mutațiile, evenimente (`@RecordApplicationEvents`), rollback tranzacțional |
| `Test4_ValidatingDomainService` | Integrare | 10 | Reguli JSR-380 și invarianți de agregat + validare prin `DomainEvent` |
| `Test5_AuditedWorkflowService` | Integrare | 7 | Proxy AOP (câte un test per operațiune auditată + ignorare citire) |
| `Test6_EventWorkflowService` | Integrare | 7 | Workflow bazat pe `WorkflowCallEvent` / `WorkflowResponseEvent` |
| `Test7_PrognozaWorkflowService` | Integrare | 12 | Flux CU1–CU4 end-to-end: generare, suprapunere, monitorizare idempotentă, invalidare, închidere + MAPE |
| `TestEntityManagerJPA` | Persistență | 3 | `EntityManager` (`persist`, `find` după `flush/clear`, JPQL) |
| `TestRegistruCasaRepository` | Persistență | 8 | `IRegistruCasaRepository`, ordonare, cascade delete, unicitate dată |
| `TestRegistruCasaEntityRepositoryJPA` | Persistență | 7 | (Bonus) CRUD complet cu `EntityManager` |
| `TestCasierieRepositories` | Persistență | 5 | `AvansSpreDecontare`, `DepunereNumerar`, `IncasareCard` |
| `TestPrognozaRepositories` | Persistență | 7 | `Prognoza`, `RealizatZilnic` (idempotență & unicitate), `EvenimentCalendar` |
| `TestPlatiRepositories` | Persistență | 15 | `Furnizor`, `FacturaFurnizor`, `Plata`, `ObligatieFiscala`, `StatPlata`, `ExtrasCont`, `IncasareAsteptata`, `ScadentarService` |
| `TestRest1_RegistruCasaDataController` | REST (`RANDOM_PORT`) | 8 | CRUD `/rest/data/registre`, filtrare, `201`/`204`/`404` |
| `TestRest2_CasierieWorkflowController` | REST-RPC (`RANDOM_PORT`) | 10 | Flux CU5 prin REST + AOP audit, conflict `409`, sumar și plafoane Legea 70/2015 |
| `TestRest3_PrognozaAndPlatiREST` | REST-RPC (`RANDOM_PORT`) | 10 | Flux CU1–CU4 prognoză, scadențar, furnizori, facturi și plăți bancare |
| `TestRest4_DataRestAndSecurity` | Data REST & Security | 11 | HAL `/data/**`, căutare după CIF, HTTP Basic `401` și RBAC `403`/`200` |

## Rulare

Testele (pe H2, fără instalări), din folderul `vivias.dam`:

```bash
mvn test
```

Din IntelliJ: click dreapta pe `AllTests` → *Run*. `mvn test` rulează automat toate cele 20 de clase individuale.

Aplicația pe PostgreSQL: se creează rolul `msd` (parola `msd`), sau se setează variabilele de mediu `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, apoi se pornește `SpringBootData_ViviasApplication`.

## Tehnologii

Java 25, Spring Boot 4.1.1 (Web MVC, Data JPA, Data REST, Security), Hibernate 7, Jackson 3,
Jakarta Persistence, Bean Validation, Spring Events, Spring AOP, PostgreSQL, H2 (teste), JUnit 5.
