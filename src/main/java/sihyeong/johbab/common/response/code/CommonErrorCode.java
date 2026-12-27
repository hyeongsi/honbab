package sihyeong.johbab.common.response.code;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonErrorCode implements ErrorCode {

    private final HttpStatus status;
    private final String code;
    private final String message;

    public static final CommonErrorCode BAD_REQUEST =
        new CommonErrorCode(HttpStatus.BAD_REQUEST, "C001", "잘못된 요청입니다.");

    public static final CommonErrorCode UNAUTHORIZED =
        new CommonErrorCode(HttpStatus.UNAUTHORIZED, "C002", "인증이 필요합니다.");

    public static final CommonErrorCode FORBIDDEN =
        new CommonErrorCode(HttpStatus.FORBIDDEN, "C003", "접근 권한이 없습니다.");

    public static final CommonErrorCode NOT_FOUND =
        new CommonErrorCode(HttpStatus.NOT_FOUND, "C004", "리소스를 찾을 수 없습니다.");

    public static final CommonErrorCode STATE_CHANGED =
        new CommonErrorCode(HttpStatus.CONFLICT, "STATE_CHANGED", "모집 상태가 변경되었습니다. 다시 확인해 주세요.");

    public static final CommonErrorCode IDEMPOTENCY_KEY_REUSED =
        new CommonErrorCode(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED", "동일한 요청 키가 다른 요청에 사용되었습니다.");

    public static final CommonErrorCode IDEMPOTENCY_RESULT_REDACTED =
        new CommonErrorCode(HttpStatus.CONFLICT, "IDEMPOTENCY_RESULT_REDACTED", "이전 요청 결과가 정리되어 재실행할 수 없습니다.");

    public static final CommonErrorCode SERVICE_UNAVAILABLE =
        new CommonErrorCode(HttpStatus.SERVICE_UNAVAILABLE, "C006", "모집 기능을 준비 중입니다.");

    public static final CommonErrorCode INTERNAL_SERVER_ERROR =
        new CommonErrorCode(HttpStatus.INTERNAL_SERVER_ERROR, "C005", "서버 내부 오류입니다.");

}
