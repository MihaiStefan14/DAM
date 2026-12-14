package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaAuditView;
import org.vivias.domain.casierie.RegistruCasaAuditView.EOperatiuneCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.IAuditingRegistruCasaBusinessWorkflowService;
import org.vivias.domain.services.IConsolidatingRegistruCasaSumarViewDomainService;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaAuditRepository;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * Teste de integrare Sprint 2 (Casierie): calcul sumar, validare + rollback, workflow CU5 si audit AOP.
 */
@SpringBootTest
@Transactional
public class Test2_CasierieServices {

	@Autowired @Qualifier("PlanningRegistruCasaBusinessWorkflowServiceFacade")
	private IPlanningRegistruCasaBusinessWorkflowService workflowService;

	@Autowired @Qualifier("proxyAuditedApplicationService")
	private IPlanningRegistruCasaBusinessWorkflowService auditedService;

	@Autowired @Qualifier("AuditingRegistruCasaApplicationServiceImpl")
	private IAuditingRegistruCasaBusinessWorkflowService auditService;

	@Autowired private IConsolidatingRegistruCasaSumarViewDomainService consolidatingService;
	@Autowired private IRegistruCasaRepository registruRepository;
	@Autowired private IRegistruCasaAuditRepository auditRepository;

	// Cardul din raportul Z nu intra in soldul scriptic, iar surplusul peste 2.000 lei devine propunere de depunere.
	@Test
	void soldScriptic_includeNumerarSiExcludeCard() {
		RegistruCasa r = new RegistruCasa(1L, LocalDate.of(2030, 10, 1), Suma.lei(1000));
		r.ataseazaRaportZ(new RaportZ(1, Suma.lei(400), Suma.lei(1500))); // card exclus; scriptic = 2500
		RegistruCasaSumarView sumar = consolidatingService.getRegistruCasaSumarViewDataOf(r);
		assertEquals(Suma.lei(2500), sumar.getSoldScriptic());
		assertEquals(Suma.lei(500), sumar.getPropunereDepunere()); // peste plafon intern 2000 lei
	}

	// O plata peste soldul casei este respinsa la validarea DomainEvent si face rollback tranzactional.
	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void validare_respingeSoldNegativSiFaceRollbackTranzactional() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 10, 2), Suma.lei(100));
		try {
			assertThrows(RuntimeException.class, () -> workflowService.inregistreazaOperatiune(id,
					TipOperatiune.PLATA_FURNIZOR, Suma.lei(200), "Plata peste sold"));
			RegistruCasaSumarView sumar = workflowService.getRegistruSumar(id);
			assertEquals(0, sumar.getNumarOperatiuni());
			assertEquals(Suma.lei(100), sumar.getSoldScriptic());
		} finally {
			registruRepository.deleteById(id);
		}
	}

	// Inchiderea zilei fara raport Z atasat este blocata cu IllegalStateException.
	@Test
	void inchideZi_faraRaportZRefuza() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 10, 3), Suma.lei(400));
		IllegalStateException ex = assertThrows(IllegalStateException.class,
				() -> workflowService.inchideZi(id, Suma.lei(400)));
		assertEquals("Lipsește raportul Z", ex.getMessage());
	}

	// Fluxul cu diferenta de casa: CU_DIFERENTE -> nota justificativa -> aprobare admin -> INCHIS.
	@Test
	void inchideZi_cuDiferentaCereJustificareSiAprobareAdmin() {
		Long id = workflowService.deschideRegistruInitial(LocalDate.of(2030, 10, 4), Suma.lei(400));
		workflowService.ataseazaRaportZ(id, 1, Suma.lei(300), Suma.lei(650));
		assertEquals(StareRegistru.CU_DIFERENTE, workflowService.inchideZi(id, Suma.lei(1000)));
		workflowService.justificaDiferenta(id, "Rest dat gresit");
		assertEquals(StareRegistru.INCHIS, workflowService.aprobaRegularizareSiFinalizeaza(id, 1L));
	}

	// Proxy-ul AOP scrie in jurnal la mutatii, dar ignora apelurile de citire (getRegistruSumar).
	@Test
	void aop_auditeazaMutatiiDarNuCitiri() {
		Long id = auditedService.deschideRegistruInitial(LocalDate.of(2030, 10, 5), Suma.lei(500));
		auditedService.inregistreazaOperatiune(id, TipOperatiune.AVANS, Suma.lei(50), "Disp 1");
		List<EOperatiuneCasa> inainteCitire = auditRepository.findByIdRegistruOrderByIdAsc(id).stream()
				.map(RegistruCasaAuditView::getOperatiune).toList();
		auditedService.getRegistruSumar(id);
		assertEquals(List.of(EOperatiuneCasa.REGISTRU_DESCHIS, EOperatiuneCasa.OPERATIUNE_INREGISTRATA), inainteCitire);
		assertEquals(inainteCitire.size(), auditService.getJurnalAudit().stream()
				.filter(a -> id.equals(a.getIdRegistru())).count());
	}
}
