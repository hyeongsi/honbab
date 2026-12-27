package sihyeong.johbab.recruitment.application;

import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import org.springframework.stereotype.Component;


/** Fail closed until authorization and idempotency have been implemented. */
@Component
public class UnavailableSafetyGate implements RecruitmentSafetyGate {
    @Override public void requireReady(long memberId, String operation, String key) {
        throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);
    }
}
