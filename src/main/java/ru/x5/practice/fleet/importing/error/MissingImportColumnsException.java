package ru.x5.practice.fleet.importing.error;


public final class MissingImportColumnsException extends ImportFileException {

    public MissingImportColumnsException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "MISSING_COLUMNS";
    }
}
