package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRegistruCasaEntityRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

import jakarta.persistence.EntityManager;

/*
 * Teste de persistenta Sprint 3: EntityManager, (Bonus) EntityRepositoryJPA si Spring Data JPA.
 */
@SpringBootTest
@Transactional
public class Test4_PersistenceJPA {

	@Autowired private EntityManager em;
	@Autowired private IRegistruCasaEntityRepository entityRepository;
	@Autowired private IRegistruCasaRepository registruRepository;
	@Autowired private IPrognozaRepository prognozaRepository;

	// EntityManager persista si reconstituie registrul impreuna cu operatiunile ordonate.
	@Test
	void entityManager_persistaSiReconstituieRegistruCuOperatiuni() {
		RegistruCasa r = new RegistruCasa(null, LocalDate.of(2032, 1, 10), Suma.lei(500));
		r.ataseazaRaportZ(new RaportZ(1, Suma.lei(100), Suma.lei(200)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Avans delegatie");
		em.persist(r);
		em.flush();
		em.clear();

		RegistruCasa gasit = em.find(RegistruCasa.class, r.getIdRegistru());
		assertEquals(2, gasit.getOperatii().size());
		assertEquals(Suma.lei(650), gasit.calculeazaSoldScriptic());
	}

	// Bonus Sprint 3: RegistruCasaEntityRepositoryJPA gaseste ultima zi inchisa (sarind peste cele deschise) si sterge corect.
	@Test
	void entityRepositoryJpaBonus_gasesteUltimaZiInchisaSiSterge() {
		RegistruCasa inchis = new RegistruCasa(null, LocalDate.of(2032, 2, 1), Suma.lei(500));
		inchis.ataseazaRaportZ(new RaportZ(1, Suma.lei(100), Suma.lei(200)));
		inchis.incepeInchiderea();
		inchis.introduceSoldFaptic(Suma.lei(700));
		inchis.inchide(PlafoaneNumerar.implicit());
		entityRepository.add(inchis);

		RegistruCasa deschis = entityRepository.add(new RegistruCasa(null, LocalDate.of(2032, 2, 2), Suma.lei(700)));
		em.flush();

		assertEquals(inchis.getData(), entityRepository.getUltimulInchisInainte(LocalDate.of(2032, 2, 3)).getData());
		assertTrue(entityRepository.remove(deschis));
		assertNull(entityRepository.getById(deschis.getIdRegistru()));
	}

	// Persista Prognoza cu cele doua colectii EAGER (@OrderColumn) si gaseste prognozele active suprapuse.
	@Test
	void prognozaRepo_persistaColectiiEagerSiGasesteSuprapuse() {
		LocalDate start = LocalDate.of(2035, 5, 7);
		Perioada p = new Perioada(start, start.plusDays(6));
		var est = p.getInceput().datesUntil(p.getSfarsit().plusDays(1))
				.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null)).toList();
		Prognoza pr = Prognoza.creeaza(p, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), est, List.of());
		pr.aproba(List.of(new Scadenta(10L, TipScadenta.FACTURA, Suma.lei(1200), start.plusDays(3))));
		pr = prognozaRepository.save(pr);
		em.flush();
		em.clear();

		Prognoza incarcata = prognozaRepository.findById(pr.getIdPrognoza()).orElseThrow();
		assertEquals(7, incarcata.getZile().size());
		assertEquals(1, incarcata.getRecomandari().size());
		assertEquals(1, prognozaRepository.findActiveSuprapuse(start.plusDays(2), start.plusDays(4)).size());
	}

	// Constrangerea UNIQUE pe data registrului impiedica salvarea a doua registre in aceeasi zi.
	@Test
	void registruRepo_refuzaDataDuplicata() {
		LocalDate data = LocalDate.of(2033, 3, 1);
		registruRepository.saveAndFlush(new RegistruCasa(null, data, Suma.lei(200)));
		assertThrows(DataIntegrityViolationException.class,
				() -> registruRepository.saveAndFlush(new RegistruCasa(null, data, Suma.lei(300))));
	}
}
