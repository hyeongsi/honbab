package sihyeong.johbab.safety;
import org.springframework.stereotype.Component;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
@Component
public class UnavailableRestrictionOperatorAuthorization implements RestrictionOperatorAuthorization {
    @Override public void requireAuthorized(long operatorId) {throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);}
}
