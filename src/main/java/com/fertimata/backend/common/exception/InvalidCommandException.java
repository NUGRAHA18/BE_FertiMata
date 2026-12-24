package com.fertimata.backend.common.exception;

import java.util.Map;

/** Perintah aktuator tidak bisa diterima (tipe tak dikenal, aktuator nonaktif, dll.). */
public class InvalidCommandException extends ApiException {

    public InvalidCommandException(String message) {
        super(ErrorCode.INVALID_COMMAND, message);
    }

    public InvalidCommandException(String message, Map<String, Object> details) {
        super(ErrorCode.INVALID_COMMAND, message, details);
    }
}
