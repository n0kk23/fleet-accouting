package ru.x5.practice.fleet.dataset.error;


public final class RowValidationException extends RuntimeException {

    private final String field;
    private final String code;

    public RowValidationException(String field, String code) {
        super(code);
        this.field = field;
        this.code = code;
    }

    public String field() {
        return field;
    }

    public String code() {
        return code;
    }
}
