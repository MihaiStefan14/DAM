package org.vivias.domain.services;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.RegistruCasaSumarView;

// Construieste view-ul read-only RegistruCasaSumarView pe baza calculului soldului si a propunerii de depunere.
@Service
public class ConsolidatingRegistruCasaSumarViewBusinessServiceImpl
		implements IConsolidatingRegistruCasaSumarViewDomainService {

	private final ICalculatingRegistruCasaDomainService calculatingService;
	private final PlafoaneNumerar plafoane;

	public ConsolidatingRegistruCasaSumarViewBusinessServiceImpl(
			ICalculatingRegistruCasaDomainService calculatingService,
			PlafoaneNumerar plafoane) {
		this.calculatingService = calculatingService;
		this.plafoane = plafoane;
	}

	@Override
	public RegistruCasaSumarView getRegistruCasaSumarViewDataOf(RegistruCasa registru) {
		calculatingService.calculeazaDiferenta(registru);
		RaportZ raportZ = registru.getRaportZ();

		return new RegistruCasaSumarView(
				registru.getIdRegistru(), registru.getData(), registru.getStare(),
				registru.getSoldDeschidere(), registru.getSoldScriptic(), registru.getSoldFaptic(),
				registru.getDiferentaValoare(), registru.getDiferentaTip(),
				raportZ == null ? null : raportZ.getVanzariCard(),
				raportZ == null ? null : raportZ.getVanzariNumerar(),
				registru.getOperatii().size(),
				calculatingService.calculeazaPropunereDepunere(registru, plafoane));
	}

	@Override
	public List<RegistruCasaSumarView> getRegistruCasaSumarViewDataOf(Collection<RegistruCasa> registre) {
		return registre.stream()
				.map(this::getRegistruCasaSumarViewDataOf)
				.collect(Collectors.toList());
	}
}
