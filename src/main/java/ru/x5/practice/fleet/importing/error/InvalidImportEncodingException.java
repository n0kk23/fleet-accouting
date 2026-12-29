package ru.x5.practice.fleet.importing.error;

import java.nio.charset.CharacterCodingException;

public final class InvalidImportEncodingException extends ImportFileException {

    public InvalidImportEncodingException(String message, CharacterCodingException cause) {
        super(message, cause);
    }

    @Override
    public String code() {
        return "INVALID_ENCODING";
    }
}
