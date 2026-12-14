package org.vivias.domain.services;

import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.shared.Suma;

/**
 * Domain Service (APOO, Figura 6.b): verificarea plafoanelor din Legea nr. 70/2015
 * si calculul sumei de depus peste plafonul intern de casa.
 */
public interface IVerificarePlafoaneDomainService {

	RezultatVerificare verificaPlataNumerar(Suma sumaNoua, Suma totalDejaPlatitFurnizorAzi,
			Suma totalDejaPlatitAzi, PlafoaneNumerar plafoane);

	RezultatVerificare verificaSoldFinalCasa(Suma soldFinal, PlafoaneNumerar plafoane);

	Suma sumaDeDepus(Suma soldFinal, PlafoaneNumerar plafoane);
}
