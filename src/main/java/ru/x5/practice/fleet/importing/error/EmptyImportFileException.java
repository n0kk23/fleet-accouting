package ru.x5.practice.fleet.importing.error;


public final class EmptyImportFileException extends ImportFileException {

    public EmptyImportFileException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "EMPTY_FILE";
    }
}
