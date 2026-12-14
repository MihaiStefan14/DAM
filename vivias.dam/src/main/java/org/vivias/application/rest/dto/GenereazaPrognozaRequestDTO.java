package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.vivias.domain.prognoza.MetodaPrognoza;

public record GenereazaPrognozaRequestDTO(LocalDate inceput, LocalDate sfarsit, MetodaPrognoza metoda,
		BigDecimal soldInitial, BigDecimal soldMinim) {
}
