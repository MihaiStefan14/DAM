package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.prognoza.Abatere;
import org.vivias.domain.prognoza.PragAbatere;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

/*
 * Teste unitare pure (fara @SpringBootTest) pentru Value Objects si Shared Kernel.
 * Fiecare @Test verifica o singura regula concreta si ruleaza independent.
 */
public class TestUnit_SharedAndValueObjects {

	@Test
	void suma_adunaDouaSumeInAceeasiMoneda() {
		assertEquals(Suma.lei("150.50"), Suma.lei("100.25").aduna(Suma.lei("50.25")));
	}

	@Test
	void suma_scadeDouaSumeInAceeasiMoneda() {
		assertEquals(Suma.lei(-50), Suma.lei(950).scade(Suma.lei(1000)));
	}

	@Test
	void suma_absolutaTransformaValoareaNegativa() {
		assertEquals(Suma.lei(50), Suma.lei(-50).absoluta());
	}

	@Test
	void suma_formatataAfiseazaSemnSiLei() {
		assertEquals("-50 lei", Suma.lei(-50).formatata());
	}

	@Test
	void suma_rotunjesteLaDouaZecimaleHalfUp() {
		Suma suma = new Suma(new BigDecimal("12.345"), Moneda.RON);
		assertEquals(new BigDecimal("12.35"), suma.getValoare());
	}

	@Test
	void suma_refuzaAdunareMonedeDiferite() {
		assertThrows(IllegalArgumentException.class, () -> Suma.lei(100).aduna(Suma.euro("20")));
	}

	@Test
	void suma_refuzaCompareToMonedeDiferite() {
		assertThrows(IllegalArgumentException.class, () -> Suma.lei(100).compareTo(Suma.euro("100")));
	}

	@Test
	void suma_compareToOrdoneazaInAceeasiMoneda() {
		assertTrue(Suma.lei(90).compareTo(Suma.lei(100)) < 0);
	}

	@Test
	void perioada_calculeazaNumarZileCuCapeteIncluse() {
		Perioada p = new Perioada(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 15));
		assertEquals(14, p.numarZile());
	}

	@Test
	void perioada_refuzaSfarsitInainteDeInceput() {
		assertThrows(IllegalArgumentException.class,
				() -> new Perioada(LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 5)));
	}

	@Test
	void perioada_detecteazaSuprapunere() {
		Perioada p1 = new Perioada(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 14));
		Perioada p2 = new Perioada(LocalDate.of(2026, 11, 14), LocalDate.of(2026, 11, 28));
		assertTrue(p1.seSuprapuneCu(p2));
	}

	@Test
	void perioada_returneazaFalsePentruPerioadeDisjuncte() {
		Perioada p1 = new Perioada(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 14));
		Perioada p2 = new Perioada(LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 28));
		assertFalse(p1.seSuprapuneCu(p2));
	}

	@Test
	void cif_acceptaCuPrefixRoSiNormalizeaza() {
		assertEquals("18547290", new CIF(" ro 18547290 ").getValoare());
	}

	@Test
	void cif_refuzaCifraDeControlInvalida() {
		assertThrows(IllegalArgumentException.class, () -> new CIF("RO18547291"));
	}

	@Test
	void iban_acceptaSiNormalizeazaIbanValid() {
		assertEquals("RO49AAAA1B31007593840000", new IBAN("ro49 aaaa 1b31 0075 9384 0000").getValoare());
	}

	@Test
	void iban_refuzaCifraDeControlMod97Invalida() {
		assertThrows(IllegalArgumentException.class, () -> new IBAN("RO49AAAA1B31007593840001"));
	}

	@Test
	void cursBnr_convertesteEuroInLei() {
		CursBNR curs = new CursBNR(Moneda.EUR, new BigDecimal("4.9750"), LocalDate.of(2026, 11, 2));
		assertEquals(Suma.lei("4975.00"), curs.converteste(Suma.euro("1000")));
	}

	@Test
	void cursBnr_refuzaAltaMoneda() {
		CursBNR curs = new CursBNR(Moneda.EUR, new BigDecimal("4.9750"), LocalDate.of(2026, 11, 2));
		assertThrows(IllegalArgumentException.class, () -> curs.converteste(Suma.lei(100)));
	}

	@Test
	void abatere_depasesteCandTreceDe15ProcenteSi500Lei() {
		Abatere a = Abatere.intre(Suma.lei(9600), Suma.lei(12000)); // 20% si 2400 lei
		assertTrue(a.depaseste(PragAbatere.implicit()));
	}

	@Test
	void abatere_nuDepasesteCandSumaEsteSub500Lei() {
		Abatere a = Abatere.intre(Suma.lei(1000), Suma.lei(1200)); // 16.67%, dar doar 200 lei
		assertFalse(a.depaseste(PragAbatere.implicit()));
	}

	@Test
	void abatere_nuDepasesteCandProcentulEsteSub15() {
		Abatere a = Abatere.intre(Suma.lei(9400), Suma.lei(10000)); // 600 lei (>500), dar doar 6% (<15%)
		assertFalse(a.depaseste(PragAbatere.implicit()));
	}

	@Test
	void abatere_prognozatZeroVerificaDoarPragulDe500Lei() {
		Abatere a = Abatere.intre(Suma.lei(600), Suma.lei(0));
		assertNull(a.procent());
		assertTrue(a.depaseste(PragAbatere.implicit()));
	}
}
