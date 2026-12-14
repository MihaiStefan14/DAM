package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;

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
import org.vivias.application.rest.dto.CasierieDTOs;
import org.vivias.application.rest.dto.PrognozaDTOs;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPlataRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRegistruCasaAuditRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * Teste REST esentiale pentru Casierie (/rest/data, /rest/service/casierie) si Prognoza (/rest/service/prognoza).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class Test5_CasierieAndPrognozaREST {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@LocalServerPort
	private int port;

	@Autowired private IRegistruCasaRepository registruRepository;
	@Autowired private IRegistruCasaAuditRepository auditRepository;
	@Autowired private IPrognozaRepository prognozaRepository;
	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IFacturaFurnizorRepository facturaRepository;
	@Autowired private IPlataRepository plataRepository;

	private final RestClient restClient = RestClient.create();

	private String baseRoot() {
		return "http://localhost:" + port + "/vivias";
	}

	private void authAdmin(HttpHeaders h) {
		h.setBasicAuth("admin", "admin123");
	}

	private void authVanzator(HttpHeaders h) {
		h.setBasicAuth("vanzator", "vanzator123");
	}

	private void authContabil(HttpHeaders h) {
		h.setBasicAuth("contabil", "contabil123");
	}

	private Prognoza genereazaPrognoza(LocalDate start) {
		return restClient.post()
				.uri(baseRoot() + "/rest/service/prognoza/genereaza").headers(this::authContabil)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new PrognozaDTOs.GenereazaReq(start, start.plusDays(6), MetodaPrognoza.DOAR_OBLIGATII,
						new BigDecimal("10000"), new BigDecimal("3000")))
				.retrieve().body(Prognoza.class);
	}

	// GET pe un ID inexistent returneaza 404 Not Found prin RestExceptionHandler.
	@Test
	void casierieDataRest_getInexistentReturneaza404() {
		HttpStatusCode status = restClient.get()
				.uri(baseRoot() + "/rest/data/registre/{id}", 9999999L).headers(this::authAdmin)
				.exchange((req, res) -> res.getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, status);
	}

	// Inchiderea registrului prin REST fara raport Z returneaza 409 Conflict.
	@Test
	void casierieWorkflowRest_inchidereFaraRaportZReturneaza409() {
		LocalDate data = LocalDate.of(2041, 2, 2);
		Long id = restClient.post()
				.uri(baseRoot() + "/rest/service/casierie/registre/initial").headers(this::authVanzator)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new CasierieDTOs.CreateRegistru(data, new BigDecimal("500.00"), Moneda.RON))
				.retrieve().body(CasierieDTOs.IdResp.class).id();
		try {
			HttpStatusCode status = restClient.post()
					.uri(baseRoot() + "/rest/service/casierie/registre/{id}/inchide", id)
					.headers(this::authVanzator).contentType(MediaType.APPLICATION_JSON)
					.body(new CasierieDTOs.InchidereReq(new BigDecimal("500.00")))
					.exchange((req, res) -> res.getStatusCode());
			assertEquals(HttpStatus.CONFLICT, status);
		} finally {
			auditRepository.deleteAll(auditRepository.findByIdRegistruOrderByIdAsc(id));
			registruRepository.deleteById(id);
		}
	}

	// Fluxul REST /genereaza -> /aproba serializat cu Jackson 3 si recomandare de plata T-1.
	@Test
	void prognozaRest_genereazaSiAprobaCuRecomandareTMinus1() {
		LocalDate start = LocalDate.of(2042, 6, 2);
		Furnizor furnizor = furnizorRepository.save(
				new Furnizor(new CIF("2000015"), "Furnizor Test T-1", new IBAN(IBAN_VALID), 30));
		FacturaFurnizor factura = facturaRepository.save(new FacturaFurnizor(furnizor.getIdPartener(), "F-REST-T1",
				start.minusDays(10), LocalDate.of(2042, 6, 5), Suma.lei(2000)));
		Long id = genereazaPrognoza(start).getIdPrognoza();
		try {
			Prognoza aprobata = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id).headers(this::authContabil)
					.retrieve().body(Prognoza.class);
			assertEquals(StarePrognoza.APROBATA, aprobata.getStare());
			assertEquals(LocalDate.of(2042, 6, 4), aprobata.getRecomandari().get(0).getDataRecomandata());
		} finally {
			plataRepository.deleteAll(plataRepository.findByIdFactura(factura.getIdFactura()));
			prognozaRepository.deleteById(id);
			facturaRepository.deleteById(factura.getIdFactura());
			furnizorRepository.deleteById(furnizor.getIdPartener());
		}
	}

	// Aprobarea prin REST a unei prognoze care se suprapune peste alta activa returneaza 409 Conflict.
	@Test
	void prognozaRest_suprapunereReturneaza409() {
		LocalDate start = LocalDate.of(2042, 7, 7);
		Long id1 = genereazaPrognoza(start).getIdPrognoza();
		Long id2 = genereazaPrognoza(start.plusDays(2)).getIdPrognoza();
		try {
			restClient.post().uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id1)
					.headers(this::authContabil).retrieve().body(Prognoza.class);
			HttpStatusCode conflict = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id2).headers(this::authContabil)
					.exchange((req, res) -> res.getStatusCode());
			assertEquals(HttpStatus.CONFLICT, conflict);
		} finally {
			prognozaRepository.deleteById(id2);
			prognozaRepository.deleteById(id1);
		}
	}
}
