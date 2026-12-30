package ru.x5.practice.fleet.web.dto;


public record ApiErrorResponse(Error error) {

    public ApiErrorResponse(String code, String message) {
        this(new Error(code, message));
    }

    public record Error(String code, String message) {}
}
