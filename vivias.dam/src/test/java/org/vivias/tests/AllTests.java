package org.vivias.tests;

import org.junit.platform.suite.api.SelectClasses;
import org.junit.platform.suite.api.Suite;

/*
 * Suita completa (36 teste esentiale in 7 clase), aliniata cu modelele profesorului:
 * 1) Teste unitare pure (domeniu + predictie);
 * 2) Servicii Casierie (calcul, validare + rollback, workflow CU5, audit AOP);
 * 3) Servicii Prognoza (CU1-CU4) & Scadentar;
 * 4) Persistenta JPA (EntityManager, Bonus EntityRepositoryJPA, Spring Data JPA);
 * 5) REST Resource & REST-RPC;
 * 6) Spring Data REST HAL & Spring Security (RBAC/GDPR);
 * 7) Integrare intre contexte prin Spring Events.
 */
@Suite
@SelectClasses({
	Test1_Unit_DomainAndPrognoza.class,
	Test2_CasierieServices.class,
	Test3_PrognozaWorkflowAndScadentar.class,
	Test4_PersistenceJPA.class,
	Test5_CasierieAndPrognozaREST.class,
	Test6_DataRestAndSecurity.class,
	Test7_CrossContextEvents.class
})
public class AllTests {

}
