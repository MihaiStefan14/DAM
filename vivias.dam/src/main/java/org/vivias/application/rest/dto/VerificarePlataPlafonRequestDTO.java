package org.vivias.application.rest.dto;

import java.math.BigDecimal;

public record VerificarePlataPlafonRequestDTO(BigDecimal sumaNoua, BigDecimal totalDejaPlatitFurnizorAzi,
		BigDecimal totalDejaPlatitAzi) {
}
