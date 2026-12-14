package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.vivias.domain.casierie.AvansSpreDecontare;
import org.vivias.domain.casierie.DepunereNumerar;
import org.vivias.domain.casierie.IncasareCard;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.casierie.StareAvans;
import org.vivias.domain.casierie.StareCard;
import org.vivias.domain.casierie.StareDepunere;
import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.plati.ExtrasCont;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.plati.IncasareAsteptata;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.RezultatReconciliere;
import org.vivias.domain.plati.SensTranzactie;
import org.vivias.domain.plati.StareFactura;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.plati.StareReconciliere;
import org.vivias.domain.plati.SursaIncasare;
import org.vivias.domain.plati.SursaPlata;
import org.vivias.domain.services.IReconciliereDomainService;
import org.vivias.domain.services.IVerificarePlafoaneDomainService;
import org.vivias.domain.services.ReconciliereDomainServiceImpl;
import org.vivias.domain.services.VerificarePlafoaneDomainServiceImpl;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

/*
 * Teste unitare pure pentru regulile din Casierie (plafoane Legea 70/2015,
 * avans, depunere, card) si Plati (plata, factura idempotenta, reconciliere).
 * Fiecare @Test verifica o singura regula concreta.
 */
public class TestUnit_CasierieSiPlatiDomain {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	private final IVerificarePlafoaneDomainService plafoaneService = new VerificarePlafoaneDomainServiceImpl();
	private final IReconciliereDomainService reconciliereService = new ReconciliereDomainServiceImpl();
	private final PlafoaneNumerar plafoane = PlafoaneNumerar.implicit();

	@Test
	void plafoane_permitePlataLaLimitaDe5000PeFurnizor() {
		RezultatVerificare rez = plafoaneService.verificaPlataNumerar(Suma.lei(5000), Suma.lei(0), Suma.lei(0),
				plafoane);
		assertTrue(rez.permisa());
	}

	@Test
	void plafoane_refuzaPlataPeste5000PeFurnizor() {
		RezultatVerificare rez = plafoaneService.verificaPlataNumerar(Suma.lei(5001), Suma.lei(0), Suma.lei(0),
				plafoane);
		assertFalse(rez.permisa());
		assertEquals(Suma.lei(5000), rez.maximNumerar());
	}

	@Test
	void plafoane_refuzaCandTotalulZilnicDepaseste10000() {
		RezultatVerificare rez = plafoaneService.verificaPlataNumerar(Suma.lei(2500), Suma.lei(0), Suma.lei(8000),
				plafoane);
		assertFalse(rez.permisa());
		assertEquals(Suma.lei(2000), rez.maximNumerar());
	}

	@Test
	void plafoane_refuzaAvansPeste5000PePersoanaPeZi() {
		AvansSpreDecontare existent = AvansSpreDecontare.acorda(7L, Suma.lei(3000), "Consumabile",
				LocalDate.of(2026, 11, 2));
		RezultatVerificare rez = plafoaneService.verificaPlataDinAvans(Suma.lei(2500), List.of(existent), plafoane);
		assertFalse(rez.permisa());
	}

	@Test
	void plafoane_permiteSoldFinalLaLimitaDe50000() {
		assertTrue(plafoaneService.verificaSoldFinalCasa(Suma.lei(50000), plafoane).permisa());
	}

	@Test
	void plafoane_refuzaSoldFinalPeste50000() {
		assertFalse(plafoaneService.verificaSoldFinalCasa(Suma.lei(50001), plafoane).permisa());
	}

	@Test
	void plafoane_calculeazaSumaDeDepusPestePlafonulIntern() {
		assertEquals(Suma.lei(500), plafoaneService.sumaDeDepus(Suma.lei(2500), plafoane));
	}

	@Test
	void avans_decontareaCalculeazaRestulDeRestituit() {
		AvansSpreDecontare avans = AvansSpreDecontare.acorda(7L, Suma.lei(150), "Hartie de ambalat",
				LocalDate.of(2026, 11, 3));
		assertEquals(Suma.lei(30), avans.deconteaza(Suma.lei(120)));
		assertEquals(StareAvans.DECONTAT, avans.getStare());
	}

	@Test
	void avans_inTermenDe3ZileLucratoareNuEsteNejustificat() {
		AvansSpreDecontare avans = AvansSpreDecontare.acorda(7L, Suma.lei(150), "Hartie", LocalDate.of(2026, 11, 2));
		assertFalse(avans.esteNejustificat(LocalDate.of(2026, 11, 5), 3));
	}

	@Test
	void avans_dupa3ZileLucratoareEsteNejustificat() {
		AvansSpreDecontare avans = AvansSpreDecontare.acorda(7L, Suma.lei(150), "Hartie", LocalDate.of(2026, 11, 2));
		assertTrue(avans.esteNejustificat(LocalDate.of(2026, 11, 6), 3));
	}

	@Test
	void depunere_actualizeazaSumaInStareaPropusa() {
		DepunereNumerar d = DepunereNumerar.propune(Suma.lei(500), LocalDate.of(2026, 11, 3));
		d.actualizeazaSuma(Suma.lei(650));
		assertEquals(Suma.lei(650), d.getSuma());
	}

	@Test
	void depunere_treceDinPropusaInTranzitSiConfirmata() {
		DepunereNumerar d = DepunereNumerar.propune(Suma.lei(500), LocalDate.of(2026, 11, 3));
		d.marcheazaDepusa();
		d.confirma();
		assertEquals(StareDepunere.CONFIRMATA, d.getStare());
	}

	@Test
	void incasareCard_calculeazaComisionulBanciiLaConfirmare() {
		IncasareCard card = new IncasareCard(LocalDate.of(2026, 11, 3), Suma.lei(1000));
		assertEquals(Suma.lei(15), card.confirmaDecontarea(Suma.lei(985)));
		assertEquals(StareCard.DECONTATA, card.getStare());
	}

	@Test
	void plata_refuzaAprobareInEuroInainteDeRecalculare() {
		Plata chirie = Plata.propune(null, "Mall Moldova", new IBAN(IBAN_VALID), Suma.euro("1000"),
				LocalDate.of(2026, 11, 5), null, null);
		assertThrows(IllegalStateException.class, () -> chirie.aproba(1L));
	}

	@Test
	void plata_recalculeazaInLeiLaCursBnrSiPermiteAprobarea() {
		Plata chirie = Plata.propune(null, "Mall Moldova", new IBAN(IBAN_VALID), Suma.euro("1000"),
				LocalDate.of(2026, 11, 5), null, null);
		chirie.recalculeazaInLei(new CursBNR(Moneda.EUR, new BigDecimal("4.9750"), LocalDate.of(2026, 11, 5)));
		chirie.aproba(1L);

		assertEquals(Suma.lei("4975.00"), chirie.getSuma());
		assertEquals(StarePlata.APROBATA, chirie.getStare());
	}

	@Test
	void plata_anulareRefuzaMotivGol() {
		Plata p = Plata.propune(10L, "Depozit SRL", new IBAN(IBAN_VALID), Suma.lei(400),
				LocalDate.of(2026, 11, 5), null, null);
		assertThrows(IllegalArgumentException.class, () -> p.anuleaza("  "));
	}

	@Test
	void factura_ignoraAcelasiEventIdLaAchitare() {
		FacturaFurnizor factura = new FacturaFurnizor(1L, "F-101", LocalDate.of(2026, 11, 1),
				LocalDate.of(2026, 11, 12), Suma.lei(4200));
		UUID eventId = UUID.randomUUID();
		factura.marcheazaAchitata(SursaPlata.BANCA, eventId);
		factura.marcheazaAchitata(SursaPlata.BANCA, eventId);

		assertEquals(StareFactura.ACHITATA, factura.getStare());
	}

	@Test
	void factura_refuzaAchitareDublaCuAltEventId() {
		FacturaFurnizor factura = new FacturaFurnizor(1L, "F-101", LocalDate.of(2026, 11, 1),
				LocalDate.of(2026, 11, 12), Suma.lei(4200));
		factura.marcheazaAchitata(SursaPlata.BANCA, UUID.randomUUID());

		assertThrows(IllegalStateException.class,
				() -> factura.marcheazaAchitata(SursaPlata.NUMERAR, UUID.randomUUID()));
	}

	@Test
	void reconciliere_potrivestePlataTrimisaSiOExecuta() {
		LocalDate data = LocalDate.of(2026, 11, 11);
		Plata plata = Plata.propune(101L, "Parfum Distrib", new IBAN(IBAN_VALID), Suma.lei(4200), data, null, null);
		plata.aproba(1L);
		plata.trimiteLaBanca();

		ExtrasCont extras = new ExtrasCont(data, Suma.lei(15000));
		extras.adaugaTranzactie(Suma.lei(4200), "OP 101 Parfum Distrib", SensTranzactie.DEBIT);

		RezultatReconciliere rez = reconciliereService.reconciliaza(extras, List.of(plata), List.of());

		assertEquals(1, rez.reconciliate());
		assertEquals(1, rez.platiExecutate().size());
		assertEquals(StarePlata.EXECUTATA, plata.getStare());
	}

	@Test
	void reconciliere_confirmaDepunereNumerar() {
		LocalDate data = LocalDate.of(2026, 11, 11);
		IncasareAsteptata depunere = new IncasareAsteptata(SursaIncasare.DEPUNERE, "D-1", Suma.lei(500), data);
		ExtrasCont extras = new ExtrasCont(data, Suma.lei(15000));
		extras.adaugaTranzactie(Suma.lei(500), "Depunere numerar", SensTranzactie.CREDIT);

		RezultatReconciliere rez = reconciliereService.reconciliaza(extras, List.of(), List.of(depunere));

		assertEquals(1, rez.reconciliate());
		assertTrue(depunere.isConfirmata());
	}

	@Test
	void reconciliere_confirmaCardCuComisionRetinut() {
		LocalDate data = LocalDate.of(2026, 11, 11);
		IncasareAsteptata card = new IncasareAsteptata(SursaIncasare.DECONTARE_CARD, "C-1", Suma.lei(1000), data);
		ExtrasCont extras = new ExtrasCont(data, Suma.lei(15000));
		extras.adaugaTranzactie(Suma.lei(985), "Decontare POS net", SensTranzactie.CREDIT);

		reconciliereService.reconciliaza(extras, List.of(), List.of(card));

		assertTrue(card.isConfirmata());
		assertEquals(Suma.lei(985), card.getSuma());
	}

	@Test
	void reconciliere_marcheazaDiscrepantaFaraPereche() {
		LocalDate data = LocalDate.of(2026, 11, 11);
		ExtrasCont extras = new ExtrasCont(data, Suma.lei(15000));
		extras.adaugaTranzactie(Suma.lei(12), "Comision neasteptat", SensTranzactie.DEBIT);

		RezultatReconciliere rez = reconciliereService.reconciliaza(extras, List.of(), List.of());

		assertEquals(1, rez.faraPereche());
		assertEquals(StareReconciliere.DISCREPANTA, extras.getTranzactii().get(0).getStare());
	}
}
