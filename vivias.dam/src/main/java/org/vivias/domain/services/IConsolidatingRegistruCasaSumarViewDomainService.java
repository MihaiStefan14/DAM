package org.vivias.domain.services;

import java.util.Collection;
import java.util.List;

import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;

// Contractul serviciului care consolideaza sumarul zilei pentru ecranul de inchidere (CU5).
public interface IConsolidatingRegistruCasaSumarViewDomainService {

	RegistruCasaSumarView getRegistruCasaSumarViewDataOf(RegistruCasa registru);

	List<RegistruCasaSumarView> getRegistruCasaSumarViewDataOf(Collection<RegistruCasa> registre);
}
