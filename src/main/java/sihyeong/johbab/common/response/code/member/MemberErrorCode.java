package sihyeong.johbab.common.response.code.member;

import org.springframework.http.HttpStatus;
import sihyeong.johbab.common.response.code.CommonErrorCode;

public class MemberErrorCode extends CommonErrorCode {

    protected MemberErrorCode(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static final MemberErrorCode MEMBER_NOT_FOUND =
        new MemberErrorCode(HttpStatus.NOT_FOUND, "M001", "회원을 찾을 수 없습니다.");

    public static final MemberErrorCode DUPLICATE_MEMBER =
        new MemberErrorCode(HttpStatus.CONFLICT, "M002", "이미 존재하는 회원입니다.");

    public static final MemberErrorCode INVALID_PASSWORD =
        new MemberErrorCode(HttpStatus.BAD_REQUEST, "M003", "비밀번호가 일치하지 않습니다.");
}
