package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.vivias.application.rest.dto.CasierieDTOs;
import org.vivias.application.rest.dto.PrognozaDTOs;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPlataRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;
import org.vivias.infrastructure.IRegistruCasaAuditRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * Teste de integrare prin evenimente Spring intre cele 3 contexte:
 * Casierie -> Prognoza (ZiCasaInchisaEvent) si Prognoza -> Plati (RecomandariPlataEvent, PrognozaInvalidataEvent).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class Test7_CrossContextEvents {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@LocalServerPort
	private int port;

	@Autowired private IPrognozaRepository prognozaRepository;
	@Autowired private IRealizatZilnicRepository realizatRepository;
	@Autowired private IRegistruCasaRepository registruRepository;
	@Autowired private IRegistruCasaAuditRepository auditRepository;
	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IFacturaFurnizorRepository facturaRepository;
	@Autowired private IPlataRepository plataRepository;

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

	@JsonIgnoreProperties(ignoreUnknown = true)
	static class PlatiHalDTO {
		@JsonProperty("_embedded")
		public Embedded embedded;

		@JsonIgnoreProperties(ignoreUnknown = true)
		static class Embedded {
			public List<Plata> plati;
		}
	}

	private Long genereazaPrognoza(LocalDate start) {
		return restClient.post()
				.uri(baseRoot() + "/rest/service/prognoza/genereaza").headers(this::authContabil)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new PrognozaDTOs.GenereazaReq(start, start.plusDays(6), MetodaPrognoza.DOAR_OBLIGATII,
						new BigDecimal("10000"), new BigDecimal("3000")))
				.retrieve().body(Prognoza.class).getIdPrognoza();
	}

	// Inchiderea casei prin REST emite ZiCasaInchisaEvent si actualizeaza automat prognoza activa (IN_URMARIRE).
	@Test
	void casierieInchideZi_actualizeazaAutomatPrognozaActiva() {
		LocalDate zi = LocalDate.of(2044, 1, 4);
		Long idProg = genereazaPrognoza(zi);
		RegistruCasa r = new RegistruCasa(null, zi, Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(101, Suma.lei(300), Suma.lei(700)));
		Long idReg = registruRepository.save(r).getIdRegistru();
		try {
			restClient.post().uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", idProg)
					.headers(this::authContabil).retrieve().body(Prognoza.class);
			restClient.post().uri(baseRoot() + "/rest/service/casierie/registre/{id}/inchide", idReg)
					.headers(this::authVanzator).contentType(MediaType.APPLICATION_JSON)
					.body(new CasierieDTOs.InchidereReq(new BigDecimal("1200.00")))
					.retrieve().body(CasierieDTOs.StareResp.class);

			Prognoza actualizata = restClient.get()
					.uri(baseRoot() + "/rest/service/prognoza/{id}", idProg)
					.headers(this::authContabil).retrieve().body(Prognoza.class);
			assertEquals(StarePrognoza.IN_URMARIRE, actualizata.getStare());
			assertEquals(Suma.lei(1000), actualizata.getZile().get(0).getVanzariRealizate());
			assertTrue(actualizata.getZile().get(0).isIncompleta());
		} finally {
			prognozaRepository.deleteById(idProg);
			RealizatZilnic rz = realizatRepository.findByData(zi);
			if (rz != null)
				realizatRepository.delete(rz);
			auditRepository.deleteAll(auditRepository.findByIdRegistruOrderByIdAsc(idReg));
			registruRepository.deleteById(idReg);
		}
	}

	// Aprobarea prognozei emite RecomandariPlataEvent si creeaza automat plata PROPUSA in /data/plati.
	@Test
	void prognozaAproba_creeazaAutomatPlataPropusa() {
		LocalDate start = LocalDate.of(2044, 2, 1);
		Furnizor furnizor = furnizorRepository.save(
				new Furnizor(new CIF("RO4400018"), "Furnizor Event", new IBAN(IBAN_VALID), 30));
		FacturaFurnizor factura = facturaRepository.save(new FacturaFurnizor(furnizor.getIdPartener(), "FEV-1",
				start.minusDays(5), LocalDate.of(2044, 2, 4), Suma.lei(2000)));
		Long idProg = genereazaPrognoza(start);
		try {
			restClient.post().uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", idProg)
					.headers(this::authContabil).retrieve().body(Prognoza.class);

			PlatiHalDTO hal = restClient.get()
					.uri(baseRoot() + "/data/plati/search/byStare?stare=PROPUSA")
					.headers(this::authContabil).retrieve().body(PlatiHalDTO.class);
			Plata creata = hal.embedded.plati.stream()
					.filter(p -> factura.getIdFactura().equals(p.getIdFactura()))
					.findFirst().orElseThrow();
			assertEquals(idProg, creata.getIdPrognozaSursa());
			assertEquals(LocalDate.of(2044, 2, 3), creata.getDataPlatii());
		} finally {
			plataRepository.deleteAll(plataRepository.findByIdFactura(factura.getIdFactura()));
			prognozaRepository.deleteById(idProg);
			facturaRepository.deleteById(factura.getIdFactura());
			furnizorRepository.deleteById(furnizor.getIdPartener());
		}
	}

	// Invalidarea prognozei emite PrognozaInvalidataEvent si trece automat plata PROPUSA in ANULATA.
	@Test
	void prognozaInvalideaza_anuleazaAutomatPlatilePropuse() {
		LocalDate start = LocalDate.of(2044, 2, 29);
		Furnizor furnizor = furnizorRepository.save(
				new Furnizor(new CIF("RO4400026"), "Furnizor Invalidare", new IBAN(IBAN_VALID), 30));
		FacturaFurnizor factura = facturaRepository.save(new FacturaFurnizor(furnizor.getIdPartener(), "FEV-2",
				start.minusDays(5), LocalDate.of(2044, 3, 3), Suma.lei(1800)));
		Long idProg = genereazaPrognoza(start);
		try {
			restClient.post().uri(baseRoot() + "/rest/service/prognoza/{id}/aproba", idProg)
					.headers(this::authContabil).retrieve().body(Prognoza.class);
			restClient.post().uri(baseRoot() + "/rest/service/prognoza/{id}/invalideaza", idProg)
					.headers(this::authContabil).contentType(MediaType.APPLICATION_JSON)
					.body(new PrognozaDTOs.InvalideazaReq("Rectificare buget"))
					.retrieve().body(Prognoza.class);

			assertTrue(plataRepository.findByIdPrognozaSursaAndStare(idProg, StarePlata.PROPUSA).isEmpty());
			assertEquals(StarePlata.ANULATA, plataRepository.findByIdFactura(factura.getIdFactura()).get(0).getStare());
		} finally {
			plataRepository.deleteAll(plataRepository.findByIdFactura(factura.getIdFactura()));
			prognozaRepository.deleteById(idProg);
			facturaRepository.deleteById(factura.getIdFactura());
			furnizorRepository.deleteById(furnizor.getIdPartener());
		}
	}
}
