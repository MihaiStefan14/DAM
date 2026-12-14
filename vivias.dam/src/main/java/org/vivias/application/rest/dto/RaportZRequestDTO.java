package org.vivias.application.rest.dto;

import java.math.BigDecimal;

public record RaportZRequestDTO(int numarRaport, BigDecimal vanzariCard, BigDecimal vanzariNumerar) {
}
