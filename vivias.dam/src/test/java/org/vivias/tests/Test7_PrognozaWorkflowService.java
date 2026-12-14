package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPrognozaBusinessWorkflowService;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.prognoza.AbatereDepasitaEvent;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.IstoricInsuficientException;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.PragAbatere;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.PrognozaInvalidataEvent;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.RecomandariPlataEvent;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;

/*
 * WORKFLOW Business Service Tests pentru contextul central Prognoza trezoreriei.
 * Fiecare @Test verifica o singura operatie CU1-CU4, izolat prin @Transactional.
 */
@SpringBootTest
@Transactional
@RecordApplicationEvents
public class Test7_PrognozaWorkflowService {

	@Autowired
	private IPrognozaBusinessWorkflowService prognozaService;

	@Autowired
	private IPrognozaRepository prognozaRepository;

	@Autowired
	private IRealizatZilnicRepository realizatRepository;

	@Autowired
	private IFacturaFurnizorRepository facturaRepository;

	@Autowired
	private ApplicationEvents applicationEvents;

	private void seedIstoricMedieMobila(LocalDate panaLa, long card, long numerar) {
		LocalDate start = panaLa.minusWeeks(9);
		for (LocalDate d = start; !d.isAfter(panaLa); d = d.plusDays(1))
			realizatRepository.save(new RealizatZilnic(d, Suma.lei(card), Suma.lei(numerar), SursaRealizat.IMPORT, null));
	}

	@Test
	void genereazaPrognoza_doarObligatii_preiaScadenteleDinPlatiSiSalveazaCiorna() {
		Perioada perioada = new Perioada(LocalDate.of(2036, 1, 5), LocalDate.of(2036, 1, 11));
		facturaRepository.save(new FacturaFurnizor(10L, "F-900", LocalDate.of(2036, 1, 2),
				LocalDate.of(2036, 1, 8), Suma.lei(3000)));

		Long id = prognozaService.genereazaPrognoza(perioada, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(10000), Suma.lei(5000));

		Prognoza salvata = prognozaService.getPrognoza(id);
		assertEquals(StarePrognoza.CIORNA, salvata.getStare());
		assertEquals(Suma.lei(7000), salvata.getZile().get(6).getSoldEstimat());
	}

	@Test
	void genereazaPrognoza_medieMobila_folosesteIstoriculPersistat() {
		LocalDate start = LocalDate.of(2036, 3, 3);
		seedIstoricMedieMobila(start.minusDays(1), 400, 600);
		Perioada perioada = new Perioada(start, start.plusDays(6));

		Long id = prognozaService.genereazaPrognoza(perioada, MetodaPrognoza.MEDIE_MOBILA,
				Suma.lei(5000), Suma.lei(1000), List.of());

		assertEquals(Suma.lei(1000), prognozaService.getPrognoza(id).getZile().get(0).getVanzariEstimate());
	}

	@Test
	void genereazaPrognoza_sezonalitate_refuzaIstoricInsuficient() {
		LocalDate start = LocalDate.of(2036, 5, 1);
		seedIstoricMedieMobila(start.minusDays(1), 400, 600);
		Perioada perioada = new Perioada(start, start.plusDays(6));

		assertThrows(IstoricInsuficientException.class, () -> prognozaService.genereazaPrognoza(
				perioada, MetodaPrognoza.SEZONALITATE, Suma.lei(5000), Suma.lei(1000), List.of()));
	}

	@Test
	void schimbaMetoda_peCiorna_recalculeazaEstimariSiSolduri() {
		LocalDate start = LocalDate.of(2036, 7, 7);
		seedIstoricMedieMobila(start.minusDays(1), 0, 1000);
		Perioada perioada = new Perioada(start, start.plusDays(6));

		Long id = prognozaService.genereazaPrognoza(perioada, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(2000), Suma.lei(1000), List.of());
		prognozaService.schimbaMetoda(id, MetodaPrognoza.MEDIE_MOBILA);

		Prognoza actualizata = prognozaService.getPrognoza(id);
		assertEquals(MetodaPrognoza.MEDIE_MOBILA, actualizata.getMetoda());
		assertEquals(Suma.lei(9000), actualizata.getZile().get(6).getSoldEstimat());
	}

	@Test
	void aprobaPrognoza_salveazaRecomandariSiPublicaEveniment() {
		Perioada perioada = new Perioada(LocalDate.of(2036, 8, 4), LocalDate.of(2036, 8, 10));
		List<Scadenta> scadente = List.of(
				new Scadenta(501L, TipScadenta.FACTURA, Suma.lei(2000), LocalDate.of(2036, 8, 7)));
		Long id = prognozaService.genereazaPrognoza(perioada, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(10000), Suma.lei(5000), scadente);

		StarePrognoza stare = prognozaService.aprobaPrognoza(id, scadente);

		assertEquals(StarePrognoza.APROBATA, stare);
		assertEquals(LocalDate.of(2036, 8, 6),
				prognozaService.getPrognoza(id).getRecomandari().get(0).getDataRecomandata());
		assertEquals(1, applicationEvents.stream(RecomandariPlataEvent.class).count());
	}

	@Test
	void aprobaPrognoza_refuzaSuprapunereaCuAltaPrognozaActiva() {
		Perioada p1 = new Perioada(LocalDate.of(2036, 9, 1), LocalDate.of(2036, 9, 14));
		Perioada p2 = new Perioada(LocalDate.of(2036, 9, 10), LocalDate.of(2036, 9, 20));
		Long id1 = prognozaService.genereazaPrognoza(p1, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(5000), Suma.lei(1000), List.of());
		Long id2 = prognozaService.genereazaPrognoza(p2, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id1, List.of());

		IllegalStateException ex = assertThrows(IllegalStateException.class,
				() -> prognozaService.aprobaPrognoza(id2, List.of()));
		assertEquals("Există deja o prognoză activă pe această perioadă", ex.getMessage());
	}

	@Test
	void monitorizeazaRealizat_trecePrognozaInUrmarire() {
		LocalDate start = LocalDate.of(2036, 10, 6);
		seedIstoricMedieMobila(start.minusDays(1), 400, 600);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());

		prognozaService.monitorizeazaRealizat(start, Suma.lei(400), Suma.lei(600), Suma.lei(2000), Suma.lei(4000),
				UUID.randomUUID());

		assertEquals(StarePrognoza.IN_URMARIRE, prognozaService.getPrognoza(id).getStare());
	}

	@Test
	void monitorizeazaRealizat_ignoraEvenimentDuplicatDupaEventSursaId() {
		LocalDate start = LocalDate.of(2036, 10, 20);
		seedIstoricMedieMobila(start.minusDays(1), 400, 600);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());

		UUID eventId = UUID.randomUUID();
		prognozaService.monitorizeazaRealizat(start, Suma.lei(400), Suma.lei(600), Suma.lei(2000), Suma.lei(4000),
				eventId);
		prognozaService.monitorizeazaRealizat(start, Suma.lei(9999), Suma.lei(9999), Suma.lei(2000), Suma.lei(4000),
				eventId);

		assertEquals(Suma.lei(1000), prognozaService.getPrognoza(id).getZile().get(0).getVanzariRealizate());
	}

	@Test
	void monitorizeazaRealizat_pestePrag_publicaAbatereDepasitaEvent() {
		LocalDate start = LocalDate.of(2036, 12, 1);
		seedIstoricMedieMobila(start.minusDays(1), 500, 500);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());

		Optional<AbatereDepasitaEvent> alerta = prognozaService.monitorizeazaRealizat(start, Suma.lei(100),
				Suma.lei(100), Suma.lei(2000), Suma.lei(4000), UUID.randomUUID());

		assertTrue(alerta.isPresent());
		assertEquals(1, applicationEvents.stream(AbatereDepasitaEvent.class).count());
	}

	@Test
	void invalideazaPrognoza_treceInInvalidataSiPublicaEveniment() {
		Perioada perioada = new Perioada(LocalDate.of(2037, 1, 5), LocalDate.of(2037, 1, 11));
		Long id = prognozaService.genereazaPrognoza(perioada, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());

		StarePrognoza stare = prognozaService.invalideazaPrognoza(id, "Abatere majora in primele zile");

		assertEquals(StarePrognoza.INVALIDATA, stare);
		assertEquals(1, applicationEvents.stream(PrognozaInvalidataEvent.class).count());
	}

	@Test
	void inchidePrognoza_calculeazaSiSalveazaMape() {
		LocalDate start = LocalDate.of(2037, 4, 6);
		seedIstoricMedieMobila(start.minusDays(1), 0, 900);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());
		for (int i = 0; i < 7; i++)
			prognozaService.monitorizeazaRealizat(start.plusDays(i), Suma.lei(0), Suma.lei(1000),
					Suma.lei(6000), Suma.lei(0), null);

		prognozaService.inchidePrognoza(id);

		Prognoza inchisa = prognozaService.getPrognoza(id);
		assertEquals(StarePrognoza.INCHISA, inchisa.getStare());
		assertEquals(new BigDecimal("10.00"), inchisa.getMape());
	}

	@Test
	void inchidePrognoza_recomandaMetodaDupa3PerioadeInchise() {
		for (int idx = 0; idx < 2; idx++) {
			LocalDate s = LocalDate.of(2037, 2 + idx, 2);
			Perioada p = new Perioada(s, s.plusDays(6));
			var est = p.getInceput().datesUntil(p.getSfarsit().plusDays(1))
					.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null))
					.toList();
			Prognoza pr = Prognoza.creeaza(p, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), est, List.of());
			pr.aproba(List.of());
			pr.inregistreazaRealizat(s.plusDays(6), Suma.lei(1000), Suma.lei(6000), false, PragAbatere.implicit());
			pr.inchide(Map.of(MetodaPrognoza.MEDIE_MOBILA, new BigDecimal("7.00"),
					MetodaPrognoza.SEZONALITATE, new BigDecimal("12.00")));
			prognozaRepository.save(pr);
		}

		LocalDate start = LocalDate.of(2037, 5, 4);
		seedIstoricMedieMobila(start.minusDays(1), 0, 900);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());
		for (int i = 0; i < 7; i++)
			prognozaService.monitorizeazaRealizat(start.plusDays(i), Suma.lei(0), Suma.lei(1000),
					Suma.lei(6000), Suma.lei(0), null);

		Optional<MetodaPrognoza> recomandata = prognozaService.inchidePrognoza(id);
		assertEquals(Optional.of(MetodaPrognoza.MEDIE_MOBILA), recomandata);
	}
}
