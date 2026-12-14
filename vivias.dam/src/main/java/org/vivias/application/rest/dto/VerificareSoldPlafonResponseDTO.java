package org.vivias.application.rest.dto;

import org.vivias.domain.shared.Suma;

public record VerificareSoldPlafonResponseDTO(boolean permisa, Suma maximNumerar, String motiv, Suma sumaDeDepus) {
}
