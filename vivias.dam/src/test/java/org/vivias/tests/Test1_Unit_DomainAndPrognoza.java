package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.IBAN;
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
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.prognoza.TipEveniment;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.services.CalculPrognozaDomainServiceImpl;
import org.vivias.domain.services.ICalculPrognozaDomainService;
import org.vivias.domain.services.IVerificarePlafoaneDomainService;
import org.vivias.domain.services.VerificarePlafoaneDomainServiceImpl;
import org.vivias.domain.shared.EvenimentDomeniu;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

/*
 * Teste unitare pure (fara @SpringBootTest): reguli de domeniu, Legea 70/2015 si modulul de predictie.
 */
public class Test1_Unit_DomainAndPrognoza {

	private final IVerificarePlafoaneDomainService plafoaneService = new VerificarePlafoaneDomainServiceImpl();
	private final PlafoaneNumerar plafoane = PlafoaneNumerar.implicit();
	private final ICalculPrognozaDomainService calculService = new CalculPrognozaDomainServiceImpl(
			ParametriPrognoza.implicit());

	private static List<RealizatZilnic> istoricZilnic(LocalDate deLa, LocalDate panaLa, long card, long numerar) {
		List<RealizatZilnic> istoric = new ArrayList<>();
		for (LocalDate d = deLa; !d.isAfter(panaLa); d = d.plusDays(1)) {
			istoric.add(new RealizatZilnic(d, Suma.lei(card), Suma.lei(numerar), SursaRealizat.IMPORT, null));
		}
		return istoric;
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

	// Rotunjirea la 2 zecimale HALF_UP si interzicerea operatiilor intre monede diferite (RON vs. EUR).
	@Test
	void suma_rotunjesteHalfUpSiRefuzaMonedeDiferite() {
		assertEquals(new BigDecimal("12.35"), new Suma(new BigDecimal("12.345"), Moneda.RON).getValoare());
		assertThrows(IllegalArgumentException.class, () -> Suma.lei(100).aduna(Suma.euro("20")));
	}

	// Validarea codului fiscal (CIF, cheia 753217532) si a contului IBAN (mod 97 == 1).
	@Test
	void cifSiIban_respingeCoduriInvalide() {
		assertEquals("18547290", new CIF("RO18547290").getValoare());
		assertThrows(IllegalArgumentException.class, () -> new CIF("RO18547291"));
		assertThrows(IllegalArgumentException.class, () -> new IBAN("RO00AAAA1B31007593840000"));
	}

	// Plafoane Legea nr. 70/2015 (5.000 lei/furnizor, 50.000 lei sold final) + propunerea de depunere peste 2.000 lei.
	@Test
	void plafoaneLegea70_respingePlataPeste5000SiCalculeazaDepunere() {
		assertFalse(plafoaneService
				.verificaPlataNumerar(Suma.lei(2000), Suma.lei(4000), Suma.lei(4000), plafoane).permisa());
		assertEquals(Suma.lei(650), plafoaneService.sumaDeDepus(Suma.lei(2650), plafoane));
		assertFalse(plafoaneService.verificaSoldFinalCasa(Suma.lei(50001), plafoane).permisa());
	}

	// Metoda MEDIE_MOBILA pe ultimele 8 saptamani pentru aceeasi zi a saptamanii.
	@Test
	void medieMobila_calculeazaPe8SaptamaniPeZiuaSaptamanii() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 400, 600);
		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of(), BigDecimal.ZERO, BigDecimal.ZERO);
		assertEquals(Suma.lei(1000), estimari.get(0).vanzari());
	}

	// Refuzul metodei MEDIE_MOBILA cand istoricul este sub 8 saptamani.
	@Test
	void medieMobila_refuzaSub8Saptamani() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoricScurt = istoricZilnic(start.minusWeeks(4), start.minusDays(1), 400, 600);
		assertThrows(IstoricInsuficientException.class, () -> calculService.estimeaza(
				new Perioada(start, start.plusDays(6)), MetodaPrognoza.MEDIE_MOBILA, istoricScurt, List.of()));
	}

	// Metoda SEZONALITATE pe 15 luni istoric, ajustata cu evolutia ultimelor 3 luni (+20%).
	@Test
	void sezonalitate_aplicaTrend3LuniPe15Luni() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		List<RealizatZilnic> istoric = new ArrayList<>();
		istoric.addAll(istoricZilnic(start.minusMonths(15), start.minusMonths(3).minusDays(1), 500, 500));
		istoric.addAll(istoricZilnic(start.minusMonths(3), start.minusDays(1), 600, 600));
		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.SEZONALITATE, istoric, List.of(), BigDecimal.ZERO, BigDecimal.ZERO);
		assertEquals(Suma.lei(1200), estimari.get(0).vanzari());
	}

	// Ziua MALL_INCHIS are 0 vanzari estimate, dar obligatiile de plata (chirie) raman in sold.
	@Test
	void calendar_mallInchisZeroVanzariDarObligatiileRaman() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		LocalDate ziInchisa = start.plusDays(1);
		List<RealizatZilnic> istoric = istoricZilnic(start.minusWeeks(8), start.minusDays(1), 0, 1000);
		EvenimentCalendar ev = new EvenimentCalendar(new Perioada(ziInchisa, ziInchisa),
				TipEveniment.MALL_INCHIS, "Inventar");
		Perioada perioada = new Perioada(start, start.plusDays(2));
		List<EstimareZi> estimari = calculService.estimeaza(perioada, MetodaPrognoza.MEDIE_MOBILA,
				istoric, List.of(ev), BigDecimal.ZERO, BigDecimal.ZERO);
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of(new Scadenta(null, TipScadenta.CHIRIE, Suma.lei(3000), ziInchisa)));
		assertEquals(Suma.lei(0), p.getZile().get(1).getVanzariEstimate());
		assertEquals(Suma.lei(3000), p.getZile().get(1).getSoldEstimat());
	}

	// Cardul din vineri-duminica intra in T+1 zi lucratoare (luni), net de comisionul de 1.50%.
	@Test
	void decontareCard_intraInTPlus1ZiLucratoareNetDeComision() {
		LocalDate vineri = LocalDate.of(2026, 11, 6);
		List<RealizatZilnic> istoric = istoricZilnic(vineri.minusWeeks(8), vineri.minusDays(1), 1000, 0);
		List<EstimareZi> estimari = calculService.estimeaza(new Perioada(vineri, vineri.plusDays(4)),
				MetodaPrognoza.MEDIE_MOBILA, istoric, List.of());
		assertEquals(Suma.lei(0), estimari.get(1).incasariNete()); // sambata fara decontare
		assertEquals(Suma.lei(2955), estimari.get(3).incasariNete()); // vineri+sambata+duminica -> luni net 1.50%
	}

	// Recomandarea implicita T-1 se amana pana cel tarziu la scadenta daca ar cobori soldul sub soldMinim.
	@Test
	void recomandarePlata_amanaDinTMinus1LaDeficitPanaLaScadenta() {
		LocalDate start = LocalDate.of(2026, 11, 2);
		Perioada perioada = new Perioada(start, start.plusDays(4));
		List<EstimareZi> estimari = List.of(
				new EstimareZi(start, Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(start.plusDays(1), Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(start.plusDays(2), Suma.lei(0), Suma.lei(2000), null),
				new EstimareZi(start.plusDays(3), Suma.lei(0), Suma.lei(0), null),
				new EstimareZi(start.plusDays(4), Suma.lei(0), Suma.lei(0), null));
		Scadenta factura = new Scadenta(10L, TipScadenta.FACTURA, Suma.lei(2000), start.plusDays(2));
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(2500), Suma.lei(1000),
				estimari, List.of(factura));
		List<EvenimentDomeniu> events = p.aproba(List.of(factura));
		assertEquals(start.plusDays(2), p.getRecomandari().get(0).getDataRecomandata());
		assertEquals(0, events.stream().filter(DeficitPrognozatEvent.class::isInstance).count());
	}

	// Alerta de abatere pe cumulat (> 15% si > 500 lei) sau la coborarea soldului sub soldMinim.
	@Test
	void abatere_alerteazaPeste15ProcentSi500LeiSauSoldSubMinim() {
		Perioada perioada = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(2000), Suma.lei(2000), null)).toList();
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		assertTrue(p.inregistreazaRealizat(LocalDate.of(2026, 11, 2),
				Suma.lei(1000), Suma.lei(6000), false, PragAbatere.implicit()).isPresent());
		assertTrue(p.inregistreazaRealizat(LocalDate.of(2026, 11, 3),
				Suma.lei(3000), Suma.lei(900), false, PragAbatere.implicit()).isPresent());
	}

	// Calculul MAPE saptamanal pe 2 saptamani (exemplul 7.50% din CU4).
	@Test
	void mapeSaptamanal_calculeazaMediaErorilor() {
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

	// Recomandarea metodei optime cere minim 3 perioade inchise si o alege pe cea cu MAPE minim.
	@Test
	void recomandaMetoda_cere3PerioadeInchiseSiAlegeMapeMinim() {
		Prognoza p1 = prognozaInchisa(LocalDate.of(2026, 8, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		Prognoza p2 = prognozaInchisa(LocalDate.of(2026, 9, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		assertFalse(calculService.recomandaMetoda(List.of(p1, p2)).isPresent());
		Prognoza p3 = prognozaInchisa(LocalDate.of(2026, 10, 1), new BigDecimal("12.00"), new BigDecimal("9.00"));
		assertEquals(Optional.of(MetodaPrognoza.SEZONALITATE), calculService.recomandaMetoda(List.of(p1, p2, p3)));
	}
}
