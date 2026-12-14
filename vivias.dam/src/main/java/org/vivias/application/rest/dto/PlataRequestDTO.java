package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.vivias.domain.shared.Suma.Moneda;

public record PlataRequestDTO(Long idFactura, String beneficiar, String iban, BigDecimal suma, Moneda moneda,
		LocalDate dataPlatii) {
}
