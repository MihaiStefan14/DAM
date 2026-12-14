package org.vivias.domain.services;

import org.springframework.stereotype.Service;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.shared.Suma;

// Verifica limitele din Legea nr. 70/2015 pe plati numerar si sold final si calculeaza suma de depus peste 2.000 lei.
@Service
public class VerificarePlafoaneDomainServiceImpl implements IVerificarePlafoaneDomainService {

	@Override
	public RezultatVerificare verificaPlataNumerar(Suma sumaNoua, Suma totalDejaPlatitFurnizorAzi,
			Suma totalDejaPlatitAzi, PlafoaneNumerar plafoane) {
		if (sumaNoua == null || sumaNoua.semn() <= 0)
			throw new IllegalArgumentException("Suma platii in numerar trebuie sa fie pozitiva!");
		if (plafoane == null)
			throw new IllegalArgumentException("Parametrii de plafoane sunt obligatorii!");

		Suma dejaFurnizor = totalDejaPlatitFurnizorAzi != null ? totalDejaPlatitFurnizorAzi
				: Suma.zero(sumaNoua.getMoneda());
		Suma dejaTotal = totalDejaPlatitAzi != null ? totalDejaPlatitAzi : Suma.zero(sumaNoua.getMoneda());

		Suma ramasFurnizor = maximPozitiv(plafoane.getPlataFurnizor().scade(dejaFurnizor));
		Suma ramasTotal = maximPozitiv(plafoane.getTotalPlatiZi().scade(dejaTotal));
		Suma maximNumerar = ramasFurnizor.esteMaiMicaDecat(ramasTotal) ? ramasFurnizor : ramasTotal;

		if (plafoane.getPlataFurnizor().esteMaiMicaDecat(dejaFurnizor.aduna(sumaNoua)))
			return new RezultatVerificare(false, maximNumerar,
					"Depășește plafonul zilnic de " + plafoane.getPlataFurnizor().formatata()
							+ " pe furnizor (Legea nr. 70/2015).");

		if (plafoane.getTotalPlatiZi().esteMaiMicaDecat(dejaTotal.aduna(sumaNoua)))
			return new RezultatVerificare(false, maximNumerar,
					"Depășește plafonul total zilnic de " + plafoane.getTotalPlatiZi().formatata()
							+ " în numerar (Legea nr. 70/2015).");

		return new RezultatVerificare(true, maximNumerar, null);
	}

	@Override
	public RezultatVerificare verificaSoldFinalCasa(Suma soldFinal, PlafoaneNumerar plafoane) {
		if (soldFinal == null || plafoane == null)
			throw new IllegalArgumentException("Soldul final si plafoanele sunt obligatorii!");
		if (plafoane.getSoldMaximCasa().esteMaiMicaDecat(soldFinal))
			return new RezultatVerificare(false, plafoane.getSoldMaximCasa(),
					"Soldul final depășește plafonul legal de " + plafoane.getSoldMaximCasa().formatata()
							+ " la sfârșitul zilei (art. 4^2 din Legea nr. 70/2015).");
		return new RezultatVerificare(true, plafoane.getSoldMaximCasa(), null);
	}

	@Override
	public Suma sumaDeDepus(Suma soldFinal, PlafoaneNumerar plafoane) {
		return plafoane.sumaDeDepus(soldFinal);
	}

	private static Suma maximPozitiv(Suma suma) {
		return suma.semn() > 0 ? suma : Suma.zero(suma.getMoneda());
	}
}
