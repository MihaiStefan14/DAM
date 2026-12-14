package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.services.IRegistruCasaEntityFactory;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaEntityRepository;

import jakarta.persistence.EntityManager;

/*
 * (Bonus) Complete JPA Repository Tests: IRegistruCasaEntityRepository cu EntityManager.
 * Fiecare @Test verifica o singura operatie CRUD, complet independent.
 */
@SpringBootTest
@Transactional
public class TestRegistruCasaEntityRepositoryJPA {

	@Autowired @Qualifier("RegistruCasaEntityFactoryBase")
	private IRegistruCasaEntityFactory entityFactory;

	@Autowired
	private IRegistruCasaEntityRepository entityRepository;

	@Autowired
	private PlafoaneNumerar plafoane;

	@Autowired
	private EntityManager em;

	private RegistruCasa registru(LocalDate data, long soldFaptic) {
		RegistruCasa registru = entityFactory.buildRegistruCasa(data, Suma.lei(1000));
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(300), Suma.lei(500)));
		if (soldFaptic > 0) {
			registru.incepeInchiderea();
			registru.introduceSoldFaptic(Suma.lei(soldFaptic));
			registru.inchide(plafoane);
		}
		return registru;
	}

	@Test
	void addSiGetById_persistaSiReconstituieAgregatul() {
		RegistruCasa registru = entityRepository.add(registru(LocalDate.of(2034, 1, 10), 0));
		em.flush();
		em.clear();

		assertNotNull(registru.getIdRegistru());
		RegistruCasa citit = entityRepository.getById(registru.getIdRegistru());
		assertEquals(LocalDate.of(2034, 1, 10), citit.getData());
		assertEquals(registru, entityRepository.get(registru));
	}

	@Test
	void addAll_cresteSizeSiApareInToCollection() {
		int sizeInitial = entityRepository.size();
		entityRepository.addAll(List.of(registru(LocalDate.of(2034, 1, 11), 0), registru(LocalDate.of(2034, 1, 12), 0)));
		em.flush();
		em.clear();

		assertEquals(sizeInitial + 2, entityRepository.size());
		assertEquals(sizeInitial + 2, entityRepository.toCollection().size());
	}

	@Test
	void getByData_gasesteRegistrulExistent() {
		entityRepository.add(registru(LocalDate.of(2034, 2, 10), 0));
		em.flush();
		em.clear();

		assertNotNull(entityRepository.getByData(LocalDate.of(2034, 2, 10)));
	}

	@Test
	void getByData_intoarceNullCandNuExista() {
		assertNull(entityRepository.getByData(LocalDate.of(2034, 2, 11)));
	}

	@Test
	void getUltimulInchisInainte_sareZileleDeschiseSiIntoarceCelMaiRecentInchis() {
		entityRepository.add(registru(LocalDate.of(2034, 2, 12), 1500));
		entityRepository.add(registru(LocalDate.of(2034, 2, 13), 1500));
		entityRepository.add(registru(LocalDate.of(2034, 2, 14), 0));
		em.flush();
		em.clear();

		RegistruCasa ultimul = entityRepository.getUltimulInchisInainte(LocalDate.of(2034, 2, 15));
		assertEquals(LocalDate.of(2034, 2, 13), ultimul.getData());
		assertEquals(Suma.lei(1500), ultimul.getSoldFaptic());
	}

	@Test
	void remove_stergeRegistrulExistent() {
		RegistruCasa registru = entityRepository.add(registru(LocalDate.of(2034, 3, 10), 0));
		em.flush();
		int size = entityRepository.size();

		assertTrue(entityRepository.remove(registru));
		em.flush();
		em.clear();

		assertEquals(size - 1, entityRepository.size());
		assertNull(entityRepository.getById(registru.getIdRegistru()));
	}

	@Test
	void remove_intoarceFalseLaAlDoileaApel() {
		RegistruCasa registru = entityRepository.add(registru(LocalDate.of(2034, 3, 11), 0));
		em.flush();
		entityRepository.remove(registru);
		em.flush();
		em.clear();

		assertFalse(entityRepository.remove(registru));
	}
}
