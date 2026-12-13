package sihyeong.johbab.common.exception.member;

import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.member.MemberErrorCode;

public class MemberException extends BizException {

    public MemberException(MemberErrorCode errorCode) {
        super(errorCode);
    }

    public MemberException(MemberErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
