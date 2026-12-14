package org.vivias.domain.services;

import java.util.List;

import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.shared.Perioada;

/**
 * Domain Service (APOO, Figura 6.c & sectiunea 3.2.1): unifica facturile
 * neachitate, obligatiile fiscale si statul de plata intr-o lista ordonata de scadente.
 * Termenele din weekend se muta pe prima zi lucratoare (luni), iar sumele in valuta
 * se convertesc in lei la cursul BNR.
 */
public interface IScadentarDomainService {

	List<Scadenta> listaScadente(Perioada perioada);

	List<Scadenta> listaScadente(Perioada perioada, CursBNR cursEur);
}
