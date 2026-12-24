package com.fertimata.backend.common.exception;

/** Pengiriman ke broker gagal. Nama netral supaya service tidak mengimpor tipe dari library MQTT. */
public class MessagePublishException extends ApiException {

    public MessagePublishException(String message, Throwable cause) {
        super(ErrorCode.MESSAGING_ERROR, message, cause);
    }

    public MessagePublishException(String message) {
        super(ErrorCode.MESSAGING_ERROR, message);
    }
}
