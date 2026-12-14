package org.vivias.application.services;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.ZiCasaInchisaEvent;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.StarePlata;
import org.vivias.domain.prognoza.PrognozaInvalidataEvent;
import org.vivias.domain.prognoza.RecomandareDTO;
import org.vivias.domain.prognoza.RecomandariPlataEvent;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPlataRepository;

/**
 * Listener intre cele trei contexte delimitate (APOO, Figura 6.a-6.c):
 * 1) Casierie -> Prognoza: ZiCasaInchisaEvent actualizeaza RealizatZilnic si prognozele active;
 * 2) Prognoza -> Plati: RecomandariPlataEvent creeaza plati PROPUSA (idempotent pe eventSursaId);
 * 3) Prognoza -> Plati: PrognozaInvalidataEvent anuleaza platile propuse din prognoza invalidata.
 */
@Component
@Transactional
public class CrossContextEventListener {

	private final IPrognozaBusinessWorkflowService prognozaService;
	private final IFacturaFurnizorRepository facturaRepository;
	private final IFurnizorRepository furnizorRepository;
	private final IPlataRepository plataRepository;

	public CrossContextEventListener(
			IPrognozaBusinessWorkflowService prognozaService,
			IFacturaFurnizorRepository facturaRepository,
			IFurnizorRepository furnizorRepository,
			IPlataRepository plataRepository) {
		this.prognozaService = prognozaService;
		this.facturaRepository = facturaRepository;
		this.furnizorRepository = furnizorRepository;
		this.plataRepository = plataRepository;
	}

	@EventListener
	public void onZiCasaInchisa(ZiCasaInchisaEvent event) {
		if (event == null) {
			return;
		}
		prognozaService.monitorizeazaRealizat(event, null);
	}

	@EventListener
	public void onRecomandariPlata(RecomandariPlataEvent event) {
		if (event == null || event.recomandari() == null || event.recomandari().isEmpty()) {
			return;
		}
		if (event.eventId() != null && plataRepository.existsByEventSursaId(event.eventId())) {
			return;
		}
		for (RecomandareDTO rec : event.recomandari()) {
			if (rec.idFactura() == null) {
				continue;
			}
			FacturaFurnizor factura = facturaRepository.findById(rec.idFactura()).orElse(null);
			if (factura == null) {
				continue;
			}
			Furnizor furnizor = furnizorRepository.findById(factura.getIdFurnizor()).orElse(null);
			if (furnizor == null) {
				continue;
			}
			Plata plata = Plata.propune(
					rec.idFactura(),
					furnizor.getDenumire(),
					furnizor.getIban(),
					rec.suma(),
					rec.dataRecomandata(),
					event.idPrognoza(),
					event.eventId());
			plataRepository.save(plata);
		}
	}

	@EventListener
	public void onPrognozaInvalidata(PrognozaInvalidataEvent event) {
		if (event == null || event.idPrognoza() == null) {
			return;
		}
		List<Plata> propuse = plataRepository.findByIdPrognozaSursaAndStare(event.idPrognoza(), StarePlata.PROPUSA);
		for (Plata p : propuse) {
			p.anuleaza("Prognoza " + event.idPrognoza() + " invalidata: " + event.motiv());
			plataRepository.save(p);
		}
	}
}
