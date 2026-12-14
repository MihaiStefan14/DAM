package org.vivias.domain.services;

import java.util.List;

import org.vivias.domain.plati.ExtrasCont;
import org.vivias.domain.plati.IncasareAsteptata;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.RezultatReconciliere;

/**
 * Domain Service (APOO, Figura 6.c, CU8): potriveste tranzactiile dintr-un
 * extras bancar cu platile trimise la banca si incasarile asteptate (depuneri
 * si decontari de card).
 */
public interface IReconciliereDomainService {

	RezultatReconciliere reconciliaza(ExtrasCont extras, List<Plata> platiTrimise,
			List<IncasareAsteptata> incasariAsteptate);
}
