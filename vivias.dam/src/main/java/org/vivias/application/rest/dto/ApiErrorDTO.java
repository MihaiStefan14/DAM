package org.vivias.application.rest.dto;

import java.time.LocalDateTime;

// DTO JSON standard pentru raspunsurile de eroare HTTP (400 / 404 / 409).
public record ApiErrorDTO(int status, String error, String message, LocalDateTime timestamp) {
}
