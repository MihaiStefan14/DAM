package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.EvenimentCalendar;
import org.vivias.domain.prognoza.IntervalSold;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.prognoza.TipEveniment;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IEvenimentCalendarRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;

import jakarta.persistence.EntityManager;

/*
 * Spring Data JPA Repository Tests pentru contextul central Prognoza trezoreriei.
 * Fiecare @Test verifica o singura interogare sau constrangere DB, complet independent.
 */
@SpringBootTest
@Transactional
public class TestPrognozaRepositories {

	@Autowired private IPrognozaRepository prognozaRepository;
	@Autowired private IRealizatZilnicRepository realizatRepository;
	@Autowired private IEvenimentCalendarRepository calendarRepository;
	@Autowired private EntityManager em;

	private Prognoza prognozaAprobata(LocalDate start, LocalDate end) {
		Perioada perioada = new Perioada(start, end);
		List<EstimareZi> estimari = perioada.getInceput().datesUntil(perioada.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(0), Suma.lei(0), null))
				.toList();
		Prognoza p = Prognoza.creeaza(perioada, MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000),
				estimari, List.of());
		p.aproba(List.of());
		return prognozaRepository.save(p);
	}

	@Test
	void prognozaRepository_persistaZileSiRecomandariInOrdine() {
		Perioada saptamana = new Perioada(LocalDate.of(2035, 2, 1), LocalDate.of(2035, 2, 7));
		List<EstimareZi> estimari = saptamana.getInceput().datesUntil(saptamana.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(900),
						new IntervalSold(Suma.lei(800), Suma.lei(1000))))
				.toList();
		List<Scadenta> scadente = List.of(new Scadenta(41L, TipScadenta.FACTURA, Suma.lei(3000),
				LocalDate.of(2035, 2, 5)));

		Prognoza p = Prognoza.creeaza(saptamana, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1800),
				estimari, scadente);
		p.aproba(scadente);
		p = prognozaRepository.save(p);
		em.flush();
		em.clear();

		Prognoza citita = prognozaRepository.findById(p.getIdPrognoza()).orElseThrow();
		assertEquals(7, citita.getZile().size());
		assertEquals(1, citita.getRecomandari().size());
		assertEquals(Suma.lei(800), citita.getZile().get(0).getInterval().getMin());
	}

	@Test
	void prognozaRepository_findActiveSuprapuseGasesteSuprapunere() {
		prognozaAprobata(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 7));
		em.flush();
		em.clear();

		assertEquals(1, prognozaRepository
				.findActiveSuprapuse(LocalDate.of(2035, 3, 6), LocalDate.of(2035, 3, 20)).size());
	}

	@Test
	void prognozaRepository_findActiveSuprapuseIgnoraPerioadeDisjuncte() {
		prognozaAprobata(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 7));
		em.flush();
		em.clear();

		assertTrue(prognozaRepository
				.findActiveSuprapuse(LocalDate.of(2035, 3, 8), LocalDate.of(2035, 3, 15)).isEmpty());
	}

	@Test
	void realizatRepository_cautaPeIntervalDeDate() {
		realizatRepository.save(new RealizatZilnic(LocalDate.of(2035, 4, 15), Suma.lei(300), Suma.lei(700),
				SursaRealizat.RAPORT_Z, UUID.randomUUID()));
		em.flush();
		em.clear();

		assertEquals(1, realizatRepository
				.findByDataBetweenOrderByDataAsc(LocalDate.of(2035, 4, 1), LocalDate.of(2035, 4, 30)).size());
	}

	@Test
	void realizatRepository_verificaIdempotentaDupaEventSursaId() {
		UUID eventId = UUID.randomUUID();
		realizatRepository.save(new RealizatZilnic(LocalDate.of(2035, 4, 16), Suma.lei(300), Suma.lei(700),
				SursaRealizat.RAPORT_Z, eventId));
		em.flush();
		em.clear();

		assertTrue(realizatRepository.existsByEventSursaId(eventId));
	}

	@Test
	void realizatRepository_refuzaDouaInregistrariInAceeasiZi() {
		realizatRepository.save(new RealizatZilnic(LocalDate.of(2035, 4, 17), Suma.lei(300), Suma.lei(700),
				SursaRealizat.RAPORT_Z, null));
		em.flush();

		assertThrows(DataIntegrityViolationException.class, () -> realizatRepository.saveAndFlush(
				new RealizatZilnic(LocalDate.of(2035, 4, 17), Suma.lei(100), Suma.lei(200), SursaRealizat.IMPORT, null)));
	}

	@Test
	void calendarRepository_gasesteEvenimenteInPerioada() {
		calendarRepository.save(new EvenimentCalendar(new Perioada(LocalDate.of(2035, 5, 4), LocalDate.of(2035, 5, 4)),
				TipEveniment.MALL_INCHIS, "Inventar"));
		em.flush();
		em.clear();

		assertEquals(1, calendarRepository
				.findInPerioada(LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 7)).size());
	}
}
