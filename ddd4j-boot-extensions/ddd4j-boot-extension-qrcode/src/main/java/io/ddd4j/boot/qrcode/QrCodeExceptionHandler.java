package io.ddd4j.boot.qrcode;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

/**
 * Stable HTTP error mapping for the opt-in QR code endpoints.
 */
@RestControllerAdvice(assignableTypes = QrCodeController.class)
public class QrCodeExceptionHandler {

    /**
     * {@return 参数不合法时的HTTP-400响应}
     * @param exception 本次请求抛出的异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("QRCODE_INVALID_ARGUMENT", exception.getMessage()));
    }

    /**
     * {@return 图片读取失败时的HTTP-400响应}
     * @param exception 本次请求抛出的异常
     */
    @ExceptionHandler(IOException.class)
    public ResponseEntity<ErrorResponse> handleIo(IOException exception) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("QRCODE_IO_ERROR", exception.getMessage()));
    }

    /**
     * {@return 服务状态异常时的HTTP-500响应}
     * @param exception 本次请求抛出的异常
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleInternal(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("QRCODE_INTERNAL_ERROR", exception.getMessage()));
    }

    /** 二维码接口返回的错误编码和消息。 */
    public static class ErrorResponse {

        private final String code;
        private final String message;

        /**
         * 封装返回给客户端的错误详情。
         * @param code 编码
         * @param message 返回给调用方的错误信息
         */
        public ErrorResponse(String code, String message) {
            this.code = code;
            this.message = message;
        }

        /** {@return 编码} */
        public String getCode() {
            return code;
        }

        /** {@return 返回给调用方的错误信息} */
        public String getMessage() {
            return message;
        }
    }
}
