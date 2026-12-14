package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.vivias.domain.shared.Suma.Moneda;

public record FacturaRequestDTO(Long idFurnizor, String numar, LocalDate dataEmitere, LocalDate scadenta,
		BigDecimal suma, Moneda moneda) {
}
