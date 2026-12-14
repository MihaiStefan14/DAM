package org.vivias.domain.services;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Collections;

import org.springframework.stereotype.Service;
import org.vivias.domain.plati.ExtrasCont;
import org.vivias.domain.plati.IncasareAsteptata;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.PlataExecutataEvent;
import org.vivias.domain.plati.RezultatReconciliere;
import org.vivias.domain.plati.SensTranzactie;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.plati.SursaIncasare;
import org.vivias.domain.plati.TranzactieBancara;

@Service
public class ReconciliereDomainServiceImpl implements IReconciliereDomainService {

	@Override
	public RezultatReconciliere reconciliaza(ExtrasCont extras, List<Plata> platiTrimise,
			List<IncasareAsteptata> incasariAsteptate) {
		if (extras == null)
			throw new IllegalArgumentException("Extrasul de cont este obligatoriu.");

		List<Plata> platiDisponibile = platiTrimise == null ? List.of() : platiTrimise;
		List<IncasareAsteptata> incasariDisponibile = incasariAsteptate == null ? List.of() : incasariAsteptate;

		Set<Plata> platiPotrivite = Collections.newSetFromMap(new IdentityHashMap<>());
		Set<IncasareAsteptata> incasariPotrivite = Collections.newSetFromMap(new IdentityHashMap<>());

		int reconciliate = 0;
		int faraPereche = 0;
		List<PlataExecutataEvent> platiExecutate = new ArrayList<>();

		for (TranzactieBancara tx : extras.tranzactiiFaraPereche()) {
			if (tx.getSens() == SensTranzactie.DEBIT) {
				Plata pereche = gasestePlataPereche(tx, platiDisponibile, platiPotrivite);
				if (pereche != null) {
					platiPotrivite.add(pereche);
					platiExecutate.add(pereche.executa());
					extras.marcheazaReconciliata(tx);
					reconciliate++;
				} else {
					extras.marcheazaDiscrepanta(tx);
					faraPereche++;
				}
			} else if (tx.getSens() == SensTranzactie.CREDIT) {
				IncasareAsteptata pereche = gasesteIncasarePereche(tx, incasariDisponibile, incasariPotrivite);
				if (pereche != null) {
					incasariPotrivite.add(pereche);
					pereche.confirma(tx.getSuma());
					extras.marcheazaReconciliata(tx);
					reconciliate++;
				} else {
					extras.marcheazaDiscrepanta(tx);
					faraPereche++;
				}
			}
		}

		return new RezultatReconciliere(reconciliate, faraPereche, extras.getData(), platiExecutate);
	}

	private static Plata gasestePlataPereche(TranzactieBancara tx, List<Plata> plati, Set<Plata> folosite) {
		// 1. Preferinta pentru potrivire dupa suma + referinta (beneficiar sau idFactura)
		for (Plata p : plati) {
			if (!folosite.contains(p) && p.getStare() == StarePlata.TRIMISA_LA_BANCA
					&& p.getSuma().equals(tx.getSuma()) && referintaPotrivita(tx.getReferinta(), p))
				return p;
		}
		// 2. Fallback dupa suma exacta
		for (Plata p : plati) {
			if (!folosite.contains(p) && p.getStare() == StarePlata.TRIMISA_LA_BANCA
					&& p.getSuma().equals(tx.getSuma()))
				return p;
		}
		return null;
	}

	private static boolean referintaPotrivita(String referinta, Plata p) {
		if (referinta == null || referinta.isBlank())
			return false;
		String refLower = referinta.toLowerCase();
		if (p.getBeneficiar() != null && refLower.contains(p.getBeneficiar().toLowerCase()))
			return true;
		return p.getIdFactura() != null && refLower.contains(p.getIdFactura().toString());
	}

	private static IncasareAsteptata gasesteIncasarePereche(TranzactieBancara tx,
			List<IncasareAsteptata> incasari, Set<IncasareAsteptata> folosite) {
		// 1. Depuneri in numerar (suma exacta)
		for (IncasareAsteptata inc : incasari) {
			if (!folosite.contains(inc) && !inc.isConfirmata() && inc.getSursa() == SursaIncasare.DEPUNERE
					&& inc.getSuma().equals(tx.getSuma()))
				return inc;
		}
		// 2. Decontari card (banca poate retine comision -> suma primita <= suma asteptata bruta)
		for (IncasareAsteptata inc : incasari) {
			if (!folosite.contains(inc) && !inc.isConfirmata() && inc.getSursa() == SursaIncasare.DECONTARE_CARD
					&& inc.getSuma().areAceeasiMoneda(tx.getSuma())
					&& tx.getSuma().semn() >= 0
					&& !inc.getSuma().esteMaiMicaDecat(tx.getSuma()))
				return inc;
		}
		return null;
	}
}
