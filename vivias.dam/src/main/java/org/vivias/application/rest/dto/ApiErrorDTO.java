package org.vivias.application.rest.dto;

import java.time.LocalDateTime;

public record ApiErrorDTO(int status, String error, String message, LocalDateTime timestamp) {
}
