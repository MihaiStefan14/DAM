package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.vivias.application.rest.dto.AprobarePlataRequestDTO;
import org.vivias.application.rest.dto.FacturaRequestDTO;
import org.vivias.application.rest.dto.FurnizorRequestDTO;
import org.vivias.application.rest.dto.GenereazaPrognozaRequestDTO;
import org.vivias.application.rest.dto.InchiderePrognozaResponseDTO;
import org.vivias.application.rest.dto.InvalideazaPrognozaRequestDTO;
import org.vivias.application.rest.dto.MonitorizareRezultatDTO;
import org.vivias.application.rest.dto.MonitorizeazaRealizatRequestDTO;
import org.vivias.application.rest.dto.PlataRequestDTO;
import org.vivias.application.rest.dto.SchimbaMetodaRequestDTO;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPlataRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;

/*
 * Teste REST pentru PrognozaWorkflowRESTController (/rest/service/prognoza)
 * si PlatiRESTDataController / PlatiServiceRESTController.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TestRest3_PrognozaAndPlatiREST {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@LocalServerPort
	private int port;

	@Autowired private IPrognozaRepository prognozaRepository;
	@Autowired private IRealizatZilnicRepository realizatRepository;
	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IFacturaFurnizorRepository facturaRepository;
	@Autowired private IPlataRepository plataRepository;

	private final RestClient restClient = RestClient.create();

	private String baseRoot() {
		return "http://localhost:" + port + "/vivias";
	}

	private void authContabil(HttpHeaders headers) {
		headers.setBasicAuth("contabil", "contabil123");
	}

	private void authAdmin(HttpHeaders headers) {
		headers.setBasicAuth("admin", "admin123");
	}

	private Prognoza genereaza(LocalDate start, LocalDate end, MetodaPrognoza metoda, BigDecimal soldInitial,
			BigDecimal soldMinim) {
		return restClient.post()
				.uri(baseRoot() + "/rest/service/prognoza/genereaza")
				.headers(this::authContabil)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new GenereazaPrognozaRequestDTO(start, end, metoda, soldInitial, soldMinim))
				.retrieve()
				.body(Prognoza.class);
	}

	private void seedIstoricMedieMobila(LocalDate panaLa, long card, long numerar) {
		LocalDate start = panaLa.minusWeeks(9);
		for (LocalDate d = start; !d.isAfter(panaLa); d = d.plusDays(1)) {
			if (realizatRepository.findByData(d) == null) {
				realizatRepository
						.save(new RealizatZilnic(d, Suma.lei(card), Suma.lei(numerar), SursaRealizat.IMPORT, null));
			}
		}
	}

	private void curataIstoric(LocalDate deLa, LocalDate panaLa) {
		for (LocalDate d = deLa; !d.isAfter(panaLa); d = d.plusDays(1)) {
			RealizatZilnic rz = realizatRepository.findByData(d);
			if (rz != null) {
				realizatRepository.delete(rz);
			}
		}
	}

	@Test
	void prognoza_genereazaDoarObligatiiReturneaza201CuZile() {
		LocalDate start = LocalDate.of(2042, 1, 6);
		LocalDate end = start.plusDays(6);
		Long id = null;
		try {
			ResponseEntity<Prognoza> resp = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/genereaza")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new GenereazaPrognozaRequestDTO(start, end, MetodaPrognoza.DOAR_OBLIGATII,
							new BigDecimal("10000"), new BigDecimal("2000")))
					.retrieve()
					.toEntity(Prognoza.class);

			assertEquals(HttpStatus.CREATED, resp.getStatusCode());
			assertNotNull(resp.getBody());
			id = resp.getBody().getIdPrognoza();
			assertEquals(StarePrognoza.CIORNA, resp.getBody().getStare());
			assertEquals(7, resp.getBody().getZile().size());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
		}
	}

	@Test
	void prognoza_schimbaMetodaInCiornaActualizeazaMetoda() {
		LocalDate start = LocalDate.of(2042, 3, 17);
		LocalDate end = start.plusDays(6);
		seedIstoricMedieMobila(start.minusDays(1), 400, 600);
		Long id = null;
		try {
			Prognoza p = genereaza(start, end, MetodaPrognoza.DOAR_OBLIGATII, new BigDecimal("5000"),
					new BigDecimal("1000"));
			id = p.getIdPrognoza();

			Prognoza actualizata = restClient.put()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/metoda", id)
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new SchimbaMetodaRequestDTO(MetodaPrognoza.MEDIE_MOBILA))
					.retrieve()
					.body(Prognoza.class);

			assertNotNull(actualizata);
			assertEquals(MetodaPrognoza.MEDIE_MOBILA, actualizata.getMetoda());
			assertEquals(Suma.lei(1000), actualizata.getZile().get(0).getVanzariEstimate());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
			curataIstoric(start.minusWeeks(9), start.minusDays(1));
		}
	}

	@Test
	void prognoza_aprobaGenereazaRecomandariPlataTMinus1() {
		LocalDate start = LocalDate.of(2042, 6, 2); // luni
		LocalDate end = start.plusDays(6);
		Furnizor furnizor = furnizorRepository.save(new Furnizor(new org.vivias.domain.plati.CIF("2000015"),
				"Furnizor Test T-1", new org.vivias.domain.plati.IBAN(IBAN_VALID), 30));
		FacturaFurnizor factura = facturaRepository.save(new FacturaFurnizor(furnizor.getIdPartener(), "F-REST-T1",
				start.minusDays(10), LocalDate.of(2042, 6, 5), Suma.lei(2000))); // joi
		Long id = null;
		try {
			Prognoza p = genereaza(start, end, MetodaPrognoza.DOAR_OBLIGATII, new BigDecimal("10000"),
					new BigDecimal("3000"));
			id = p.getIdPrognoza();

			Prognoza aprobata = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id)
					.headers(this::authContabil)
					.retrieve()
					.body(Prognoza.class);

			assertNotNull(aprobata);
			assertEquals(StarePrognoza.APROBATA, aprobata.getStare());
			assertEquals(1, aprobata.getRecomandari().size());
			assertEquals(LocalDate.of(2042, 6, 4), aprobata.getRecomandari().get(0).getDataRecomandata());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
			facturaRepository.deleteById(factura.getIdFactura());
			furnizorRepository.deleteById(furnizor.getIdPartener());
		}
	}

	@Test
	void prognoza_aprobareSuprapusaReturneaza409() {
		LocalDate start = LocalDate.of(2042, 7, 7);
		LocalDate end = start.plusDays(6);
		Long id1 = null;
		Long id2 = null;
		try {
			id1 = genereaza(start, end, MetodaPrognoza.DOAR_OBLIGATII, new BigDecimal("5000"), new BigDecimal("1000"))
					.getIdPrognoza();
			id2 = genereaza(start.plusDays(2), end.plusDays(2), MetodaPrognoza.DOAR_OBLIGATII,
					new BigDecimal("5000"), new BigDecimal("1000")).getIdPrognoza();

			restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id1)
					.headers(this::authContabil)
					.retrieve()
					.body(Prognoza.class);

			HttpStatusCode status = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id2)
					.headers(this::authContabil)
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.CONFLICT, status);
		} finally {
			if (id2 != null) {
				prognozaRepository.deleteById(id2);
			}
			if (id1 != null) {
				prognozaRepository.deleteById(id1);
			}
		}
	}

	@Test
	void prognoza_monitorizeazaRealizatTreceInUrmarireSiDetecteazaAbatere() {
		LocalDate start = LocalDate.of(2042, 8, 4);
		LocalDate end = start.plusDays(6);
		Long id = null;
		try {
			id = genereaza(start, end, MetodaPrognoza.DOAR_OBLIGATII, new BigDecimal("8000"), new BigDecimal("3000"))
					.getIdPrognoza();
			restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id)
					.headers(this::authContabil)
					.retrieve()
					.body(Prognoza.class);

			MonitorizareRezultatDTO rezultat = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/realizat")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new MonitorizeazaRealizatRequestDTO(start, new BigDecimal("100"), new BigDecimal("100"),
							new BigDecimal("1000"), new BigDecimal("1000"), UUID.randomUUID()))
					.retrieve()
					.body(MonitorizareRezultatDTO.class);

			assertNotNull(rezultat);
			assertTrue(rezultat.alertaAbatere());
			assertEquals(StarePrognoza.IN_URMARIRE, prognozaRepository.findById(id).orElseThrow().getStare());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
			curataIstoric(start, start);
		}
	}

	@Test
	void prognoza_monitorizeazaRealizatIdempotentPeEventSursaId() {
		LocalDate zi = LocalDate.of(2042, 9, 1);
		UUID evId = UUID.randomUUID();
		try {
			MonitorizeazaRealizatRequestDTO body = new MonitorizeazaRealizatRequestDTO(zi, new BigDecimal("200"),
					new BigDecimal("300"), new BigDecimal("1500"), null, evId);

			MonitorizareRezultatDTO r1 = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/realizat")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(body)
					.retrieve()
					.body(MonitorizareRezultatDTO.class);
			MonitorizareRezultatDTO r2 = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/realizat")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(body)
					.retrieve()
					.body(MonitorizareRezultatDTO.class);

			assertNotNull(r1);
			assertNotNull(r2);
			assertFalse(r2.alertaAbatere());
			assertNotNull(realizatRepository.findByData(zi));
		} finally {
			curataIstoric(zi, zi);
		}
	}

	@Test
	void prognoza_invalideazaTreceInInvalidata() {
		LocalDate start = LocalDate.of(2042, 10, 6);
		LocalDate end = start.plusDays(6);
		Long id = null;
		try {
			id = genereaza(start, end, MetodaPrognoza.DOAR_OBLIGATII, new BigDecimal("5000"), new BigDecimal("1000"))
					.getIdPrognoza();
			restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id)
					.headers(this::authContabil)
					.retrieve()
					.body(Prognoza.class);

			Prognoza invalidata = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/invalideaza", id)
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new InvalideazaPrognozaRequestDTO("Facturi neprevazute"))
					.retrieve()
					.body(Prognoza.class);

			assertNotNull(invalidata);
			assertEquals(StarePrognoza.INVALIDATA, invalidata.getStare());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
		}
	}

	@Test
	void prognoza_inchideCalculeazaMapeSiTreceInInchisa() {
		LocalDate start = LocalDate.of(2042, 12, 1);
		LocalDate end = start.plusDays(6);
		seedIstoricMedieMobila(start.minusDays(1), 500, 500);
		Long id = null;
		try {
			id = genereaza(start, end, MetodaPrognoza.MEDIE_MOBILA, new BigDecimal("5000"), new BigDecimal("1000"))
					.getIdPrognoza();
			restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", id)
					.headers(this::authContabil)
					.retrieve()
					.body(Prognoza.class);

			restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/realizat")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new MonitorizeazaRealizatRequestDTO(end, new BigDecimal("500"), new BigDecimal("500"),
							new BigDecimal("6000"), new BigDecimal("2000"), UUID.randomUUID()))
					.retrieve()
					.body(MonitorizareRezultatDTO.class);

			InchiderePrognozaResponseDTO resp = restClient.post()
					.uri(baseRoot() + "/rest/service/prognoza/{id}/inchide", id)
					.headers(this::authContabil)
					.retrieve()
					.body(InchiderePrognozaResponseDTO.class);

			assertNotNull(resp);
			assertEquals(StarePrognoza.INCHISA, resp.stare());
			assertNotNull(resp.mape());
		} finally {
			if (id != null) {
				prognozaRepository.deleteById(id);
			}
			curataIstoric(start.minusWeeks(9), end);
		}
	}

	@Test
	void plati_crudFurnizorFacturaSiScadentarREST() {
		Long furnizorId = null;
		Long facturaId = null;
		try {
			Furnizor furnizor = restClient.post()
					.uri(baseRoot() + "/rest/data/furnizori")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new FurnizorRequestDTO("RO3000013", "Distribuitor Sud", IBAN_VALID, 30))
					.retrieve()
					.body(Furnizor.class);
			assertNotNull(furnizor);
			furnizorId = furnizor.getIdPartener();

			LocalDate scadenta = LocalDate.of(2042, 11, 12);
			FacturaFurnizor factura = restClient.post()
					.uri(baseRoot() + "/rest/data/facturi")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new FacturaRequestDTO(furnizorId, "FC-2042-1", scadenta.minusDays(15), scadenta,
							new BigDecimal("1450.00"), Moneda.RON))
					.retrieve()
					.body(FacturaFurnizor.class);
			assertNotNull(factura);
			facturaId = factura.getIdFactura();

			Scadenta[] scadente = restClient.get()
					.uri(baseRoot() + "/rest/service/plati/scadentar?inceput=2042-11-10&sfarsit=2042-11-16")
					.headers(this::authContabil)
					.retrieve()
					.body(Scadenta[].class);

			assertNotNull(scadente);
			assertEquals(1, scadente.length);
			assertEquals(facturaId, scadente[0].idFactura());
		} finally {
			if (facturaId != null) {
				facturaRepository.deleteById(facturaId);
			}
			if (furnizorId != null) {
				furnizorRepository.deleteById(furnizorId);
			}
		}
	}

	@Test
	void plati_propuneSiAprobaPlataBancara() {
		Long plataId = null;
		try {
			Plata propusa = restClient.post()
					.uri(baseRoot() + "/rest/data/plati")
					.headers(this::authContabil)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new PlataRequestDTO(null, "Chirie Mall", IBAN_VALID, new BigDecimal("4500.00"), Moneda.RON,
							LocalDate.of(2042, 11, 20)))
					.retrieve()
					.body(Plata.class);
			assertNotNull(propusa);
			plataId = propusa.getIdPlata();
			assertEquals(StarePlata.PROPUSA, propusa.getStare());

			Plata aprobata = restClient.post()
					.uri(baseRoot() + "/rest/data/plati/{id}/aproba", plataId)
					.headers(this::authAdmin)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new AprobarePlataRequestDTO(1L))
					.retrieve()
					.body(Plata.class);

			assertNotNull(aprobata);
			assertEquals(StarePlata.APROBATA, aprobata.getStare());
			assertEquals(1L, aprobata.getAprobataDe());
		} finally {
			if (plataId != null) {
				plataRepository.deleteById(plataId);
			}
		}
	}
}
