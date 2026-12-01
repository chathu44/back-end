package com.bit.backend.config;

import com.bit.backend.dtos.ErrorDto;
import com.bit.backend.exceptions.AppException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Locale;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorDto> handleAppException(
            AppException appException) {

        return ResponseEntity
                .status(appException.getHttpStatus())
                .body(new ErrorDto(appException.getMessage()));
    }


    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorDto> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {

        String details = String.valueOf(exception.getMessage());

        if (exception.getMostSpecificCause() != null) {
            details += " " + exception.getMostSpecificCause().getMessage();
        }

        String normalized = details.toLowerCase(Locale.ROOT);

        String message;

        if (normalized.contains("child")
                && normalized.contains("parent_id")) {

            message = "This parent has registered children. "
                    + "Please deactivate the parent instead.";

        } else {

            message = "This record is linked to other records "
                    + "and cannot be deleted.";
        }

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ErrorDto(message));
    }


    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDto> handleGenericException(
            Exception exception) {

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorDto(
                        "Unexpected server error. Please try again."
                ));
    }
}