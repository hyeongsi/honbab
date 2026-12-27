package sihyeong.johbab.common.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.common.response.code.ErrorCode;

@Getter
@AllArgsConstructor
public class ApiResponse<T> {

    private final boolean success;
    private final String code;
    private final String message;
    private final T data;

    // 성공 응답 (데이터 포함)
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, "", "요청에 성공했습니다.", data);
    }

    // 성공 응답 (데이터 없음 - 생성, 수정, 삭제 등)
    public static <T> ApiResponse<T> success() {
        return new ApiResponse<>(true, "", "요청에 성공했습니다.", null);
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode) {
        return new ApiResponse<>(false, errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> ApiResponse<T> fail() {
        return new ApiResponse<>(false, "E001", "요청을 처리하는 중 오류가 발생했습니다.", null);
    }
}
