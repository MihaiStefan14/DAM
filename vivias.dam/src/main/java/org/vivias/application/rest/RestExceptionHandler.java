package org.vivias.application.rest;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.vivias.application.rest.dto.ApiErrorDTO;
import org.vivias.domain.prognoza.IstoricInsuficientException;

// Mapeaza uniform exceptiile din controllerele REST in coduri HTTP 400 (validare), 404 (inexistent) si 409 (conflict).
@RestControllerAdvice
public class RestExceptionHandler {

	@ExceptionHandler(NoSuchElementException.class)
	public ResponseEntity<ApiErrorDTO> handleNotFound(NoSuchElementException ex) {
		return respond(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ApiErrorDTO> handleIllegalArgument(IllegalArgumentException ex) {
		String msg = ex.getMessage();
		if (msg != null && msg.toLowerCase().contains("nu exista")) {
			return respond(HttpStatus.NOT_FOUND, msg);
		}
		return respond(HttpStatus.BAD_REQUEST, msg);
	}

	@ExceptionHandler({ IllegalStateException.class, IstoricInsuficientException.class,
			DataIntegrityViolationException.class })
	public ResponseEntity<ApiErrorDTO> handleConflict(RuntimeException ex) {
		return respond(HttpStatus.CONFLICT, ex.getMessage());
	}

	@ExceptionHandler({ MethodArgumentNotValidException.class, HttpMessageNotReadableException.class })
	public ResponseEntity<ApiErrorDTO> handleBadRequest(Exception ex) {
		return respond(HttpStatus.BAD_REQUEST, ex.getMessage());
	}

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ApiErrorDTO> handleValidationRuntime(RuntimeException ex) {
		String msg = ex.getMessage();
		if (msg != null && (msg.contains("JEE.Spring bean validator") || msg.contains("Local validation:"))) {
			return respond(HttpStatus.BAD_REQUEST, msg);
		}
		throw ex;
	}

	private ResponseEntity<ApiErrorDTO> respond(HttpStatus status, String message) {
		return ResponseEntity.status(status)
				.body(new ApiErrorDTO(status.value(), status.getReasonPhrase(), message, LocalDateTime.now()));
	}
}
