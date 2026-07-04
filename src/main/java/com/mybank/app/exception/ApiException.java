package com.mybank.app.exception;

import com.mybank.app.constant.ErrorCode;
import lombok.Getter;

import java.util.Map;


@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Map<String, String> fields;

    public ApiException(ErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    public ApiException(ErrorCode errorCode, String message, Map<String, String> fields) {
        super(message);
        this.errorCode = errorCode;
        this.fields = fields;
    }

}