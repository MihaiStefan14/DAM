package org.vivias.application.rest.dto;

import java.math.BigDecimal;

import org.vivias.domain.casierie.TipOperatiune;

public record OperatiuneCasaRequestDTO(TipOperatiune tip, BigDecimal suma, String document) {
}
