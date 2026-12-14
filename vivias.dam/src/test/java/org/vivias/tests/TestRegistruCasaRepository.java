package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.OperatiuneCasa;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.IRegistruCasaEntityFactory;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaRepository;

import jakarta.persistence.EntityManager;

/*
 * Spring Data JPA Repository Tests pentru IRegistruCasaRepository.
 * Fiecare @Test verifica o singura interogare/regula, izolat prin @Transactional + flush/clear.
 */
@SpringBootTest
@Transactional
public class TestRegistruCasaRepository {

	@Autowired @Qualifier("RegistruCasaEntityFactoryBase")
	private IRegistruCasaEntityFactory entityFactory;

	@Autowired
	private IRegistruCasaRepository entityRepository;

	@Autowired
	private PlafoaneNumerar plafoane;

	@Autowired
	private EntityManager em;

	private RegistruCasa registru(LocalDate data, boolean inchis) {
		RegistruCasa registru = entityFactory.buildRegistruCasa(data, Suma.lei(1000));
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(300), Suma.lei(500)));
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Dispozitie de plata nr. 1",
				98L, null);
		if (inchis) {
			registru.incepeInchiderea();
			registru.introduceSoldFaptic(Suma.lei(1200));
			registru.inchide(plafoane);
		}
		return entityRepository.save(registru);
	}

	@Test
	void saveSiFindById_persistaSiReconstituieOperatiunileInOrdine() {
		long countInitial = entityRepository.count();
		RegistruCasa salvat = registru(LocalDate.of(2033, 1, 10), false);
		em.flush();
		em.clear();

		assertEquals(countInitial + 1, entityRepository.count());
		RegistruCasa citit = entityRepository.findById(salvat.getIdRegistru()).orElseThrow();
		assertEquals(2, citit.getOperatii().size());
		assertEquals(Suma.lei(1200), citit.calculeazaSoldScriptic());
	}

	@Test
	void findByData_gasesteRegistrulExistent() {
		registru(LocalDate.of(2033, 2, 10), false);
		em.flush();
		em.clear();

		RegistruCasa gasit = entityRepository.findByData(LocalDate.of(2033, 2, 10));
		assertNotNull(gasit);
		assertEquals(StareRegistru.DESCHIS, gasit.getStare());
	}

	@Test
	void findByData_intoarceNullCandNuExista() {
		assertNull(entityRepository.findByData(LocalDate.of(2033, 2, 9)));
	}

	@Test
	void findByStare_filtreazaDoarRegistreleCuStareaCeruta() {
		registru(LocalDate.of(2033, 2, 11), true);
		em.flush();
		em.clear();

		List<RegistruCasa> inchise = entityRepository.findByStare(StareRegistru.INCHIS);
		assertTrue(inchise.stream().anyMatch(r -> r.getData().equals(LocalDate.of(2033, 2, 11))));
		assertTrue(inchise.stream().allMatch(r -> r.getStare() == StareRegistru.INCHIS));
	}

	@Test
	void findInchiseInainte_intoarceZileleInchiseInOrdineDescrescatoareADatei() {
		registru(LocalDate.of(2033, 3, 10), true);
		registru(LocalDate.of(2033, 3, 11), true);
		registru(LocalDate.of(2033, 3, 12), false);
		em.flush();
		em.clear();

		List<RegistruCasa> inchise = entityRepository.findInchiseInainte(LocalDate.of(2033, 3, 13));
		assertEquals(LocalDate.of(2033, 3, 11), inchise.get(0).getData());
		assertEquals(LocalDate.of(2033, 3, 10), inchise.get(1).getData());
	}

	@Test
	void findOperatiiByIdRegistru_intoarceOperatiunileOrdonate() {
		RegistruCasa r = registru(LocalDate.of(2033, 3, 15), false);
		em.flush();
		em.clear();

		List<OperatiuneCasa> operatii = entityRepository.findOperatiiByIdRegistru(r.getIdRegistru());
		assertEquals(2, operatii.size());
		assertEquals(TipOperatiune.INCASARE_NUMERAR, operatii.get(0).getTip());
		assertEquals(TipOperatiune.PLATA_FURNIZOR, operatii.get(1).getTip());
	}

	@Test
	void deleteById_stergeInCascadaSiOperatiunile() {
		RegistruCasa r = registru(LocalDate.of(2033, 4, 10), false);
		Long idRegistru = r.getIdRegistru();
		em.flush();
		em.clear();

		entityRepository.deleteById(idRegistru);
		em.flush();
		em.clear();

		assertTrue(entityRepository.findById(idRegistru).isEmpty());
		assertTrue(entityRepository.findOperatiiByIdRegistru(idRegistru).isEmpty());
	}

	@Test
	void uniqueData_aruncaExceptieLaDouaRegistreCuAceeasiDataInDb() {
		LocalDate data = LocalDate.of(2033, 5, 10);
		registru(data, false);
		em.flush();

		assertThrows(DataIntegrityViolationException.class, () -> {
			entityRepository.saveAndFlush(entityFactory.buildRegistruCasa(data, Suma.lei(200)));
		});
	}
}
