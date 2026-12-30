package ru.x5.practice.fleet.web;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.x5.practice.fleet.importing.error.ImportFileException;
import ru.x5.practice.fleet.web.dto.ApiErrorResponse;

@RestControllerAdvice(assignableTypes = ImportController.class)
public final class ImportExceptionHandler {

    @ExceptionHandler(ImportFileException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    private ApiErrorResponse importFileExceptionHandler(ImportFileException exception) {
        return new ApiErrorResponse(exception.code(), exception.getMessage());
    }

    @ExceptionHandler(IOException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    private ApiErrorResponse ioExceptionHandler() {
        return new ApiErrorResponse("FILE_READ_FAILED", "Could not read the uploaded CSV");
    }
}
