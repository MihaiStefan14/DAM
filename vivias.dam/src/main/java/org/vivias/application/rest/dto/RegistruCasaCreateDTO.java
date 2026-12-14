package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.vivias.domain.shared.Suma.Moneda;

public record RegistruCasaCreateDTO(LocalDate data, BigDecimal soldDeschidere, Moneda moneda) {
}
