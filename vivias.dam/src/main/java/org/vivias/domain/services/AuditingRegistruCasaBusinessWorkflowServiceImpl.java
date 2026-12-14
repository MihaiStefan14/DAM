package org.vivias.domain.services;

import java.util.List;
import java.util.logging.Logger;

import org.springframework.stereotype.Service;
import org.vivias.domain.casierie.RegistruCasaAuditView;
import org.vivias.domain.casierie.RegistruCasaAuditView.EOperatiuneCasa;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaAuditRepository;

@Service("AuditingRegistruCasaBusinessWorkflowServiceImpl")
// Auditing PlanningRegistruCasaBusinessWorkflowService: incasari, plati, inchidere zi, regularizare
public class AuditingRegistruCasaBusinessWorkflowServiceImpl implements IAuditingRegistruCasaBusinessWorkflowService {

	private static final Logger logger = Logger
			.getLogger(AuditingRegistruCasaBusinessWorkflowServiceImpl.class.getName());

	// jurnalul de audit, salvat in baza de date
	private final IRegistruCasaAuditRepository auditRepository;

	public AuditingRegistruCasaBusinessWorkflowServiceImpl(IRegistruCasaAuditRepository auditRepository) {
		this.auditRepository = auditRepository;
	}

	// Business Logic
	@Override
	public void auditOperatiune(Long idRegistru, Suma suma, EOperatiuneCasa operatiune) {
		RegistruCasaAuditView intrare = new RegistruCasaAuditView(idRegistru, suma, operatiune);
		auditRepository.save(intrare);
		logger.info("AUDIT INFO: " + intrare);
	}

	@Override
	public List<RegistruCasaAuditView> getJurnalAudit() {
		return auditRepository.findAllByOrderByIdAsc();
	}
}
