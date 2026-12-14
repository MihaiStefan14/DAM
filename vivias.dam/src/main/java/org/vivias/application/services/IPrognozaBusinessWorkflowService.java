package org.vivias.application.services;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.vivias.domain.casierie.ZiCasaInchisaEvent;
import org.vivias.domain.prognoza.AbatereDepasitaEvent;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;

/*
 * Application / Business Workflow Service pentru contextul central (Core Domain):
 * Prognoza trezoreriei (APOO CU1 GenereazaPrognoza, CU2 AprobaPrognoza,
 * CU3 MonitorizeazaRealizat, CU4 InchidePrognoza).
 */
public interface IPrognozaBusinessWorkflowService {

	Long genereazaPrognoza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim);

	Long genereazaPrognoza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim,
			List<Scadenta> scadente);

	void schimbaMetoda(Long idPrognoza, MetodaPrognoza metodaNoua);

	StarePrognoza aprobaPrognoza(Long idPrognoza);

	StarePrognoza aprobaPrognoza(Long idPrognoza, List<Scadenta> scadente);

	Optional<AbatereDepasitaEvent> monitorizeazaRealizat(ZiCasaInchisaEvent event, Suma soldBanca);

	Optional<AbatereDepasitaEvent> monitorizeazaRealizat(LocalDate data, Suma vanzariCard, Suma vanzariNumerar,
			Suma soldCasa, Suma soldBanca, UUID eventSursaId);

	StarePrognoza invalideazaPrognoza(Long idPrognoza, String motiv);

	Optional<MetodaPrognoza> inchidePrognoza(Long idPrognoza);

	Prognoza getPrognoza(Long idPrognoza);
}
