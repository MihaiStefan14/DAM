package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.AvansSpreDecontare;
import org.vivias.domain.casierie.DepunereNumerar;
import org.vivias.domain.casierie.IncasareCard;
import org.vivias.domain.casierie.StareAvans;
import org.vivias.domain.casierie.StareCard;
import org.vivias.domain.casierie.StareDepunere;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IAvansSpreDecontareRepository;
import org.vivias.infrastructure.IDepunereNumerarRepository;
import org.vivias.infrastructure.IIncasareCardRepository;

import jakarta.persistence.EntityManager;

/*
 * Spring Data JPA Repository Tests pentru contextul Casierie si incasari.
 * Fiecare @Test verifica o singura interogare/persistare, izolat prin @Transactional.
 */
@SpringBootTest
@Transactional
public class TestCasierieRepositories {

	@Autowired private IAvansSpreDecontareRepository avansRepository;
	@Autowired private IDepunereNumerarRepository depunereRepository;
	@Autowired private IIncasareCardRepository incasareCardRepository;
	@Autowired private EntityManager em;

	@Test
	void avansRepository_persistaDecontarea() {
		AvansSpreDecontare avans = avansRepository
				.save(AvansSpreDecontare.acorda(7L, Suma.lei(1000), "Marfa depozit", LocalDate.of(2035, 1, 5)));
		avans.deconteaza(Suma.lei(820));
		avansRepository.save(avans);
		em.flush();
		em.clear();

		AvansSpreDecontare citit = avansRepository.findById(avans.getIdAvans()).orElseThrow();
		assertEquals(StareAvans.DECONTAT, citit.getStare());
		assertEquals(Suma.lei(820), citit.getCheltuieli());
	}

	@Test
	void avansRepository_cautaDupaAngajatSiData() {
		avansRepository.save(AvansSpreDecontare.acorda(9L, Suma.lei(500), "Transport", LocalDate.of(2035, 1, 6)));
		em.flush();
		em.clear();

		assertEquals(1, avansRepository.findByIdAngajatAndDataAcordare(9L, LocalDate.of(2035, 1, 6)).size());
	}

	@Test
	void depunereRepository_gasesteUltimaPropunere() {
		DepunereNumerar depunere = depunereRepository
				.save(DepunereNumerar.propune(Suma.lei(500), LocalDate.of(2035, 1, 5)));
		em.flush();
		em.clear();

		assertEquals(depunere.getIdDepunere(),
				depunereRepository.findFirstByStareOrderByDataDesc(StareDepunere.PROPUSA).getIdDepunere());
	}

	@Test
	void depunereRepository_filtreazaDupaStare() {
		DepunereNumerar depunere = depunereRepository
				.save(DepunereNumerar.propune(Suma.lei(500), LocalDate.of(2035, 1, 7)));
		depunere.marcheazaDepusa();
		depunereRepository.save(depunere);
		em.flush();
		em.clear();

		assertEquals(1, depunereRepository.findByStare(StareDepunere.IN_TRANZIT).size());
	}

	@Test
	void incasareCardRepository_persistaDecontareaSiGasesteDupaData() {
		IncasareCard card = incasareCardRepository.save(new IncasareCard(LocalDate.of(2035, 1, 5), Suma.lei(1000)));
		card.confirmaDecontarea(Suma.lei(985));
		incasareCardRepository.save(card);
		em.flush();
		em.clear();

		IncasareCard citit = incasareCardRepository.findByDataVanzare(LocalDate.of(2035, 1, 5));
		assertEquals(StareCard.DECONTATA, citit.getStare());
		assertEquals(Suma.lei(985), citit.getSumaPrimita());
	}
}
