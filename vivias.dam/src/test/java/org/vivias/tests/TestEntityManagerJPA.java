package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.shared.Suma;

import jakarta.persistence.EntityManager;

/*
 * JPA Mapping Tests prin EntityManager (@Transactional = rollback automat).
 */
@SpringBootTest
@Transactional
public class TestEntityManagerJPA {

	@Autowired
	private EntityManager em;

	private RegistruCasa registru(LocalDate data) {
		RegistruCasa registru = new RegistruCasa(null, data, Suma.lei(1000));
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(300), Suma.lei(500)));
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Dispozitie de plata nr. 1",
				98L, null);
		return registru;
	}

	@Test
	void persist_genereazaIdentificatoriDistincti() {
		RegistruCasa r1 = registru(LocalDate.of(2032, 1, 10));
		RegistruCasa r2 = registru(LocalDate.of(2032, 1, 11));
		em.persist(r1);
		em.persist(r2);
		em.flush();

		assertNotNull(r1.getIdRegistru());
		assertNotNull(r2.getIdRegistru());
		assertNotEquals(r1.getIdRegistru(), r2.getIdRegistru());
	}

	@Test
	void find_reconstituieDinBazaDeDateOperatiunileSiRaportulZDupaFlushClear() {
		RegistruCasa r = registru(LocalDate.of(2032, 1, 12));
		em.persist(r);
		em.flush();
		em.clear();

		RegistruCasa citit = em.find(RegistruCasa.class, r.getIdRegistru());
		assertEquals(2, citit.getOperatii().size());
		assertEquals(TipOperatiune.INCASARE_NUMERAR, citit.getOperatii().get(0).getTip());
		assertEquals(Long.valueOf(98), citit.getOperatii().get(1).getIdFactura());
		assertEquals(Suma.lei(300), citit.getRaportZ().getVanzariCard());
		assertEquals(StareRegistru.DESCHIS, citit.getStare());
		assertEquals(Suma.lei(1200), citit.calculeazaSoldScriptic());
	}

	@Test
	void jpql_interogheazaRegistreleDupaData() {
		em.persist(registru(LocalDate.of(2032, 2, 10)));
		em.persist(registru(LocalDate.of(2032, 2, 11)));
		em.flush();
		em.clear();

		List<RegistruCasa> registre = em
				.createQuery("SELECT r FROM RegistruCasa r WHERE r.data BETWEEN :d1 AND :d2", RegistruCasa.class)
				.setParameter("d1", LocalDate.of(2032, 2, 1))
				.setParameter("d2", LocalDate.of(2032, 2, 28))
				.getResultList();
		assertEquals(2, registre.size());
	}
}
