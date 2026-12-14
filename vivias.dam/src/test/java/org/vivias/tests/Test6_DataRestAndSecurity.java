package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.vivias.application.rest.dto.CasierieDTOs;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * Teste pentru Spring Data REST HAL (/data/**) si Spring Security (401, 403 RBAC/GDPR).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class Test6_DataRestAndSecurity {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@LocalServerPort
	private int port;

	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IRegistruCasaRepository registruRepository;

	private final RestClient restClient = RestClient.create();

	private String baseRoot() {
		return "http://localhost:" + port + "/vivias";
	}

	private void authContabil(HttpHeaders h) {
		h.setBasicAuth("contabil", "contabil123");
	}

	private void authVanzator(HttpHeaders h) {
		h.setBasicAuth("vanzator", "vanzator123");
	}

	// Data REST (/data/**) expune ID-ul entitatii, functioneaza fara ciclu JSON si raspunde la /search/byCif.
	@Test
	void dataRest_halExpuneIdSiFaraCicluJson() {
		RegistruCasa r = new RegistruCasa(null, LocalDate.of(2043, 1, 10), Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(77, Suma.lei(100), Suma.lei(200)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Avans delegatie");
		r = registruRepository.save(r);
		Furnizor f = furnizorRepository.save(
				new Furnizor(new CIF("RO4000011"), "Furnizor HAL", new IBAN(IBAN_VALID), 14));
		try {
			RegistruCasa extras = restClient.get()
					.uri(baseRoot() + "/data/registre/search/byData?data=2043-01-10").headers(this::authVanzator)
					.retrieve().body(RegistruCasa.class);
			assertEquals(r.getIdRegistru(), extras.getIdRegistru());
			assertEquals(2, extras.getOperatii().size());

			Furnizor gasit = restClient.get()
					.uri(baseRoot() + "/data/furnizori/search/byCif?cif=4000011").headers(this::authContabil)
					.retrieve().body(Furnizor.class);
			assertEquals(f.getIdPartener(), gasit.getIdPartener());
		} finally {
			furnizorRepository.deleteById(f.getIdPartener());
			registruRepository.deleteById(r.getIdRegistru());
		}
	}

	// Cererile neautentificate sau cu parola gresita primesc 401 Unauthorized.
	@Test
	void security_neautentificatReturneaza401() {
		assertEquals(HttpStatus.UNAUTHORIZED, restClient.get()
				.uri(baseRoot() + "/rest/data/registre").exchange((req, res) -> res.getStatusCode()));
		assertEquals(HttpStatus.UNAUTHORIZED, restClient.get()
				.uri(baseRoot() + "/rest/data/registre")
				.headers(h -> h.setBasicAuth("admin", "gresita"))
				.exchange((req, res) -> res.getStatusCode()));
	}

	// Rolul VANZATOR primeste 403 Forbidden pe GDPR (/data/furnizori), Prognoza si aprobari ADMIN.
	@Test
	void security_vanzatorBlocat403LaFurnizoriGDPRSiAprobareAdmin() {
		RegistruCasa r = new RegistruCasa(null, LocalDate.of(2043, 1, 15), Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(88, Suma.lei(100), Suma.lei(200)));
		r.incepeInchiderea();
		r.introduceSoldFaptic(Suma.lei(690));
		r.justificaDiferenta("Lipsa 10 lei");
		r = registruRepository.save(r);
		try {
			assertEquals(HttpStatus.FORBIDDEN, restClient.get()
					.uri(baseRoot() + "/data/furnizori").headers(this::authVanzator)
					.exchange((req, res) -> res.getStatusCode()));
			assertEquals(HttpStatus.FORBIDDEN, restClient.get()
					.uri(baseRoot() + "/data/prognoze").headers(this::authVanzator)
					.exchange((req, res) -> res.getStatusCode()));
			assertEquals(HttpStatus.FORBIDDEN, restClient.post()
					.uri(baseRoot() + "/rest/service/casierie/registre/{id}/aproba-regularizare", r.getIdRegistru())
					.headers(this::authVanzator).contentType(MediaType.APPLICATION_JSON)
					.body(new CasierieDTOs.AprobareReq(2L))
					.exchange((req, res) -> res.getStatusCode()));
		} finally {
			registruRepository.deleteById(r.getIdRegistru());
		}
	}

	// Rolul CONTABIL nu poate sterge registre nici pe controllerul REST, nici prin Data REST (403 Forbidden).
	@Test
	void security_contabilBlocat403LaDeleteRestSiDataRest() {
		RegistruCasa r = registruRepository.save(new RegistruCasa(null, LocalDate.of(2043, 1, 20), Suma.lei(200)));
		try {
			assertEquals(HttpStatus.FORBIDDEN, restClient.delete()
					.uri(baseRoot() + "/rest/data/registre/{id}", r.getIdRegistru())
					.headers(this::authContabil).exchange((req, res) -> res.getStatusCode()));
			assertEquals(HttpStatus.FORBIDDEN, restClient.delete()
					.uri(baseRoot() + "/data/registre/{id}", r.getIdRegistru())
					.headers(this::authContabil).exchange((req, res) -> res.getStatusCode()));
			assertNotNull(registruRepository.findById(r.getIdRegistru()).orElse(null));
		} finally {
			registruRepository.deleteById(r.getIdRegistru());
		}
	}
}
