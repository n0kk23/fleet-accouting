package ru.x5.practice.fleet.importing.error;


public final class UnknownDatasetException extends ImportFileException {

    public UnknownDatasetException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "UNKNOWN_DATASET";
    }
}
