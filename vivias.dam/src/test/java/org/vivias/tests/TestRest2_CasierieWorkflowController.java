package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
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
import org.vivias.application.rest.dto.IdResponseDTO;
import org.vivias.application.rest.dto.InchidereZiRequestDTO;
import org.vivias.application.rest.dto.JustificareDiferentaRequestDTO;
import org.vivias.application.rest.dto.OperatiuneCasaRequestDTO;
import org.vivias.application.rest.dto.OperatiuneIdDTO;
import org.vivias.application.rest.dto.RaportZRequestDTO;
import org.vivias.application.rest.dto.RegistruCasaCreateDTO;
import org.vivias.application.rest.dto.StareRegistruDTO;
import org.vivias.application.rest.dto.VerificarePlataPlafonRequestDTO;
import org.vivias.application.rest.dto.VerificareSoldPlafonRequestDTO;
import org.vivias.application.rest.dto.VerificareSoldPlafonResponseDTO;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaAuditView;
import org.vivias.domain.casierie.RegistruCasaAuditView.EOperatiuneCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipDiferenta;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IRegistruCasaAuditRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * Teste REST-RPC pentru CasierieWorkflowRESTController (/rest/service/casierie).
 * Fiecare @Test verifica o singura actiune de workflow / audit / plafon, complet izolat.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TestRest2_CasierieWorkflowController {

	@LocalServerPort
	private int port;

	@Autowired
	private IRegistruCasaRepository registruRepository;

	@Autowired
	private IRegistruCasaAuditRepository auditRepository;

	private final RestClient restClient = RestClient.create();

	private String baseUrl() {
		return "http://localhost:" + port + "/vivias/rest/service/casierie";
	}

	private void authAdmin(HttpHeaders headers) {
		headers.setBasicAuth("admin", "admin123");
	}

	private void authVanzator(HttpHeaders headers) {
		headers.setBasicAuth("vanzator", "vanzator123");
	}

	private Long deschideInitial(LocalDate data, BigDecimal sold) {
		IdResponseDTO resp = restClient.post()
				.uri(baseUrl() + "/registre/initial")
				.headers(this::authVanzator)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new RegistruCasaCreateDTO(data, sold, Moneda.RON))
				.retrieve()
				.body(IdResponseDTO.class);
		assertNotNull(resp);
		return resp.id();
	}

	private void ataseazaRaportZ(Long id, int numar, BigDecimal card, BigDecimal numerar) {
		restClient.post()
				.uri(baseUrl() + "/registre/{id}/raport-z", id)
				.headers(this::authVanzator)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new RaportZRequestDTO(numar, card, numerar))
				.retrieve()
				.body(Suma.class);
	}

	private void curata(LocalDate... date) {
		for (LocalDate d : date) {
			RegistruCasa r = registruRepository.findByData(d);
			if (r != null) {
				Long id = r.getIdRegistru();
				List<RegistruCasaAuditView> audituri = auditRepository.findByIdRegistruOrderByIdAsc(id);
				auditRepository.deleteAll(audituri);
				registruRepository.deleteById(id);
			}
		}
	}

	@Test
	void deschideInitial_creeazaRegistruSiAuditeazaAOP() {
		LocalDate data = LocalDate.of(2041, 2, 1);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));
			assertNotNull(id);

			RegistruCasaAuditView[] audit = restClient.get()
					.uri(baseUrl() + "/registre/{id}/audit", id)
					.headers(this::authVanzator)
					.retrieve()
					.body(RegistruCasaAuditView[].class);

			assertNotNull(audit);
			assertEquals(1, audit.length);
			assertEquals(EOperatiuneCasa.REGISTRU_DESCHIS, audit[0].getOperatiune());
		} finally {
			curata(data);
		}
	}

	@Test
	void deschideZiUrmatoare_preiaSoldulFinalAlZileiInchise() {
		LocalDate d1 = LocalDate.of(2041, 2, 2);
		LocalDate d2 = LocalDate.of(2041, 2, 3);
		try {
			Long id1 = deschideInitial(d1, new BigDecimal("500.00"));
			ataseazaRaportZ(id1, 1, new BigDecimal("100.00"), new BigDecimal("300.00"));
			restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id1)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("800.00")))
					.retrieve()
					.body(StareRegistruDTO.class);

			IdResponseDTO resp2 = restClient.post()
					.uri(baseUrl() + "/registre/deschide?data=" + d2)
					.headers(this::authVanzator)
					.retrieve()
					.body(IdResponseDTO.class);

			assertNotNull(resp2);
			RegistruCasa r2 = registruRepository.findById(resp2.id()).orElseThrow();
			assertEquals(Suma.lei(800), r2.getSoldDeschidere());
		} finally {
			curata(d2, d1);
		}
	}

	@Test
	void ataseazaRaportZ_actualizeazaSoldulScriptic() {
		LocalDate data = LocalDate.of(2041, 2, 4);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));

			Suma soldScriptic = restClient.post()
					.uri(baseUrl() + "/registre/{id}/raport-z", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new RaportZRequestDTO(12, new BigDecimal("200.00"), new BigDecimal("350.00")))
					.retrieve()
					.body(Suma.class);

			assertEquals(Suma.lei(850), soldScriptic);
		} finally {
			curata(data);
		}
	}

	@Test
	void inregistreazaOperatiune_adaugaOperatiuneInRegistru() {
		LocalDate data = LocalDate.of(2041, 2, 5);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));

			OperatiuneIdDTO resp = restClient.post()
					.uri(baseUrl() + "/registre/{id}/operatiuni", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new OperatiuneCasaRequestDTO(TipOperatiune.DEPUNERE, new BigDecimal("200.00"),
							"Foaie 101"))
					.retrieve()
					.body(OperatiuneIdDTO.class);

			assertNotNull(resp);
			assertEquals(1, resp.operatiuneId());
			assertEquals(Suma.lei(300), registruRepository.findById(id).orElseThrow().calculeazaSoldScriptic());
		} finally {
			curata(data);
		}
	}

	@Test
	void inchideZi_faraDiferenteTreceInInchis() {
		LocalDate data = LocalDate.of(2041, 2, 6);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));
			ataseazaRaportZ(id, 15, new BigDecimal("120.00"), new BigDecimal("250.00"));

			StareRegistruDTO resp = restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("750.00")))
					.retrieve()
					.body(StareRegistruDTO.class);

			assertNotNull(resp);
			assertEquals(StareRegistru.INCHIS, resp.stare());
		} finally {
			curata(data);
		}
	}

	@Test
	void inchideZi_faraRaportZReturneaza409() {
		LocalDate data = LocalDate.of(2041, 2, 7);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));

			HttpStatusCode status = restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("500.00")))
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.CONFLICT, status);
		} finally {
			curata(data);
		}
	}

	@Test
	void inchideZi_cuDiferentaTreceInCuDiferente() {
		LocalDate data = LocalDate.of(2041, 2, 8);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));
			ataseazaRaportZ(id, 18, new BigDecimal("100.00"), new BigDecimal("200.00"));

			StareRegistruDTO resp = restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("680.00")))
					.retrieve()
					.body(StareRegistruDTO.class);

			assertNotNull(resp);
			assertEquals(StareRegistru.CU_DIFERENTE, resp.stare());
		} finally {
			curata(data);
		}
	}

	@Test
	void justificaSiAprobaRegularizare_finalizeazaZiuaCuAuditComplet() {
		LocalDate data = LocalDate.of(2041, 2, 9);
		try {
			Long id = deschideInitial(data, new BigDecimal("500.00"));
			ataseazaRaportZ(id, 19, new BigDecimal("100.00"), new BigDecimal("200.00"));
			restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("690.00")))
					.retrieve()
					.body(StareRegistruDTO.class);

			StareRegistruDTO dupaJust = restClient.post()
					.uri(baseUrl() + "/registre/{id}/justifica", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new JustificareDiferentaRequestDTO("Rest gresit 10 lei"))
					.retrieve()
					.body(StareRegistruDTO.class);
			assertEquals(StareRegistru.CU_DIFERENTE, dupaJust.stare());

			StareRegistruDTO dupaAprobare = restClient.post()
					.uri(baseUrl() + "/registre/{id}/aproba-regularizare", id)
					.headers(this::authAdmin)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new AprobareRegularizareRequestDTO(1L))
					.retrieve()
					.body(StareRegistruDTO.class);
			assertEquals(StareRegistru.INCHIS, dupaAprobare.stare());

			RegistruCasaAuditView[] audit = restClient.get()
					.uri(baseUrl() + "/registre/{id}/audit", id)
					.headers(this::authAdmin)
					.retrieve()
					.body(RegistruCasaAuditView[].class);
			List<EOperatiuneCasa> ops = Arrays.stream(audit).map(RegistruCasaAuditView::getOperatiune).toList();
			assertTrue(ops.contains(EOperatiuneCasa.DIFERENTA_JUSTIFICATA));
			assertTrue(ops.contains(EOperatiuneCasa.DIFERENTA_REGULARIZATA));
			assertTrue(ops.contains(EOperatiuneCasa.ZI_INCHISA));
		} finally {
			curata(data);
		}
	}

	@Test
	void getSumar_returneazaRegistruCasaSumarViewComplet() {
		LocalDate data = LocalDate.of(2041, 2, 10);
		try {
			Long id = deschideInitial(data, new BigDecimal("1000.00"));
			ataseazaRaportZ(id, 20, new BigDecimal("400.00"), new BigDecimal("1500.00"));
			restClient.post()
					.uri(baseUrl() + "/registre/{id}/inchide", id)
					.headers(this::authVanzator)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InchidereZiRequestDTO(new BigDecimal("2500.00")))
					.retrieve()
					.body(StareRegistruDTO.class);

			RegistruCasaSumarView sumar = restClient.get()
					.uri(baseUrl() + "/registre/{id}/sumar", id)
					.headers(this::authVanzator)
					.retrieve()
					.body(RegistruCasaSumarView.class);

			assertNotNull(sumar);
			assertEquals(StareRegistru.INCHIS, sumar.getStare());
			assertEquals(Suma.lei(2500), sumar.getSoldScriptic());
			assertEquals(TipDiferenta.ZERO, sumar.getDiferentaTip());
			assertEquals(Suma.lei(500), sumar.getPropunereDepunere());
		} finally {
			curata(data);
		}
	}

	@Test
	void verificaPlafoane_semnaleazaDepasireLegea70SiSumaDeDepus() {
		RezultatVerificare rPlata = restClient.post()
				.uri(baseUrl() + "/plafoane/verifica-plata")
				.headers(this::authVanzator)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new VerificarePlataPlafonRequestDTO(new BigDecimal("6000.00"), BigDecimal.ZERO,
						BigDecimal.ZERO))
				.retrieve()
				.body(RezultatVerificare.class);

		assertNotNull(rPlata);
		assertFalse(rPlata.permisa());
		assertEquals(Suma.lei(5000), rPlata.maximNumerar());

		VerificareSoldPlafonResponseDTO rSold = restClient.post()
				.uri(baseUrl() + "/plafoane/verifica-sold")
				.headers(this::authVanzator)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new VerificareSoldPlafonRequestDTO(new BigDecimal("2650.00")))
				.retrieve()
				.body(VerificareSoldPlafonResponseDTO.class);

		assertNotNull(rSold);
		assertTrue(rSold.permisa());
		assertEquals(Suma.lei(650), rSold.sumaDeDepus());
	}
}
