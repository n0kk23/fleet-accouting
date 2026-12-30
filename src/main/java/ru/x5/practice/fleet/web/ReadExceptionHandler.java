package ru.x5.practice.fleet.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.x5.practice.fleet.catalog.CatalogRecordNotFoundException;
import ru.x5.practice.fleet.report.exception.FuelNormMissingException;
import ru.x5.practice.fleet.report.exception.UnknownViolationTypeException;
import ru.x5.practice.fleet.web.dto.ApiErrorResponse;
import ru.x5.practice.fleet.web.error.InvalidParameterException;

@RestControllerAdvice(assignableTypes = {CatalogController.class, ViolationReportController.class})
public final class ReadExceptionHandler {

    @ExceptionHandler(InvalidParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    private ApiErrorResponse invalidParameterExceptionHandler(InvalidParameterException exception) {
        return new ApiErrorResponse("INVALID_PARAMETER", exception.getMessage());
    }

    @ExceptionHandler(UnknownViolationTypeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    private ApiErrorResponse unknownViolationTypeExceptionHandler(UnknownViolationTypeException exception) {
        return new ApiErrorResponse("INVALID_PARAMETER", exception.getMessage());
    }

    @ExceptionHandler(CatalogRecordNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    private ApiErrorResponse catalogRecordNotFoundExceptionHandler(CatalogRecordNotFoundException exception) {
        return new ApiErrorResponse("NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(FuelNormMissingException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    private ApiErrorResponse fuelNormMissingExceptionHandler(FuelNormMissingException exception) {
        return new ApiErrorResponse("FUEL_NORM_MISSING", exception.getMessage());
    }
}
