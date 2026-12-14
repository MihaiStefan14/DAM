package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MonitorizeazaRealizatRequestDTO(LocalDate data, BigDecimal vanzariCard, BigDecimal vanzariNumerar,
		BigDecimal soldCasa, BigDecimal soldBanca, UUID eventSursaId) {
}
