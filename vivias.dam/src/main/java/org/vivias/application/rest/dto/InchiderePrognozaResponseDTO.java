package org.vivias.application.rest.dto;

import java.math.BigDecimal;

import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.StarePrognoza;

public record InchiderePrognozaResponseDTO(Long idPrognoza, StarePrognoza stare, BigDecimal mape,
		BigDecimal mapeMedieMobila, BigDecimal mapeSezonalitate, MetodaPrognoza metodaRecomandata) {
}
