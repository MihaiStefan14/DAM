package org.vivias.tests;

import org.junit.platform.suite.api.SelectClasses;
import org.junit.platform.suite.api.Suite;

/*
 * Suita completa, organizata pe straturi:
 * 1) Teste unitare pure (fara context Spring);
 * 2) Teste pe servicii de domeniu, validare, AOP audit si workflow-uri (Casierie & Prognoza);
 * 3) Teste de persistenta JPA si Spring Data repositories;
 * 4) Teste RESTful services, DTO serialization, Spring Data REST si Spring Security.
 */
@Suite
@SelectClasses({
	TestUnit_SharedAndValueObjects.class,
	TestUnit_PrognozaPrediction.class,
	TestUnit_CasierieSiPlatiDomain.class,
	Test1_SimpleDomainService.class,
	Test2_ComputingDomainServices.class,
	Test3_BusinessWorkflowService.class,
	Test4_ValidatingDomainService.class,
	Test5_AuditedWorkflowService.class,
	Test6_EventWorkflowService.class,
	Test7_PrognozaWorkflowService.class,
	TestEntityManagerJPA.class,
	TestRegistruCasaRepository.class,
	TestRegistruCasaEntityRepositoryJPA.class,
	TestCasierieRepositories.class,
	TestPrognozaRepositories.class,
	TestPlatiRepositories.class,
	TestRest1_RegistruCasaDataController.class,
	TestRest2_CasierieWorkflowController.class,
	TestRest3_PrognozaAndPlatiREST.class,
	TestRest4_DataRestAndSecurity.class
})
public class AllTests {

}
