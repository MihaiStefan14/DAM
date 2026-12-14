package org.vivias.application.rest.dto;

import java.math.BigDecimal;

public record MonitorizareRezultatDTO(boolean alertaAbatere, String motiv, BigDecimal procentAbatere,
		BigDecimal valoareAbatere) {
}
