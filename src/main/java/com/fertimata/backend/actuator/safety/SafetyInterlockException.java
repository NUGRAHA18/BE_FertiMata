package com.fertimata.backend.actuator.safety;

import com.fertimata.backend.common.exception.ApiException;
import com.fertimata.backend.common.exception.ErrorCode;
import java.util.Map;

/** Perintah valid yang ditolak interlock (HTTP 409); tidak dicatat dan tidak dikirim. */
public class SafetyInterlockException extends ApiException {

    public SafetyInterlockException(String message, Map<String, Object> details) {
        super(ErrorCode.SAFETY_INTERLOCK, message, details);
    }
}
