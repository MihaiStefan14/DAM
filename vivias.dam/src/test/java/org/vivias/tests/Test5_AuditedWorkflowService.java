package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.RegistruCasaAuditView.EOperatiuneCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.IAuditingRegistruCasaBusinessWorkflowService;
import org.vivias.domain.shared.Suma;

/*
 * Integrated AOP Auditing Tests: fiecare @Test verifica auditarea unei singure actiuni.
 */
@SpringBootTest
@Transactional
public class Test5_AuditedWorkflowService {

	@Autowired @Qualifier("proxyAuditedApplicationService")
	private IPlanningRegistruCasaBusinessWorkflowService auditedService;

	@Autowired @Qualifier("AuditingRegistruCasaApplicationServiceImpl")
	private IAuditingRegistruCasaBusinessWorkflowService auditService;

	private List<EOperatiuneCasa> operatiuniPentru(Long idRegistru) {
		return auditService.getJurnalAudit().stream()
				.filter(a -> idRegistru.equals(a.getIdRegistru()))
				.map(a -> a.getOperatiune())
				.toList();
	}

	@Test
	void aop_auditeazaDeschidereRegistru() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 5), Suma.lei(500));
		assertEquals(List.of(EOperatiuneCasa.REGISTRU_DESCHIS), operatiuniPentru(idRegistru));
	}

	@Test
	void aop_auditeazaAtasareRaportZ() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 6), Suma.lei(500));
		int inainte = operatiuniPentru(idRegistru).size();

		auditedService.ataseazaRaportZ(idRegistru, 1, Suma.lei(50), Suma.lei(100));

		List<EOperatiuneCasa> ops = operatiuniPentru(idRegistru);
		assertEquals(inainte + 1, ops.size());
		assertEquals(EOperatiuneCasa.RAPORT_Z_ATASAT, ops.get(ops.size() - 1));
	}

	@Test
	void aop_auditeazaInregistrareOperatiune() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 7), Suma.lei(500));
		auditedService.inregistreazaOperatiune(idRegistru, TipOperatiune.AVANS, Suma.lei(50), "Disp 1");

		List<EOperatiuneCasa> ops = operatiuniPentru(idRegistru);
		assertEquals(EOperatiuneCasa.OPERATIUNE_INREGISTRATA, ops.get(ops.size() - 1));
	}

	@Test
	void aop_auditeazaInchidereFaraDiferente() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 8), Suma.lei(500));
		auditedService.ataseazaRaportZ(idRegistru, 1, Suma.lei(50), Suma.lei(100));

		auditedService.inchideZi(idRegistru, Suma.lei(600));

		List<EOperatiuneCasa> ops = operatiuniPentru(idRegistru);
		assertEquals(EOperatiuneCasa.ZI_INCHISA, ops.get(ops.size() - 1));
	}

	@Test
	void aop_auditeazaDiferentaConstatata() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 9), Suma.lei(500));
		auditedService.ataseazaRaportZ(idRegistru, 1, Suma.lei(50), Suma.lei(100));

		auditedService.inchideZi(idRegistru, Suma.lei(590));

		List<EOperatiuneCasa> ops = operatiuniPentru(idRegistru);
		assertEquals(EOperatiuneCasa.DIFERENTA_CONSTATATA, ops.get(ops.size() - 1));
	}

	@Test
	void aop_auditeazaJustificareSiAprobareRegularizare() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 10), Suma.lei(500));
		auditedService.ataseazaRaportZ(idRegistru, 1, Suma.lei(50), Suma.lei(100));
		auditedService.inchideZi(idRegistru, Suma.lei(590));
		int inainte = operatiuniPentru(idRegistru).size();

		auditedService.justificaDiferenta(idRegistru, "Rest gresit");
		auditedService.aprobaRegularizareSiFinalizeaza(idRegistru, 1L);

		List<EOperatiuneCasa> adaugate = operatiuniPentru(idRegistru).subList(inainte,
				operatiuniPentru(idRegistru).size());
		assertEquals(List.of(EOperatiuneCasa.DIFERENTA_JUSTIFICATA, EOperatiuneCasa.DIFERENTA_REGULARIZATA,
				EOperatiuneCasa.ZI_INCHISA), adaugate);
	}

	@Test
	void aop_nuAuditeazaOperatiaDeCitireGetRegistruSumar() {
		Long idRegistru = auditedService.deschideRegistruInitial(LocalDate.of(2031, 1, 11), Suma.lei(500));
		int inainte = operatiuniPentru(idRegistru).size();

		auditedService.getRegistruSumar(idRegistru);

		assertEquals(inainte, operatiuniPentru(idRegistru).size());
	}
}
