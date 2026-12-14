# DAM - VIVIAS INVEST S.R.L.

Proiect pentru disciplina **DAM** (Dezvoltarea Aplicațiilor Multistrat), realizat
pentru firma **VIVIAS INVEST S.R.L.** Domeniul provine din proiectul de
Analiză și Proiectare Orientată Obiect al echipei (Capitolul 1: contextele
*Prognoza trezoreriei*, *Casierie și încasări*, *Plăți și relația cu banca*).

## Structura repository-ului

| Cale | Conținut |
|---|---|
| `docs/Sprint1_DAM_final.docx` | Sprint 1 - Business Domain Design (modelul de domeniu, regulile V/A/C/W) |
| `docs/DOCUMENTATIE_Sprint2.docx` | Documentația Sprint 2 |
| `docs/DOCUMENTATIE_Sprint3.docx` | Documentația Sprint 3 |
| `vivias.dam/` | Proiectul Java (Spring Boot): modelul de domeniu (Sprint 2), persistența (Sprint 3) și serviciile REST, Data REST & Spring Security (Sprint 4) — **103 clase**, dimensionat realist pentru o firmă mică de retail |

## Sprint 2 pe scurt

Implementează modelul de domeniu și regulile de business urmând structura proiectului-model `msd.t2_c4.spring_domain`:

- **Shared Kernel (`org.vivias.domain.shared`)**: `Suma` (imutabil, rotunjit la 2 zecimale `HALF_UP`, cu `MonedaConverter`), `Perioada` și `EvenimentDomeniu`.
- **Casierie și încasări**: agregatul **`RegistruCasa`** (`OperatiuneCasa`, `RaportZ`, `PlafoaneNumerar`, `ZiCasaInchisaEvent`, `RegistruCasaSumarView`, `RegistruCasaAuditView`) + validare (JSR-380 și invarianți de agregat), calcul (`soldScriptic`, `diferenta`, `propunereDepunere`), workflow tranzacțional, auditare Spring AOP și verificarea plafoanelor din Legea nr. 70/2015 (`IVerificarePlafoaneDomainService`).
- **Prognoza trezoreriei (Core Domain)**: estimare pe 3 metode (`DOAR_OBLIGATII`, `MEDIE_MOBILA`, `SEZONALITATE`), calendar (`MALL_INCHIS`, programe speciale), decontare card `T+1` zi lucrătoare net de comision, recomandări de plată `T-1`, monitorizare abateri (`PragAbatere`), calcul MAPE săptămânal și recomandarea metodei optime (`ICalculPrognozaDomainService`, `IPrognozaBusinessWorkflowService`).
- **Plăți și relația cu banca**: `Furnizor` (`CIF`/`IBAN`), `FacturaFurnizor`, `Plata`, `ObligatieFiscala`, `StatPlata` și scadențarul unificat (`IScadentarDomainService`). *(Păstrate exclusiv agregatele active în workflow; sub-modulele nefolosite de tip bancă/reconciliere/avanșe separate au fost eliminate.)*

## Sprint 3 pe scurt

Continuă același proiect cu persistența, urmând proiectul-model `msd.t2_c5.springboot_data`:

- **15 tabele active** (14 de domeniu pe cele 3 contexte + `vivias_users` pentru securitate).
- **Model de persistență JPA**: `@Id @GeneratedValue`, `@Version` pe `Prognoza`, `@OneToMany` cu `cascade = ALL`, `fetch = EAGER`, `orphanRemoval = true`, `@OrderColumn` / `@OrderBy`, `@Embedded`, `@Enumerated(STRING)`, `@Convert`, `@EntityListeners`.
- **Repository-uri**: **11 Spring Data `JpaRepository`** (10 de domeniu + `IViviasUserRepository`), plus (bonus) `IRegistruCasaEntityRepository` implementat cu `EntityManager`.
- **Baze de date**: PostgreSQL (`Vivias`, `ddl-auto=update`, atât pentru aplicație cât și pentru teste); credențialele locale pot fi puse în `application-local.properties` (ignorat de `.gitignore`) sau prin `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` (default `msd`/`msd`).

## Sprint 4 pe scurt

Continuă același proiect cu stratul de servicii RESTful, urmând proiectele-model `msd.t3_c7`, `msd.t3_c8` și `msd.t3_c9`:

- **Serializare DTO Jackson**: adnotări `@JsonManagedReference` / `@JsonBackReference` cu nume distincte pe relațiile bidirecționale, `@JsonRootName`, `@JsonIgnoreProperties(ignoreUnknown = true)`, `@JsonAutoDetect` și `@JsonIgnore` pe getterele de validare `@AssertTrue`, plus record-uri DTO grupate în 3 fișiere (`ApiErrorDTO`, `CasierieDTOs`, `PrognozaDTOs`).
- **Servicii REST-Resource (`/rest/data/registre`)**: `RegistruCasaRESTDataController` + mapare uniformă a erorilor în `RestExceptionHandler`.
- **Servicii REST-RPC Application Workflow (`/rest/service/**`)**: `CasierieWorkflowRESTController` (conectat la proxy-ul auditat AOP + verificare plafoane Legea nr. 70/2015) și `PrognozaWorkflowRESTController` (CU1–CU4 + MAPE + `/scadentar`).
- **Spring Data REST (`/data/**`)**: repository-urile principale (`registre`, `prognoze`, `furnizori`, `facturi`, `plati`) expuse selectiv cu `@RepositoryRestResource` (`detection-strategy=annotated`) și `RestRepositoryConfig` pentru expunerea ID-urilor în HAL JSON.
- **Integrare prin evenimente (`CrossContextEventListener`)**: leagă automat cele 3 contexte fără apeluri directe — `ZiCasaInchisaEvent` (Casierie → Prognoză) actualizează automat `RealizatZilnic` și prognoza activă, `RecomandariPlataEvent` (Prognoză → Plăți) propune automat plățile (`PROPUSA`, idempotent pe `eventSursaId`), iar `PrognozaInvalidataEvent` le anulează (`ANULATA`).
- **Spring Security (RBAC + JPA)**: autentificare HTTP Basic peste `ViviasUser` (`ADMIN`, `CONTABIL`, `VANZATOR`) cu `BCryptPasswordEncoder` și reguli de separare a atribuțiilor / GDPR (vânzătorul este blocat pe rutele de Plăți și Prognoză, iar aprobările și orice `DELETE` pe `/rest/data/**` sau `/data/**` necesită `ADMIN`).

Detalii complete în [vivias.dam/README.md](vivias.dam/README.md).

## Tehnologii

Java 25, Spring Boot 4.1.1 (Web MVC, Data JPA, Data REST, Security), Hibernate 7, Jackson 3, Bean Validation,
Spring Events, Spring AOP, PostgreSQL, JUnit 5.

## Rulare

Din folderul `vivias.dam`:

```bash
mvn test
```

Proiectul expune API-ul REST pe `http://localhost:8088/vivias` (la pornirea `SpringBootData_ViviasApplication`) și verifică logica esențială prin suita JUnit 5
(**36 de teste esențiale în 7 clase** în `vivias.dam/src/test/java/org/vivias/tests`; suita `AllTests` pentru rulare din IDE).

## Echipa

- Tomsa Cosmin Mihai
- Mihai-Stefan Farcal
- Paula-Cristiana Cojocaru
- Dragos Iacob
