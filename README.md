# DAM - VIVIAS INVEST S.R.L.

Proiect pentru disciplina **DAM** (Dezvoltarea Aplicațiilor Multistrat), realizat
pentru firma fictivă **VIVIAS INVEST S.R.L.** Domeniul provine din proiectul de
Analiză și Proiectare Orientată Obiect al echipei (Capitolul 1: contextele
*Prognoza trezoreriei*, *Casierie și încasări*, *Plăți și relația cu banca*).

## Structura repository-ului

| Cale | Conținut |
|---|---|
| `docs/Sprint1_DAM_final.docx` | Sprint 1 - Business Domain Design (modelul de domeniu, regulile V/A/C/W) |
| `docs/DOCUMENTATIE_Sprint2.docx` | Documentația Sprint 2 |
| `docs/DOCUMENTATIE_Sprint3.docx` | Documentația Sprint 3 |
| `vivias.dam/` | Proiectul Java (Spring Boot): modelul de domeniu (Sprint 2), persistența (Sprint 3) și serviciile REST, Data REST & Spring Security (Sprint 4) |

## Sprint 2 pe scurt

Implementează modelul de domeniu și regulile de business urmând structura proiectului-model `msd.t2_c4.spring_domain`:

- **Shared Kernel (`org.vivias.domain.shared`)**: `Suma` (imutabil, rotunjit la 2 zecimale `HALF_UP`, cu `MonedaConverter`), `Perioada` și `EvenimentDomeniu`.
- **Casierie și încasări**: agregatul **`RegistruCasa`** (`OperatiuneCasa`, `RaportZ`, `PlafoaneNumerar`, `ZiCasaInchisaEvent`, `RegistruCasaSumarView`, `RegistruCasaAuditView`) + validare (JSR-380 și invarianți de agregat), calcul (`soldScriptic`, `diferenta`, `propunereDepunere`), workflow (facade și pe evenimente), auditare Spring AOP și verificarea plafoanelor din Legea nr. 70/2015 (`IVerificarePlafoaneDomainService`).
- **Prognoza trezoreriei (Core Domain)**: estimare pe 3 metode (`DOAR_OBLIGATII`, `MEDIE_MOBILA`, `SEZONALITATE`), calendar (`MALL_INCHIS`, programe speciale), decontare card `T+1` zi lucrătoare net de comision, recomandări de plată, monitorizare abateri (`PragAbatere`), calcul MAPE săptămânal și recomandarea metodei optime (`ICalculPrognozaDomainService`, `IPrognozaBusinessWorkflowService`).
- **Plăți și relația cu banca**: scadențar unificat (`IScadentarDomainService`) și reconciliere extras (`IReconciliereDomainService`).

## Sprint 3 pe scurt

Continuă același proiect cu persistența, urmând proiectul-model `msd.t2_c5.springboot_data`:

- **Toate agregatele din APOO** (Figurile 6.a - 6.c), pe cele 3 contexte (*Casierie și încasări*, *Prognoza trezoreriei*, *Plăți și relația cu banca*), în 20 de tabele.
- **Model de persistență JPA**: `@Id @GeneratedValue`, `@Version` pe `Prognoza`, `@OneToMany` cu `cascade = ALL`, `fetch = EAGER`, `orphanRemoval = true`, `@OrderColumn` / `@OrderBy`, `@Embedded`, `@Enumerated(STRING)`, `@Convert`, `@EntityListeners`.
- **Repository-uri**: câte un Spring Data `JpaRepository` pe agregat, plus (bonus) `IRegistruCasaEntityRepository` implementat cu `EntityManager`.
- **Baze de date**: PostgreSQL pentru aplicație (`msd`/`msd`, configurabil prin `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`), H2 în memorie pentru teste.

## Sprint 4 pe scurt

Continuă același proiect cu stratul de servicii RESTful, urmând proiectele-model `msd.t3_c7`, `msd.t3_c8` și `msd.t3_c9`:

- **Serializare DTO Jackson**: adnotări `@JsonManagedReference` / `@JsonBackReference` cu nume distincte pe toate relațiile bidirecționale, `@JsonRootName`, `@JsonIgnoreProperties(ignoreUnknown = true)`, `@JsonAutoDetect` și `@JsonIgnore` pe getterele de validare `@AssertTrue`, plus record-uri DTO dedicate pentru cereri și răspunsuri REST.
- **Servicii REST-Resource (`/rest/data/**`)**: `RegistruCasaRESTDataController`, `PrognozaRESTDataController`, `PlatiRESTDataController` + mapare uniformă a erorilor în `RestExceptionHandler`.
- **Servicii REST-RPC Application Workflow (`/rest/service/**`)**: `CasierieWorkflowRESTController` (conectat la proxy-ul auditat AOP + verificare plafoane Legea nr. 70/2015), `PrognozaWorkflowRESTController` (CU1–CU4 + MAPE) și `PlatiServiceRESTController` (`/scadentar`).
- **Spring Data REST (`/data/**`)**: repository-urile principale expuse selectiv cu `@RepositoryRestResource` (`detection-strategy=annotated`) și `RestRepositoryConfig` pentru expunerea ID-urilor în HAL JSON.
- **Spring Security (RBAC + JPA)**: autentificare HTTP Basic peste `ViviasUser` (`ADMIN`, `CONTABIL`, `VANZATOR`) cu `BCryptPasswordEncoder` și reguli de separare a atribuțiilor / GDPR (vânzătorul este blocat pe rutele de Plăți și Prognoză, iar aprobările și ștergerile necesită `ADMIN`).

Detalii complete în [vivias.dam/README.md](vivias.dam/README.md).

## Tehnologii

Java 25, Spring Boot 4.1.1 (Web MVC, Data JPA, Data REST, Security), Hibernate 7, Jackson 3, Bean Validation,
Spring Events, Spring AOP, PostgreSQL, H2 (teste), JUnit 5.

## Rulare

Din folderul `vivias.dam`:

```bash
mvn test
```

Proiectul expune API-ul REST pe `http://localhost:8088/vivias` (la pornirea `SpringBootData_ViviasApplication`) și verifică întreaga logică prin suita JUnit 5
(227 de teste atomice în 20 de clase în `vivias.dam/src/test/java/org/vivias/tests`; suita `AllTests` pentru rulare din IDE).

## Echipa

- Tomsa Cosmin Mihai
- Mihai-Stefan Farcal
- Paula-Cristiana Cojocaru
- Dragos Iacob
