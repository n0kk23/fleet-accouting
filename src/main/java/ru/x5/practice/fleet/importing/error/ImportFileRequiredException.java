package ru.x5.practice.fleet.importing.error;


public final class ImportFileRequiredException extends ImportFileException {

    public ImportFileRequiredException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "FILE_REQUIRED";
    }
}
