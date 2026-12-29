package ru.x5.practice.fleet.importing.error;


public abstract sealed class ImportFileException extends RuntimeException
        permits UnknownDatasetException, ImportFileRequiredException, InvalidImportEncodingException,
                EmptyImportFileException, MissingImportColumnsException {

    public ImportFileException(String message) {
        super(message);
    }

    public ImportFileException(String message, Throwable cause) {
        super(message, cause);
    }

    public abstract String code();
}
