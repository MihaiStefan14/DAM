package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.plati.ExtrasCont;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.plati.IncasareAsteptata;
import org.vivias.domain.plati.ObligatieFiscala;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.SensTranzactie;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.plati.StatPlata;
import org.vivias.domain.plati.SursaIncasare;
import org.vivias.domain.plati.TipObligatie;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.services.IScadentarDomainService;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IExtrasContRepository;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IIncasareAsteptataRepository;
import org.vivias.infrastructure.IObligatieFiscalaRepository;
import org.vivias.infrastructure.IPlataRepository;
import org.vivias.infrastructure.IStatPlataRepository;

import jakarta.persistence.EntityManager;

/*
 * Spring Data JPA Repository & ScadentarService Tests pentru contextul Plati si relatia cu banca.
 * Fiecare @Test verifica o singura interogare/regula, izolat prin @Transactional + flush/clear.
 */
@SpringBootTest
@Transactional
public class TestPlatiRepositories {

	private static final String CIF_VALID = "RO18547290";
	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@Autowired private IFurnizorRepository furnizorRepository;
	@Autowired private IFacturaFurnizorRepository facturaRepository;
	@Autowired private IPlataRepository plataRepository;
	@Autowired private IObligatieFiscalaRepository obligatieRepository;
	@Autowired private IStatPlataRepository statPlataRepository;
	@Autowired private IExtrasContRepository extrasRepository;
	@Autowired private IIncasareAsteptataRepository incasareAsteptataRepository;
	@Autowired private IScadentarDomainService scadentarService;
	@Autowired private EntityManager em;

	@Test
	void furnizorRepository_gasesteDupaCif() {
		Furnizor f = furnizorRepository.save(new Furnizor(new CIF(CIF_VALID), "Depozit Iasi", new IBAN(IBAN_VALID), 30));
		em.flush();
		em.clear();

		assertEquals(f.getIdPartener(), furnizorRepository.findByCifValoare("18547290").getIdPartener());
	}

	@Test
	void furnizorRepository_refuzaCifDuplicat() {
		furnizorRepository.save(new Furnizor(new CIF(CIF_VALID), "Depozit Iasi", new IBAN(IBAN_VALID), 30));
		em.flush();

		assertThrows(DataIntegrityViolationException.class, () -> furnizorRepository.saveAndFlush(
				new Furnizor(new CIF(CIF_VALID), "Alt Furnizor", new IBAN(IBAN_VALID), 15)));
	}

	@Test
	void facturaRepository_cautaNeachitateInInterval() {
		Furnizor f = furnizorRepository.save(new Furnizor(new CIF(CIF_VALID), "Depozit Iasi", new IBAN(IBAN_VALID), 30));
		facturaRepository.save(new FacturaFurnizor(f.getIdPartener(), "F-102", LocalDate.of(2035, 3, 1),
				LocalDate.of(2035, 3, 20), Suma.lei(4000)));
		em.flush();
		em.clear();

		assertEquals(1, facturaRepository
				.findNeachitateCuScadentaIntre(LocalDate.of(2035, 3, 15), LocalDate.of(2035, 3, 25)).size());
	}

	@Test
	void facturaRepository_refuzaNumarDuplicatLaAcelasiFurnizor() {
		Furnizor f = furnizorRepository.save(new Furnizor(new CIF(CIF_VALID), "Depozit Iasi", new IBAN(IBAN_VALID), 30));
		facturaRepository.save(new FacturaFurnizor(f.getIdPartener(), "F-102", LocalDate.of(2035, 3, 1),
				LocalDate.of(2035, 3, 20), Suma.lei(4000)));
		em.flush();

		assertThrows(DataIntegrityViolationException.class, () -> facturaRepository.saveAndFlush(
				new FacturaFurnizor(f.getIdPartener(), "F-102", LocalDate.of(2035, 3, 2),
						LocalDate.of(2035, 3, 25), Suma.lei(100))));
	}

	@Test
	void plataRepository_cautaDupaPrognozaSiStare() {
		Plata plata = Plata.propune(41L, "Furnizor SRL", new IBAN(IBAN_VALID), Suma.lei(1200),
				LocalDate.of(2035, 3, 30), 77L, UUID.randomUUID());
		plataRepository.save(plata);
		em.flush();
		em.clear();

		assertEquals(1, plataRepository.findByIdPrognozaSursaAndStare(77L, StarePlata.PROPUSA).size());
	}

	@Test
	void plataRepository_verificaIdempotentaDupaEventSursaId() {
		UUID eventId = UUID.randomUUID();
		Plata plata = Plata.propune(42L, "Furnizor SRL", new IBAN(IBAN_VALID), Suma.lei(1200),
				LocalDate.of(2035, 3, 30), 77L, eventId);
		plataRepository.save(plata);
		em.flush();
		em.clear();

		assertTrue(plataRepository.existsByEventSursaId(eventId));
	}

	@Test
	void obligatieRepository_confirmaSumaSiInterogheazaInterval() {
		ObligatieFiscala tva = obligatieRepository.save(new ObligatieFiscala(TipObligatie.TVA,
				new Perioada(LocalDate.of(2035, 2, 1), LocalDate.of(2035, 2, 28)),
				Suma.lei(1800), LocalDate.of(2035, 3, 25)));
		tva.confirmaSuma(Suma.lei(1750));
		obligatieRepository.save(tva);
		em.flush();
		em.clear();

		List<ObligatieFiscala> gasite = obligatieRepository
				.findByScadentaBetweenOrderByScadentaAsc(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 31));
		assertEquals(1, gasite.size());
		assertFalse(gasite.get(0).isEstimata());
		assertEquals(Suma.lei(1750), gasite.get(0).getSuma());
	}

	@Test
	void statPlataRepository_persistaYearMonthSiLinii() {
		StatPlata stat = new StatPlata(YearMonth.of(2035, 3));
		stat.adaugaLinie(7L, Suma.lei(3500), new IBAN(IBAN_VALID));
		stat.adaugaLinie(8L, Suma.lei(3200), new IBAN(IBAN_VALID));
		statPlataRepository.save(stat);
		em.flush();
		em.clear();

		StatPlata citit = statPlataRepository.findByLuna(YearMonth.of(2035, 3));
		assertEquals(Suma.lei(6700), citit.totalNet());
		assertEquals(2, citit.getLinii().size());
	}

	@Test
	void extrasRepository_verificaExistentaDupaData() {
		LocalDate data = LocalDate.of(2035, 3, 29);
		extrasRepository.save(new ExtrasCont(data, Suma.lei(12000)));
		em.flush();
		em.clear();

		assertTrue(extrasRepository.existsByData(data));
	}

	@Test
	void extrasRepository_gasesteTranzactiiNereconciliate() {
		ExtrasCont extras = new ExtrasCont(LocalDate.of(2035, 3, 30), Suma.lei(12000));
		extras.adaugaTranzactie(Suma.lei(4000), "OP plata F-102", SensTranzactie.DEBIT);
		extras.adaugaTranzactie(Suma.lei(500), "Depunere numerar", SensTranzactie.CREDIT);
		extras = extrasRepository.save(extras);
		extras.marcheazaReconciliata(extras.getTranzactii().get(0).getId());
		extrasRepository.save(extras);
		em.flush();
		em.clear();

		assertEquals(1, extrasRepository.findTranzactiiNereconciliate().size());
	}

	@Test
	void extrasRepository_refuzaExtrasDuplicatInAceeasiZi() {
		LocalDate data = LocalDate.of(2035, 3, 31);
		extrasRepository.save(new ExtrasCont(data, Suma.lei(12000)));
		em.flush();

		assertThrows(DataIntegrityViolationException.class,
				() -> extrasRepository.saveAndFlush(new ExtrasCont(data, Suma.lei(1000))));
	}

	@Test
	void incasareAsteptataRepository_filtreazaNeconfirmatele() {
		IncasareAsteptata inc = incasareAsteptataRepository
				.save(new IncasareAsteptata(SursaIncasare.DEPUNERE, "12", Suma.lei(500), LocalDate.of(2035, 3, 30)));
		em.flush();
		em.clear();
		assertEquals(1, incasareAsteptataRepository.findByConfirmataFalse().size());

		IncasareAsteptata citita = incasareAsteptataRepository.findById(inc.getId()).orElseThrow();
		citita.confirma(Suma.lei(500));
		incasareAsteptataRepository.save(citita);
		em.flush();
		em.clear();
		assertTrue(incasareAsteptataRepository.findByConfirmataFalse().isEmpty());
	}

	@Test
	void scadentarService_includeFacturiObligatiiSiSalarii() {
		facturaRepository.save(new FacturaFurnizor(5L, "F-RON", LocalDate.of(2035, 5, 10),
				LocalDate.of(2035, 6, 5), Suma.lei(1000)));
		obligatieRepository.save(new ObligatieFiscala(TipObligatie.TVA,
				new Perioada(LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 31)),
				Suma.lei(2000), LocalDate.of(2035, 6, 6)));
		StatPlata stat = new StatPlata(YearMonth.of(2035, 5));
		stat.adaugaLinie(7L, Suma.lei(4500), new IBAN(IBAN_VALID));
		statPlataRepository.save(stat);
		em.flush();
		em.clear();

		List<Scadenta> scadente = scadentarService.listaScadente(
				new Perioada(LocalDate.of(2035, 6, 4), LocalDate.of(2035, 6, 15)));

		assertEquals(3, scadente.size());
		assertEquals(TipScadenta.FACTURA, scadente.get(0).tip());
		assertEquals(TipScadenta.TVA, scadente.get(1).tip());
		assertEquals(TipScadenta.SALARII, scadente.get(2).tip());
	}

	@Test
	void scadentarService_mutaScadentaDinWeekendPeLuni() {
		// 2035-06-02 este sambata -> mutat luni 2035-06-04
		facturaRepository.save(new FacturaFurnizor(5L, "F-WKND", LocalDate.of(2035, 5, 10),
				LocalDate.of(2035, 6, 2), Suma.lei(1500)));
		em.flush();
		em.clear();

		List<Scadenta> scadente = scadentarService.listaScadente(
				new Perioada(LocalDate.of(2035, 6, 4), LocalDate.of(2035, 6, 10)));

		assertEquals(1, scadente.size());
		assertEquals(LocalDate.of(2035, 6, 4), scadente.get(0).data());
	}

	@Test
	void scadentarService_convertesteFacturaInEuroLaCursBnr() {
		facturaRepository.save(new FacturaFurnizor(5L, "F-EUR", LocalDate.of(2035, 5, 10),
				LocalDate.of(2035, 6, 5), Suma.euro("1000")));
		em.flush();
		em.clear();

		List<Scadenta> scadente = scadentarService.listaScadente(
				new Perioada(LocalDate.of(2035, 6, 4), LocalDate.of(2035, 6, 10)),
				new CursBNR(Moneda.EUR, new BigDecimal("5.00"), LocalDate.of(2035, 6, 5)));

		assertEquals(1, scadente.size());
		assertEquals(Suma.lei("5000.00"), scadente.get(0).suma());
	}
}
