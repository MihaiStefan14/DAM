package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.DomainEvent;
import org.vivias.domain.services.IRegistruCasaEntityFactory;
import org.vivias.domain.services.IValidatingRegistruCasaDomainService;
import org.vivias.domain.shared.Suma;

/*
 * VALIDATION Service Tests (Simple Facade & Event-based).
 * Fiecare @Test verifica o singura regula JSR-380 sau de agregat, complet independent.
 */
@SpringBootTest
public class Test4_ValidatingDomainService {

	@Autowired @Qualifier("RegistruCasaEntityFactoryBase")
	private IRegistruCasaEntityFactory entityFactory;

	@Autowired
	private IValidatingRegistruCasaDomainService validatorService;

	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;

	private RegistruCasa registruNou(long soldDeschidere) {
		return entityFactory.buildRegistruCasa(LocalDate.of(2020, 1, 1), Suma.lei(soldDeschidere));
	}

	@Test
	void registruValid_nuAreViolariJsr380() {
		RegistruCasa registru = registruNou(100);
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(50), Suma.lei(200)));
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(20), "Dispozitie nr. 1");

		assertTrue(validatorService.validate(registru).isEmpty());
		assertDoesNotThrow(() -> validatorService.validateWithException(registru));
	}

	@Test
	void jsr380_respingeSoldDeschidereNull() {
		RegistruCasa registru = registruNou(100);
		registru.setSoldDeschidere(null);

		assertFalse(validatorService.validate(registru).isEmpty());
	}

	@Test
	void jsr380_respingeSoldDeschidereNegativ() {
		RegistruCasa registru = registruNou(-10);
		assertFalse(validatorService.validate(registru).isEmpty());
	}

	@Test
	void jsr380_respingeRaportZCuNumarInvalid() {
		RegistruCasa registru = registruNou(100);
		registru.ataseazaRaportZ(new RaportZ(0, Suma.lei(0), Suma.lei(10)));

		assertFalse(validatorService.validate(registru).isEmpty());
	}

	@Test
	void jsr380_respingeOperatiuneCuDocumentGol() {
		RegistruCasa registru = registruNou(100);
		registru.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(20), "   ");

		assertFalse(validatorService.validate(registru).isEmpty());
	}

	@Test
	void regulaAgregat_respingeSoldScripticNegativ() {
		RegistruCasa registru = registruNou(100);
		registru.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(150), "Dispozitie 1");

		RuntimeException ex = assertThrows(RuntimeException.class,
				() -> validatorService.validateRegistruCasaAggregate(registru));
		assertEquals("Soldul scriptic al casei nu poate fi negativ!", ex.getMessage());
	}

	@Test
	void regulaAgregat_respingeInchidereFaraRaportZ() {
		RegistruCasa registru = registruNou(100);
		registru.setSoldFaptic(Suma.lei(100));
		registru.setStare(StareRegistru.INCHIS);

		RuntimeException ex = assertThrows(RuntimeException.class,
				() -> validatorService.validateRegistruCasaAggregate(registru));
		assertEquals("Lipsește raportul Z", ex.getMessage());
	}

	@Test
	void regulaAgregat_respingeInchidereCuDiferentaNejustificataSauNeaprobata() {
		RegistruCasa registru = registruNou(100);
		registru.ataseazaRaportZ(new RaportZ(1, Suma.lei(0), Suma.lei(50)));
		registru.setSoldFaptic(Suma.lei(140));
		registru.setStare(StareRegistru.INCHIS);

		assertThrows(RuntimeException.class, () -> validatorService.validateRegistruCasaAggregate(registru));
	}

	@Test
	void eventValidation_acceptaRegistruValid() {
		RegistruCasa registruValid = registruNou(100);
		assertDoesNotThrow(() -> applicationEventPublisher.publishEvent(new DomainEvent(this, registruValid)));
	}

	@Test
	void eventValidation_respingeRegistruInvalid() {
		RegistruCasa registruInvalid = registruNou(100);
		registruInvalid.setSoldDeschidere(null);
		assertThrows(RuntimeException.class,
				() -> applicationEventPublisher.publishEvent(new DomainEvent(this, registruInvalid)));
	}
}
