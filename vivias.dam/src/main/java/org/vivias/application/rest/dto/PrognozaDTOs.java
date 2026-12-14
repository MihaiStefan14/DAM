package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.StarePrognoza;

// DTO-uri grupate (request/response) pentru endpoint-urile REST de Prognoza trezoreriei (CU1-CU4).
public final class PrognozaDTOs {

	private PrognozaDTOs() {
	}

	public record GenereazaReq(LocalDate inceput, LocalDate sfarsit, MetodaPrognoza metoda, BigDecimal soldInitial,
			BigDecimal soldMinim) {
	}

	public record SchimbaMetodaReq(MetodaPrognoza metodaNoua) {
	}

	public record RealizatReq(LocalDate data, BigDecimal vanzariCard, BigDecimal vanzariNumerar, BigDecimal soldCasa,
			BigDecimal soldBanca, UUID eventSursaId) {
	}

	public record MonitorizareResp(boolean alertaAbatere, String motiv, BigDecimal procentAbatere,
			BigDecimal valoareAbatere) {
	}

	public record InvalideazaReq(String motiv) {
	}

	public record InchidereResp(Long idPrognoza, StarePrognoza stare, BigDecimal mape, BigDecimal mapeMedieMobila,
			BigDecimal mapeSezonalitate, MetodaPrognoza metodaRecomandata) {
	}
}
