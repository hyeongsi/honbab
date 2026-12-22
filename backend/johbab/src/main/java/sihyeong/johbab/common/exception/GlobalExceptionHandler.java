package sihyeong.johbab.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.common.response.code.ErrorCode;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBizException(BizException e) {

        ErrorCode errorcode = e.getErrorCode();

        log.warn("[BizException] code={}, message={}",
            errorcode.getCode(),
            errorcode.getMessage());

        return ResponseEntity
            .status(errorcode.getStatus())
            .body(ApiResponse.fail(errorcode));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValidException(
        MethodArgumentNotValidException e) {

        return ResponseEntity
            .badRequest()
            .body(ApiResponse.fail(CommonErrorCode.BAD_REQUEST));
    }

    @ExceptionHandler({org.springframework.transaction.TransactionException.class,
            org.springframework.dao.DataAccessResourceFailureException.class})
    public ResponseEntity<ApiResponse<Void>> handleDatabaseUnavailable(RuntimeException e) {
        // Do not classify a database failure as an authentication failure or log request data.
        log.error("event=DATABASE_TRANSACTION_UNAVAILABLE");
        return ResponseEntity.status(CommonErrorCode.SERVICE_UNAVAILABLE.getStatus())
            .body(ApiResponse.fail(CommonErrorCode.SERVICE_UNAVAILABLE));
    }

}
