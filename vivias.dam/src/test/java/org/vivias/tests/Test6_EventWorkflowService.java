package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.application.services.WorkflowAction;
import org.vivias.application.services.WorkflowCallEvent;
import org.vivias.application.services.WorkflowResponseEvent;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipDiferenta;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.shared.Suma;

/*
 * WORKFLOW Business Service Tests (Strategy: Event-based).
 * Fiecare @Test pregateste preconditia si trimite UN SINGUR WorkflowCallEvent, complet independent.
 */
@SpringBootTest
@Transactional
@RecordApplicationEvents
public class Test6_EventWorkflowService {

	@Autowired @Qualifier("PlanningRegistruCasaBusinessWorkflowServiceFacade")
	private IPlanningRegistruCasaBusinessWorkflowService workflowService;

	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;

	@Autowired
	private ApplicationEvents applicationEvents;

	private Object cere(WorkflowAction actiune, Object... parametri) {
		applicationEventPublisher.publishEvent(new WorkflowCallEvent(this, parametri, actiune));
		List<WorkflowResponseEvent> toate = applicationEvents.stream(WorkflowResponseEvent.class).toList();
		WorkflowResponseEvent ultimul = toate.get(toate.size() - 1);
		assertEquals(actiune, ultimul.getWorkflowAction());
		return ultimul.getWorkflowParameters()[0];
	}

	@Test
	void event_deschideRegistruInitial() {
		Long id = (Long) cere(WorkflowAction.DESCHIDE_REGISTRU_INITIAL, LocalDate.of(2031, 2, 3), Suma.lei(1000));
		assertNotNull(id);
	}

	@Test
	void event_ataseazaRaportZ() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 4), Suma.lei(1000));
		Object soldScriptic = cere(WorkflowAction.ATASEAZA_RAPORT_Z, id, 1, Suma.lei(200), Suma.lei(500));
		assertEquals(Suma.lei(1500), soldScriptic);
	}

	@Test
	void event_inregistreazaOperatiune() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 5), Suma.lei(1000));
		Integer opId = (Integer) cere(WorkflowAction.INREGISTREAZA_OPERATIUNE, id, TipOperatiune.PLATA_FURNIZOR,
				Suma.lei(300), "Dispozitie nr. 1");
		assertEquals(1, opId);
	}

	@Test
	void event_inchideZi() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 6), Suma.lei(1000));
		workflowService.ataseazaRaportZ(id, 1, Suma.lei(200), Suma.lei(500));

		assertEquals(StareRegistru.CU_DIFERENTE, cere(WorkflowAction.INCHIDE_ZI, id, Suma.lei(1490)));
	}

	@Test
	void event_justificaDiferenta() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 7), Suma.lei(1000));
		workflowService.ataseazaRaportZ(id, 1, Suma.lei(200), Suma.lei(500));
		workflowService.inchideZi(id, Suma.lei(1490));

		assertEquals(StareRegistru.CU_DIFERENTE,
				cere(WorkflowAction.JUSTIFICA_DIFERENTA, id, "Rest dat gresit"));
	}

	@Test
	void event_aprobaRegularizare() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 8), Suma.lei(1000));
		workflowService.ataseazaRaportZ(id, 1, Suma.lei(200), Suma.lei(500));
		workflowService.inchideZi(id, Suma.lei(1490));
		workflowService.justificaDiferenta(id, "Rest dat gresit");

		assertEquals(StareRegistru.INCHIS, cere(WorkflowAction.APROBA_REGULARIZARE, id, 1L));
	}

	@Test
	void event_getRegistruSumar() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2031, 2, 9), Suma.lei(1000));
		workflowService.ataseazaRaportZ(id, 1, Suma.lei(200), Suma.lei(500));
		workflowService.inregistreazaOperatiune(id, TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Disp 1");
		workflowService.inchideZi(id, Suma.lei(1190));

		RegistruCasaSumarView sumar = (RegistruCasaSumarView) cere(WorkflowAction.GET_REGISTRU_SUMAR, id);
		assertEquals(Suma.lei(1200), sumar.getSoldScriptic());
		assertEquals(TipDiferenta.MINUS, sumar.getDiferentaTip());
		assertEquals(Suma.lei(10), sumar.getDiferentaValoare());
	}
}
