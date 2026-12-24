package com.fertimata.backend.ai;

/** Tidak ada foto patroli yang cukup baru. AI menolak permintaan tanpa foto, jadi tidak dipanggil. */
public class NoPhotoException extends AiServiceException {

    public NoPhotoException(String message) {
        super(message);
    }
}
