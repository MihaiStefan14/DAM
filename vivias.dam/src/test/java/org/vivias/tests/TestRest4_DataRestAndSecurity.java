package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.vivias.application.rest.dto.AprobareRegularizareRequestDTO;
import org.vivias.application.rest.dto.GenereazaPrognozaRequestDTO;
import org.vivias.application.rest.dto.InchidereZiRequestDTO;
import org.vivias.application.rest.dto.JustificareDiferentaRequestDTO;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * Teste pentru Spring Data REST (/data) si Spring Security (autentificare + RBAC pe roluri APOO).
 * Fiecare @Test verifica o singura regula concreta si ruleaza complet independent.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TestRest4_DataRestAndSecurity {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@LocalServerPort
	private int port;

	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IRegistruCasaRepository registruRepository;
	@Autowired private IPrognozaRepository prognozaRepository;

	private final RestClient restClient = RestClient.create();

	private String baseRoot() {
		return "http://localhost:" + port + "/vivias";
	}

	private void authAdmin(HttpHeaders headers) {
		headers.setBasicAuth("admin", "admin123");
	}

	private void authContabil(HttpHeaders headers) {
		headers.setBasicAuth("contabil", "contabil123");
	}

	private void authVanzator(HttpHeaders headers) {
		headers.setBasicAuth("vanzator", "vanzator123");
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	static class FurnizoriHalDTO {
		@JsonProperty("_embedded")
		public Embedded embedded;

		@JsonIgnoreProperties(ignoreUnknown = true)
		static class Embedded {
			public List<Furnizor> furnizori;
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	static class RegistreHalDTO {
		@JsonProperty("_embedded")
		public Embedded embedded;

		@JsonIgnoreProperties(ignoreUnknown = true)
		static class Embedded {
			public List<RegistruCasa> registre;
		}
	}

	@Test
	void dataRest_listeazaFurnizoriInFormatHALCuIdExpus() {
		Furnizor f = furnizorRepository.save(new Furnizor(new CIF("RO4000011"), "Furnizor HAL",
				new IBAN(IBAN_VALID), 14));
		try {
			FurnizoriHalDTO hal = restClient.get()
					.uri(baseRoot() + "/data/furnizori")
					.headers(this::authContabil)
					.retrieve()
					.body(FurnizoriHalDTO.class);

			assertNotNull(hal);
			assertNotNull(hal.embedded);
			assertTrue(hal.embedded.furnizori.stream()
					.anyMatch(item -> f.getIdPartener().equals(item.getIdPartener())
							&& "Furnizor HAL".equals(item.getDenumire())));
		} finally {
			furnizorRepository.deleteById(f.getIdPartener());
		}
	}

	@Test
	void dataRest_cautaFurnizorDupaCifPrinSearchEndpoint() {
		Furnizor f = furnizorRepository.save(new Furnizor(new CIF("RO4000011"), "Furnizor Search CIF",
				new IBAN(IBAN_VALID), 30));
		try {
			Furnizor gasit = restClient.get()
					.uri(baseRoot() + "/data/furnizori/search/byCif?cif=4000011")
					.headers(this::authContabil)
					.retrieve()
					.body(Furnizor.class);

			assertNotNull(gasit);
			assertEquals(f.getIdPartener(), gasit.getIdPartener());
			assertEquals("4000011", gasit.getCif().getValoare());
		} finally {
			furnizorRepository.deleteById(f.getIdPartener());
		}
	}

	@Test
	void dataRest_listeazaRegistreCasaCuOperatiuniFaraCicluJson() {
		LocalDate data = LocalDate.of(2043, 1, 10);
		RegistruCasa r = new RegistruCasa(null, data, Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(77, Suma.lei(100), Suma.lei(200)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Avans delegatie");
		r = registruRepository.save(r);
		try {
			RegistreHalDTO hal = restClient.get()
					.uri(baseRoot() + "/data/registre")
					.headers(this::authVanzator)
					.retrieve()
					.body(RegistreHalDTO.class);

			assertNotNull(hal);
			assertNotNull(hal.embedded);
			Long id = r.getIdRegistru();
			RegistruCasa extras = hal.embedded.registre.stream()
					.filter(item -> id.equals(item.getIdRegistru()))
					.findFirst()
					.orElseThrow();
			assertEquals(2, extras.getOperatii().size());
		} finally {
			registruRepository.deleteById(r.getIdRegistru());
		}
	}

	@Test
	void security_cerereNeautentificataReturneaza401() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/registre")
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.UNAUTHORIZED, status);
	}

	@Test
	void security_parolaGresitaReturneaza401() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/registre")
				.headers(h -> h.setBasicAuth("admin", "parola-gresita"))
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.UNAUTHORIZED, status);
	}

	@Test
	void security_vanzatorPoateAccesaCasierie() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/registre")
				.headers(this::authVanzator)
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.OK, status);
	}

	@Test
	void security_vanzatorBlocatLaPlatiGDPRReturneaza403() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/furnizori")
				.headers(this::authVanzator)
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.FORBIDDEN, status);
	}

	@Test
	void security_vanzatorBlocatLaPrognozaReturneaza403() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/prognoze")
				.headers(this::authVanzator)
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.FORBIDDEN, status);
	}

	@Test
	void security_vanzatorNuPoateAprobaRegularizareReturneaza403() {
		LocalDate data = LocalDate.of(2043, 1, 15);
		RegistruCasa r = new RegistruCasa(null, data, Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(88, Suma.lei(100), Suma.lei(200)));
		r.incepeInchiderea();
		r.introduceSoldFaptic(Suma.lei(690));
		r.justificaDiferenta("Lipsa 10 lei");
		r = registruRepository.save(r);
		try {
			HttpStatusCode status = restClient.post()
					.uri(baseRoot() + "/rest/service/casierie/registre/{id}/aproba-regularizare",
							r.getIdRegistru())
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new AprobareRegularizareRequestDTO(2L))
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.FORBIDDEN, status);
		} finally {
			registruRepository.deleteById(r.getIdRegistru());
		}
	}

	@Test
	void security_contabilPoateAccesaPrognozaSiScadentar() {
		LocalDate start = LocalDate.of(2043, 2, 2);
		LocalDate end = start.plusDays(6);
		Long prognozaId = null;
		try {
			Prognoza creata = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/genereaza")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new GenereazaPrognozaRequestDTO(start, end, MetodaPrognoza.DOAR_OBLIGATII,
							new BigDecimal("4000"), new BigDecimal("1000")))
					.retrieve()
					.body(Prognoza.class);
			assertNotNull(creata);
			prognozaId = creata.getIdPrognoza();

			HttpStatusCode statusScadentar = restClient.get()
					.uri(baseRoot() + "/rest/service/plati/scadentar?inceput=2043-02-02&sfarsit=2043-02-08")
					.headers(this::authContabil)
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.OK, statusScadentar);
		} finally {
			if (prognozaId != null) {
				prognozaRepository.deleteById(prognozaId);
			}
		}
	}

	@Test
	void security_contabilNuPoateStergeRegistruReturneaza403() {
		LocalDate data = LocalDate.of(2043, 1, 20);
		RegistruCasa r = registruRepository.save(new RegistruCasa(null, data, Suma.lei(200)));
		try {
			HttpStatusCode status = restClient.delete()
					.uri(baseRoot() + "/rest/data/registre/{id}", r.getIdRegistru())
					.headers(this::authContabil)
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.FORBIDDEN, status);
			assertFalse(registruRepository.findById(r.getIdRegistru()).isEmpty());
		} finally {
			registruRepository.deleteById(r.getIdRegistru());
		}
	}
}
