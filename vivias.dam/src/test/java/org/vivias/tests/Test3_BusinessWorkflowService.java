package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.casierie.ZiCasaInchisaEvent;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * WORKFLOW Business Service Tests (Strategy: Simple-Facade).
 * Fiecare @Test verifica o singura actiune sau regula de business, izolat prin @Transactional.
 */
@SpringBootTest
@Transactional
@RecordApplicationEvents
public class Test3_BusinessWorkflowService {

	@Autowired @Qualifier("PlanningRegistruCasaBusinessWorkflowServiceFacade")
	private IPlanningRegistruCasaBusinessWorkflowService workflowService;

	@Autowired
	private IRegistruCasaRepository entityRepository;

	@Autowired
	private ApplicationEvents applicationEvents;

	private Long registruCuRaportZ(LocalDate data, long numerar, long plati) {
		Long idRegistru = workflowService.deschideRegistruInitial(data, Suma.lei(400));
		workflowService.ataseazaRaportZ(idRegistru, 1, Suma.lei(300), Suma.lei(numerar));
		if (plati > 0)
			workflowService.inregistreazaOperatiune(idRegistru, TipOperatiune.PLATA_FURNIZOR, Suma.lei(plati),
					"Dispozitie de plata nr. 7");
		return idRegistru;
	}

	@Test
	void deschideRegistru_preiaSoldulFinalAlZileiInchiseAnterioare() {
		Long idAzi = registruCuRaportZ(LocalDate.of(2030, 11, 3), 650, 50);
		workflowService.inchideZi(idAzi, Suma.lei(1000));

		Long idMaine = workflowService.deschideRegistru(LocalDate.of(2030, 11, 4));
		assertEquals(Suma.lei(1000), workflowService.getRegistruSumar(idMaine).getSoldDeschidere());
	}

	@Test
	void deschideRegistru_faraZiInchisaAnterioaraEsteRefuzat() {
		assertThrows(IllegalStateException.class, () -> workflowService.deschideRegistru(LocalDate.of(2020, 1, 1)));
	}

	@Test
	void deschideRegistruInitial_refuzaDouaRegistreInAceeasiZi() {
		LocalDate data = LocalDate.of(2030, 11, 5);
		workflowService.deschideRegistruInitial(data, Suma.lei(100));

		assertThrows(IllegalStateException.class, () -> workflowService.deschideRegistruInitial(data, Suma.lei(100)));
	}

	@Test
	void deschideRegistruInitial_refuzaSoldNegativPrinValidare() {
		assertThrows(RuntimeException.class,
				() -> workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 6), Suma.lei(-5)));
	}

	@Test
	void ataseazaRaportZ_valideazaSiRefuzaNumarZero() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 7), Suma.lei(400));
		assertThrows(RuntimeException.class,
				() -> workflowService.ataseazaRaportZ(id, 0, Suma.lei(100), Suma.lei(200)));
	}

	@Test
	void ataseazaRaportZ_refuzaAlDoileaRaportZInAceeasiZi() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 8), 100, 0);
		assertThrows(IllegalStateException.class,
				() -> workflowService.ataseazaRaportZ(id, 2, Suma.lei(0), Suma.lei(10)));
	}

	@Test
	void inregistreazaOperatiune_atribuieIdLocalSiActualizeazaSoldulScriptic() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 9), 100, 0);
		Integer opId = workflowService.inregistreazaOperatiune(id, TipOperatiune.AVANS, Suma.lei(30),
				"Dispozitie de plata nr. 8");

		assertEquals(2, opId);
		assertEquals(Suma.lei(470), workflowService.getRegistruSumar(id).getSoldScriptic());
	}

	@Test
	void inregistreazaOperatiune_refuzaIncasareNumerarManuala() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 10), Suma.lei(400));
		assertThrows(IllegalArgumentException.class, () -> workflowService.inregistreazaOperatiune(id,
				TipOperatiune.INCASARE_NUMERAR, Suma.lei(20), "Chitanta"));
	}

	@Test
	void inregistreazaOperatiune_refuzaMonedaDiferita() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 11), Suma.lei(400));
		assertThrows(IllegalArgumentException.class, () -> workflowService.inregistreazaOperatiune(id,
				TipOperatiune.AVANS, Suma.euro("20"), "Dispozitie"));
	}

	@Test
	void inregistreazaOperatiune_refuzaDocumentGol() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 12), Suma.lei(400));
		assertThrows(RuntimeException.class, () -> workflowService.inregistreazaOperatiune(id,
				TipOperatiune.PLATA_FURNIZOR, Suma.lei(50), "   "));
	}

	@Test
	void inregistreazaOperatiune_refuzaSoldScripticNegativ() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 12), Suma.lei(400));
		assertThrows(RuntimeException.class, () -> workflowService.inregistreazaOperatiune(id,
				TipOperatiune.PLATA_FURNIZOR, Suma.lei(500), "Dispozitie valida"));
	}

	@Test
	void inchideZi_faraDiferente_inchideSiPublicaZiCasaInchisaEvent() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 13), 650, 50);

		StareRegistru stare = workflowService.inchideZi(id, Suma.lei(1000));

		assertEquals(StareRegistru.INCHIS, stare);
		RegistruCasa salvat = entityRepository.findById(id).orElseThrow();
		assertEquals(Suma.lei(1000), salvat.getSoldFaptic());

		ZiCasaInchisaEvent event = applicationEvents.stream(ZiCasaInchisaEvent.class).findFirst().orElse(null);
		assertNotNull(event);
		assertEquals(LocalDate.of(2030, 11, 13), event.getData());
		assertEquals(Suma.lei(1000), event.getSoldCasa());
	}

	@Test
	void inchideZi_soldPestePlafon_emitePropunereDeDepunere() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 14), 2100, 0);
		assertEquals(StareRegistru.INCHIS, workflowService.inchideZi(id, Suma.lei(2500)));

		ZiCasaInchisaEvent event = applicationEvents.stream(ZiCasaInchisaEvent.class).findFirst().orElseThrow();
		assertEquals(Suma.lei(500), event.getPropunereDepunere());
	}

	@Test
	void inchideZi_faraRaportZ_opresteInchidereaSiRamaneDeschis() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 11, 15), Suma.lei(400));

		IllegalStateException ex = assertThrows(IllegalStateException.class,
				() -> workflowService.inchideZi(id, Suma.lei(400)));
		assertEquals("Lipsește raportul Z", ex.getMessage());
		assertEquals(StareRegistru.DESCHIS, workflowService.getRegistruSumar(id).getStare());
	}

	@Test
	void aprobaRegularizare_faraNotaExplicativa_blocheazaInchiderea() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 16), 650, 50);
		assertEquals(StareRegistru.CU_DIFERENTE, workflowService.inchideZi(id, Suma.lei(950)));

		IllegalStateException ex = assertThrows(IllegalStateException.class,
				() -> workflowService.aprobaRegularizareSiFinalizeaza(id, 1L));
		assertEquals("Diferența de -50 lei trebuie justificată", ex.getMessage());
		assertEquals(0, applicationEvents.stream(ZiCasaInchisaEvent.class).count());
	}

	@Test
	void justificaSiAprobaRegularizare_finalizeazaInchidereaSiPublicaEveniment() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 17), 650, 50);
		workflowService.inchideZi(id, Suma.lei(950));
		workflowService.justificaDiferenta(id, "Rest dat gresit unui client");

		assertEquals(StareRegistru.INCHIS, workflowService.aprobaRegularizareSiFinalizeaza(id, 1L));
		ZiCasaInchisaEvent event = applicationEvents.stream(ZiCasaInchisaEvent.class).findFirst().orElseThrow();
		assertEquals(Suma.lei(950), event.getSoldCasa());
	}

	@Test
	void registruInchis_refuzaOperatiuneNoua() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 18), 100, 0);
		workflowService.inchideZi(id, Suma.lei(500));

		assertThrows(IllegalStateException.class, () -> workflowService.inregistreazaOperatiune(id,
				TipOperatiune.PLATA_FURNIZOR, Suma.lei(50), "Dispozitie tarzie"));
	}

	@Test
	void registruInchis_refuzaRaportZ() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 19), 100, 0);
		workflowService.inchideZi(id, Suma.lei(500));

		assertThrows(IllegalStateException.class,
				() -> workflowService.ataseazaRaportZ(id, 2, Suma.lei(0), Suma.lei(10)));
	}

	@Test
	void registruInchis_refuzaReinchidere() {
		Long id = registruCuRaportZ(LocalDate.of(2030, 11, 20), 100, 0);
		workflowService.inchideZi(id, Suma.lei(500));

		assertThrows(IllegalStateException.class, () -> workflowService.inchideZi(id, Suma.lei(500)));
	}

	@Test
	void getRegistruSumar_idInexistent_aruncaExceptie() {
		assertThrows(IllegalArgumentException.class, () -> workflowService.getRegistruSumar(-1L));
	}

	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void tranzactionalitate_operatiuneInvalidaFaceRollbackSiNuSalveazaInDb() {
		LocalDate data = LocalDate.of(2030, 11, 21);
		Long id = workflowService.deschideRegistruInitial(data, Suma.lei(100));
		try {
			assertThrows(RuntimeException.class, () -> workflowService.inregistreazaOperatiune(id,
					TipOperatiune.PLATA_FURNIZOR, Suma.lei(200), "Plata peste sold"));

			RegistruCasaSumarView sumar = workflowService.getRegistruSumar(id);
			assertEquals(0, sumar.getNumarOperatiuni());
			assertEquals(Suma.lei(100), sumar.getSoldScriptic());
		} finally {
			entityRepository.deleteById(id);
		}
	}
}
