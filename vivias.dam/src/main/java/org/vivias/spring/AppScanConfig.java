package org.vivias.spring;

import org.springframework.aop.AfterReturningAdvice;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.prognoza.ParametriPrognoza;
import org.vivias.domain.services.IAuditingRegistruCasaBusinessWorkflowService;

// Component scan: @SpringBootApplication (SpringBootData_ViviasApplication)
@Configuration
public class AppScanConfig {

	// AOP Auditing: decorare fara ca workflow-ul sa depinda de auditare
	@Bean(name = "proxyAuditedApplicationService")
	public IPlanningRegistruCasaBusinessWorkflowService initAuditedApplicationService(
			@Qualifier("PlanningRegistruCasaBusinessWorkflowServiceFacade") IPlanningRegistruCasaBusinessWorkflowService workflowService,
			@Qualifier("AuditingRegistruCasaApplicationServiceImpl") IAuditingRegistruCasaBusinessWorkflowService auditApplicationService) {
		ProxyFactory pf = new ProxyFactory();
		pf.addAdvice((AfterReturningAdvice) auditApplicationService);
		pf.setTarget(workflowService);
		return (IPlanningRegistruCasaBusinessWorkflowService) pf.getProxy();
	}

	// Parametru al aplicatiei (APOO cap. 1.1: plafoanele nu se scriu in codul de domeniu):
	// limitele din Legea nr. 70/2015 + plafonul intern de casa (2.000 lei).
	@Bean
	public PlafoaneNumerar plafoaneNumerar() {
		return PlafoaneNumerar.implicit();
	}

	// Parametrii configurabili ai modulului de prognoza (comision card, factori calendar, praguri)
	@Bean
	public ParametriPrognoza parametriPrognoza() {
		return ParametriPrognoza.implicit();
	}
}
