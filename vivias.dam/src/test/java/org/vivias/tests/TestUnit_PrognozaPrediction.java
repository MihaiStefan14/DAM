package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.vivias.domain.prognoza.AbatereDepasitaEvent;
import org.vivias.domain.prognoza.DeficitPrognozatEvent;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.EvenimentCalendar;
import org.vivias.domain.prognoza.IstoricInsuficientException;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.ParametriPrognoza;
import org.vivias.domain.prognoza.PragAbatere;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.prognoza.TipEveniment;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.services.CalculPrognozaDomainServiceImpl;
import org.vivias.domain.services.ICalculPrognozaDomainService;
import org.vivias.domain.shared.EvenimentDomeniu;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;

/*
 * Teste unitare pure pentru modulul de predictie (Prognoza trezoreriei).
 * Fiecare @Test verifica o singura regula concreta si ruleaza independent.
 */
public class TestUnit_PrognozaPrediction {

	private final ICalculPrognozaDomainService calculService = new CalculPrognozaDomainServiceImpl(
			ParametriPrognoza.implicit());

	private static List<RealizatZilnic> istoricZilnic(LocalDate deLa, LocalDate panaLa, long card, long numerar) {
		List<RealizatZilnic> istoric = new ArrayList<>();
		for (LocalDate d = deLa; !d.isAfter(panaLa); d = d.plusDays(1))
			istoric.add(new RealizatZilnic(d, Suma.lei(card), Suma.lei(numerar), SursaRealizat.IMPORT, null));
		return istoric;
	}

	@Test
	void doarObligatii_estimeazaVanzariZeroSiFaraInterval() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, List.of(), List.of());

		assertEquals(Suma.lei(0), estimari.get(0).vanzari());
		assertNull(estimari.get(0).interval());
	}

	@Test
	void medieMobila_calculeazaMediaUltimelor8ZileSimilare() {
		LocalDate start = LocalDate.of(2026, 11, 2); // luni
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 400, 600);
		Perioada perioada = new Perioada(start, start.plusDays(6));

		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(),
				BigDecimal.ZERO, BigDecimal.ZERO);

		assertEquals(Suma.lei(1000), estimari.get(0).vanzari());
	}

	@Test
	void medieMobila_refuzaIstoricSub8Saptamani() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoricScurt = istoricZilnic(start.minusWeeks(4), start.minusDays(1), 400, 600);
		Perioada perioada = new Perioada(start, start.plusDays(6));

		IstoricInsuficientException ex = assertThrows(IstoricInsuficientException.class,
				() -> calculService.estimeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, istoricScurt, List.of()));
		assertEquals(MetodaPrognoza.DOAR_OBLIGATII, ex.getMetodaSugerata());
	}

	@Test
	void sezonalitate_ajusteazaAnulTrecutCuTrendulUltimelor3Luni() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = new ArrayList<>();
		istoric.addAll(istoricZilnic(start.minusMonths(15), start.minusMonths(3).minusDays(1), 500, 500));
		istoric.addAll(istoricZilnic(start.minusMonths(3), start.minusDays(1), 600, 600)); // +20%

		Perioada perioada = new Perioada(start, start.plusDays(6));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.SEZONALITATE, istoric, List.of(),
				BigDecimal.ZERO, BigDecimal.ZERO);

		assertEquals(Suma.lei(1200), estimari.get(0).vanzari());
	}

	@Test
	void sezonalitate_refuzaIstoricSub15Luni() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric12Luni = istoricZilnic(start.minusMonths(12), start.minusDays(1), 400, 600);
		Perioada perioada = new Perioada(start, start.plusDays(13));

		IstoricInsuficientException ex = assertThrows(IstoricInsuficientException.class,
				() -> calculService.estimeaza(perioada, MetodaPrognoza.SEZONALITATE, istoric12Luni, List.of()));
		assertEquals("Istoric insuficient pentru metoda aleasă (minimum 15 luni)", ex.getMessage());
	}

	@Test
	void calendar_mallInchisEstimeazaVanzariZero() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 400, 600);
		EvenimentCalendar mallInchis = new EvenimentCalendar(new Perioada(start.plusDays(2), start.plusDays(2)),
				TipEveniment.MALL_INCHIS, "Inventar");

		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(mallInchis), BigDecimal.ZERO, BigDecimal.ZERO);

		assertEquals(Suma.lei(0), estimari.get(2).vanzari());
	}

	@Test
	void calendar_mallInchisPastreazaObligatiileCunoscuteInSold() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		LocalDate ziInchisa = start.plusDays(1); // 2026-11-03
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 0, 1000);
		EvenimentCalendar mallInchis = new EvenimentCalendar(new Perioada(ziInchisa, ziInchisa),
				TipEveniment.MALL_INCHIS, "Inventar");
		Perioada perioada = new Perioada(start, start.plusDays(2));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.MEDIE_MOBILA,
				istoric, List.of(mallInchis), BigDecimal.ZERO, BigDecimal.ZERO);
		List<Scadenta> scadente = List.of(new Scadenta(null, TipScadenta.CHIRIE, Suma.lei(3000), ziInchisa));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, scadente);

		// ziua 1 (11-02): 5000 + 1000 = 6000; ziua 2 (11-03, mall inchis): vanzari 0, plata 3000 -> sold 3000
		assertEquals(Suma.lei(0), p.getZile().get(1).getVanzariEstimate());
		assertEquals(Suma.lei(3000), p.getZile().get(1).getSoldEstimat());
	}

	@Test
	void calendar_campanieCresteVanzarileEstimate() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 0, 1000);
		EvenimentCalendar campanie = new EvenimentCalendar(new Perioada(start, start),
				TipEveniment.CAMPANIE, "Black Friday");

		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(campanie), BigDecimal.ZERO, BigDecimal.ZERO);

		// 1000 * 1.30 = 1300
		assertEquals(Suma.lei(1300), estimari.get(0).vanzari());
	}

	@Test
	void calendar_programRedusScadeVanzarileEstimate() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 0, 1000);
		EvenimentCalendar programRedus = new EvenimentCalendar(new Perioada(start, start),
				TipEveniment.PROGRAM_REDUS, "Ajun");

		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(programRedus), BigDecimal.ZERO, BigDecimal.ZERO);

		// 1000 * 0.70 = 700
		assertEquals(Suma.lei(700), estimari.get(0).vanzari());
	}

	@Test
	void incasari_numerarIntraInZiuaT_cardIntraInTPlus1NetDeComision() {
		LocalDate luni = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(luni.minusWeeks(8), luni.minusDays(1), 1000, 500);
		Perioada saptamana = new Perioada(luni, luni.plusDays(6));

		List<EstimareZi> estimari = calculService.estimeaza(saptamana, MetodaPrognoza.MEDIE_MOBILA, istoric,
				List.of(), new BigDecimal("2.00"), BigDecimal.ZERO);

		// Marti (index 1): 500 cash marti + 980 card luni (1000 - 2%) = 1480.00
		assertEquals(Suma.lei("1480.00"), estimari.get(1).incasariNete());
	}

	@Test
	void incasari_cardDinVineriSiWeekendIntraLuniNetDeComision() {
		LocalDate luni = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(luni.minusWeeks(8), luni.minusDays(1), 1000, 500);
		Perioada saptamana = new Perioada(luni, luni.plusDays(6));

		List<EstimareZi> estimari = calculService.estimeaza(saptamana, MetodaPrognoza.MEDIE_MOBILA, istoric,
				List.of(), new BigDecimal("2.00"), BigDecimal.ZERO);

		// Sambata (index 5) primeste doar numerarul (500); cardurile de vineri/weekend intra luni (index 0: 500 + 3*980 = 3440)
		assertEquals(Suma.lei("500.00"), estimari.get(5).incasariNete());
		assertEquals(Suma.lei("3440.00"), estimari.get(0).incasariNete());
	}

	@Test
	void intervalSold_reflectaMarjaMapeDinIstoric() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(9), start.minusDays(1), 0, 1000);

		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(), BigDecimal.ZERO, new BigDecimal("10.00"));

		assertEquals(Suma.lei(900), estimari.get(0).interval().getMin());
		assertEquals(Suma.lei(1100), estimari.get(0).interval().getMax());
	}

	@Test
	void prognozaCreeaza_calculeazaSoldulEstimatZiCuZi() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
		List<EstimareZi> estimari = List.of(
				new EstimareZi(LocalDate.of(2026, 11, 2), Suma.lei(1000), Suma.lei(1000), null),
				new EstimareZi(LocalDate.of(2026, 11, 3), Suma.lei(500), Suma.lei(500), null),
				new EstimareZi(LocalDate.of(2026, 11, 4), Suma.lei(0), Suma.lei(0), null));
		List<Scadenta> scadente = List.of(new Scadenta(null, TipScadenta.CHIRIE, Suma.lei(800), LocalDate.of(2026, 11, 3)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(2000), Suma.lei(1000),
				estimari, scadente);

		assertEquals(Suma.lei(2700), p.getZile().get(1).getSoldEstimat());
	}

	@Test
	void prognozaCreeaza_marcheazaDeficitCandSoldulScadeSubMinim() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 15));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), !d.isAfter(LocalDate.of(2026, 11, 10)) ? Suma.lei(1000) : Suma.lei(0), null))
				.toList();
		List<Scadenta> scadente = List.of(
				new Scadenta(null, TipScadenta.CHIRIE, Suma.lei(5100), LocalDate.of(2026, 11, 5)),
				new Scadenta(98L, TipScadenta.FACTURA, Suma.lei(7000), LocalDate.of(2026, 11, 9)),
				new Scadenta(null, TipScadenta.SALARII, Suma.lei(9000), LocalDate.of(2026, 11, 10)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(15000), Suma.lei(5000),
				estimari, scadente);

		assertEquals(Suma.lei(2900), p.getZile().get(8).getSoldEstimat());
		assertTrue(p.getZile().get(8).isDeficit());
	}

	@Test
	void prognozaCreeaza_refuzaNumarEstimariDiferitDeNumarZile() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));
		List<EstimareZi> incomplete = List.of(new EstimareZi(LocalDate.of(2026, 11, 2), Suma.lei(0), Suma.lei(0), null));

		assertThrows(IllegalArgumentException.class, () -> Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII,
				Suma.lei(5000), Suma.lei(1000), incomplete, List.of()));
	}

	@Test
	void prognozaAproba_recomandaCuOZiLucratoareInainteDeScadenta() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 15));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null))
				.toList();
		List<Scadenta> scadente = List.of(new Scadenta(101L, TipScadenta.FACTURA, Suma.lei(4200), LocalDate.of(2026, 11, 12)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(10000), Suma.lei(5000),
				estimari, scadente);
		p.aproba(scadente);

		assertEquals(LocalDate.of(2026, 11, 11), p.getRecomandari().get(0).getDataRecomandata());
	}

	@Test
	void prognozaAproba_scadentaLuniRecomandaVineri() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 15));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null))
				.toList();
		// 2026-11-09 este luni -> o zi lucratoare inainte este vineri 2026-11-06
		List<Scadenta> scadente = List.of(new Scadenta(102L, TipScadenta.FACTURA, Suma.lei(2000), LocalDate.of(2026, 11, 9)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(10000), Suma.lei(5000),
				estimari, scadente);
		p.aproba(scadente);

		assertEquals(LocalDate.of(2026, 11, 6), p.getRecomandari().get(0).getDataRecomandata());
	}

	@Test
	void prognozaAproba_amanaPanaLaScadentaCandZiuaAnterioaraProduceDeficit() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6));
		List<EstimareZi> estimari = List.of(
				new EstimareZi(LocalDate.of(2026, 11, 2), Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(LocalDate.of(2026, 11, 3), Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(LocalDate.of(2026, 11, 4), Suma.lei(0), Suma.lei(2000), null),
				new EstimareZi(LocalDate.of(2026, 11, 5), Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(LocalDate.of(2026, 11, 6), Suma.lei(0), Suma.lei(0), null));
		List<Scadenta> scadente = List.of(new Scadenta(55L, TipScadenta.FACTURA, Suma.lei(1500), LocalDate.of(2026, 11, 4)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(2000), Suma.lei(1000),
				estimari, scadente);
		p.aproba(scadente);

		assertEquals(LocalDate.of(2026, 11, 4), p.getRecomandari().get(0).getDataRecomandata());
	}

	@Test
	void prognozaAproba_emiteDeficitPrognozatEventOSinguraData() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(0), Suma.lei(0), null))
				.toList();
		List<Scadenta> scadente = List.of(new Scadenta(77L, TipScadenta.FACTURA, Suma.lei(4000), LocalDate.of(2026, 11, 3)));

		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(2000), Suma.lei(1000),
				estimari, scadente);
		List<EvenimentDomeniu> evenimente = p.aproba(scadente);

		assertEquals(1, evenimente.stream().filter(DeficitPrognozatEvent.class::isInstance).count());
	}

	@Test
	void prognozaInvalideaza_refuzaMotivGol() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, List.of(), List.of());
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());

		assertThrows(IllegalArgumentException.class, () -> p.invalideaza("   "));
		assertEquals(StarePrognoza.APROBATA, p.getStare());
	}

	@Test
	void monitorizare_abatereCumulataPeste15ProcenteSi500LeiEmiteAlerta() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(2000), Suma.lei(2000), null))
				.toList();
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());

		// Realizat 1000 vs prognozat 2000 -> 50% (> 15%) si 1000 lei (> 500 lei)
		Optional<AbatereDepasitaEvent> alerta = p.inregistreazaRealizat(LocalDate.of(2026, 11, 2), Suma.lei(1000),
				Suma.lei(6000), false, PragAbatere.implicit());
		assertTrue(alerta.isPresent());
	}

	@Test
	void monitorizare_abatereSubPragNuEmiteAlerta() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1200), Suma.lei(1200), null))
				.toList();
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());

		// Realizat 1000 vs prognozat 1200 -> 16.67%, dar doar 200 lei (< 500)
		Optional<AbatereDepasitaEvent> alerta = p.inregistreazaRealizat(LocalDate.of(2026, 11, 2), Suma.lei(1000),
				Suma.lei(6000), false, PragAbatere.implicit());
		assertFalse(alerta.isPresent());
	}

	@Test
	void monitorizare_soldSubMinimEmiteAlerta() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null))
				.toList();
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());

		Optional<AbatereDepasitaEvent> alerta = p.inregistreazaRealizat(LocalDate.of(2026, 11, 2), Suma.lei(1000),
				Suma.lei(900), false, PragAbatere.implicit());
		assertTrue(alerta.isPresent());
	}

	@Test
	void monitorizare_doarObligatiiNuEmiteAlertaPeVanzari() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, List.of(), List.of());
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());

		Optional<AbatereDepasitaEvent> alerta = p.inregistreazaRealizat(LocalDate.of(2026, 11, 2), Suma.lei(1500),
				Suma.lei(6500), false, PragAbatere.implicit());
		assertFalse(alerta.isPresent());
	}

	@Test
	void calculMape_reproduceExemplulCU4_7_50Procente() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		Perioada perioada = new Perioada(start, start.plusDays(13));
		List<EstimareZi> estimari = new ArrayList<>();
		for (int i = 0; i < 14; i++) {
			long val = (i == 0) ? 9000 : ((i == 7) ? 8400 : 0);
			estimari.add(new EstimareZi(start.plusDays(i), Suma.lei(val), Suma.lei(val), null));
		}
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		for (int i = 0; i < 14; i++) {
			long real = (i == 0) ? 10000 : ((i == 7) ? 8000 : 0);
			p.inregistreazaRealizat(start.plusDays(i), Suma.lei(real), Suma.lei(10000), false, PragAbatere.implicit());
		}

		assertEquals(new BigDecimal("7.50"), calculService.calculeazaMape(p, List.of()));
	}

	@Test
	void calculMape_excludeZileleCuMallInchis() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		Perioada perioada = new Perioada(start, start.plusDays(6));
		List<EstimareZi> estimari = new ArrayList<>();
		for (int i = 0; i < 7; i++)
			estimari.add(new EstimareZi(start.plusDays(i), Suma.lei(i == 0 ? 900 : 0), Suma.lei(0), null));
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		for (int i = 0; i < 7; i++)
			p.inregistreazaRealizat(start.plusDays(i), Suma.lei(i == 0 ? 1000 : (i == 2 ? 9999 : 0)),
					Suma.lei(6000), false, PragAbatere.implicit());
		EvenimentCalendar mallInchis = new EvenimentCalendar(new Perioada(start.plusDays(2), start.plusDays(2)),
				TipEveniment.MALL_INCHIS, "Inventar");

		assertEquals(new BigDecimal("10.00"), calculService.calculeazaMape(p, List.of(mallInchis)));
	}

	@Test
	void calculMape_lipesteSaptamanaFinalaIncompleta() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		Perioada perioada = new Perioada(start, start.plusDays(9)); // 7 + 3 zile
		List<EstimareZi> estimari = new ArrayList<>();
		for (int i = 0; i < 10; i++)
			estimari.add(new EstimareZi(start.plusDays(i), Suma.lei(i == 0 ? 900 : 0), Suma.lei(0), null));
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		for (int i = 0; i < 10; i++)
			p.inregistreazaRealizat(start.plusDays(i), Suma.lei(i == 0 ? 900 : (i == 9 ? 100 : 0)),
					Suma.lei(6000), false, PragAbatere.implicit());

		// Realizat total 1000 vs prognozat 900 -> o singura saptamana agregata => 10.00%
		assertEquals(new BigDecimal("10.00"), calculService.calculeazaMape(p, List.of()));
	}

	@Test
	void calculMape_doarObligatiiReturneazaNull() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, List.of(), List.of());
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());

		assertNull(calculService.calculeazaMape(p, List.of()));
	}

	@Test
	void recomandaMetoda_sub3PerioadeInchiseReturneazaEmpty() {
		Prognoza p1 = prognozaInchisa(LocalDate.of(2026, 9, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		Prognoza p2 = prognozaInchisa(LocalDate.of(2026, 10, 1), new BigDecimal("11.00"), new BigDecimal("8.00"));

		assertTrue(calculService.recomandaMetoda(List.of(p1, p2)).isEmpty());
	}

	@Test
	void recomandaMetoda_dupa3PerioadeAlegeMetodaCuMapeMaiMic() {
		Prognoza p1 = prognozaInchisa(LocalDate.of(2026, 8, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		Prognoza p2 = prognozaInchisa(LocalDate.of(2026, 9, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		Prognoza p3 = prognozaInchisa(LocalDate.of(2026, 10, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));

		assertEquals(Optional.of(MetodaPrognoza.SEZONALITATE), calculService.recomandaMetoda(List.of(p1, p2, p3)));
	}

	private Prognoza prognozaInchisa(LocalDate start, BigDecimal mapeMedie, BigDecimal mapeSezon) {
		Perioada perioada = new Perioada(start, start.plusDays(6));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, List.of(), List.of());
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		p.inregistreazaRealizat(start.plusDays(6), Suma.lei(1000), Suma.lei(6000), false, PragAbatere.implicit());
		p.inchide(Map.of(MetodaPrognoza.MEDIE_MOBILA, mapeMedie, MetodaPrognoza.SEZONALITATE, mapeSezon));
		return p;
	}
}
