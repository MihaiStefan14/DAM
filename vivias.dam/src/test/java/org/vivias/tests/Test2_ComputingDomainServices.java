package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.TipDiferenta;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.ICalculatingRegistruCasaDomainService;
import org.vivias.domain.services.IConsolidatingRegistruCasaSumarViewDomainService;
import org.vivias.domain.services.IRegistruCasaEntityFactory;
import org.vivias.domain.shared.Suma;

/*
 * COMPUTATION Business Service Tests (Strategy: Simple-Facade).
 * Fiecare @Test verifica un singur calcul si ruleaza complet independent.
 */
@SpringBootTest
public class Test2_ComputingDomainServices {

	@Autowired @Qualifier("RegistruCasaEntityFactoryBase")
	private IRegistruCasaEntityFactory entityFactory;

	@Autowired
	private ICalculatingRegistruCasaDomainService calculatingService;

	@Autowired
	private IConsolidatingRegistruCasaSumarViewDomainService consolidatingService;

	@Autowired
	private PlafoaneNumerar plafoane;

	private RegistruCasa registruLocal(long soldDeschidere, long vanzariCard, long vanzariNumerar) {
		RegistruCasa registru = entityFactory.buildRegistruCasa(LocalDate.of(2020, 1, 1), Suma.lei(soldDeschidere));
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(vanzariCard), Suma.lei(vanzariNumerar)));
		return registru;
	}

	@Test
	void calculeazaDiferenta_userStory5_soldScriptic1200SiMinus10() {
		RegistruCasa registru = registruLocal(1000, 300, 500);
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Dispozitie de plata nr. 1");
		registru.incepeInchiderea();
		registru.introduceSoldFaptic(Suma.lei(1190));

		calculatingService.calculeazaDiferenta(registru);

		assertEquals(Suma.lei(1200), registru.getSoldScriptic());
		assertEquals(Suma.lei(10), registru.getDiferentaValoare());
		assertEquals(TipDiferenta.MINUS, registru.getDiferentaTip());
	}

	@Test
	void calculeazaDiferenta_candExistaSurplus_intoarceTipPlus() {
		RegistruCasa registru = registruLocal(1000, 0, 200);
		registru.incepeInchiderea();
		registru.introduceSoldFaptic(Suma.lei(1215));

		calculatingService.calculeazaDiferenta(registru);

		assertEquals(Suma.lei(15), registru.getDiferentaValoare());
		assertEquals(TipDiferenta.PLUS, registru.getDiferentaTip());
	}

	@Test
	void calculeazaDiferenta_faraSoldFaptic_lasaDiferentaNull() {
		RegistruCasa registru = registruLocal(500, 0, 100);
		calculatingService.calculeazaDiferenta(registru);

		assertEquals(Suma.lei(600), registru.getSoldScriptic());
		assertNull(registru.getDiferentaValoare());
		assertNull(registru.getDiferentaTip());
	}

	@Test
	void calculeazaSoldScriptic_excludeVanzarileCuCardulDinCasa() {
		RegistruCasa registru = registruLocal(100, 500, 0);
		calculatingService.calculeazaSoldScriptic(registru);
		assertEquals(Suma.lei(100), registru.getSoldScriptic());
	}

	@Test
	void calculeazaPropunereDepunere_pestePlafonulIntern_intoarceSurplusul() {
		RegistruCasa registru = registruLocal(400, 0, 2100);
		assertEquals(Suma.lei(500), calculatingService.calculeazaPropunereDepunere(registru, plafoane));
	}

	@Test
	void calculeazaPropunereDepunere_subPlafonulIntern_intoarceZero() {
		RegistruCasa registru = registruLocal(1000, 300, 500);
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Disp 2");
		assertEquals(Suma.lei(0), calculatingService.calculeazaPropunereDepunere(registru, plafoane));
	}

	@Test
	void calculeazaDiferenta_monedeDiferite_aruncaExceptie() {
		RegistruCasa registru = registruLocal(100, 0, 0);
		registru.setSoldFaptic(Suma.euro("100"));

		assertThrows(IllegalArgumentException.class, () -> calculatingService.calculeazaDiferenta(registru));
	}

	@Test
	void consolideazaSumarPentruUnRegistru() {
		RegistruCasa r = registruLocal(1000, 300, 500);
		r.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Dispozitie 1");

		RegistruCasaSumarView view = consolidatingService.getRegistruCasaSumarViewDataOf(r);

		assertEquals(Suma.lei(1200), view.getSoldScriptic());
		assertEquals(Suma.lei(300), view.getVanzariCard());
		assertEquals(2, view.getNumarOperatiuni());
		assertEquals(Suma.lei(0), view.getPropunereDepunere());
	}

	@Test
	void consolideazaSumarPentruListaDeRegistre() {
		RegistruCasa r1 = registruLocal(1000, 300, 500);
		RegistruCasa r2 = registruLocal(400, 0, 2100);

		List<RegistruCasaSumarView> views = consolidatingService.getRegistruCasaSumarViewDataOf(List.of(r1, r2));

		assertEquals(2, views.size());
		assertEquals(Suma.lei(500), views.get(1).getPropunereDepunere());
	}
}
