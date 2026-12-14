package org.vivias.application.rest.dto;

import java.math.BigDecimal;

import org.vivias.domain.shared.Suma.Moneda;

public record RegistruCasaUpdateDTO(BigDecimal soldDeschidere, Moneda moneda) {
}
