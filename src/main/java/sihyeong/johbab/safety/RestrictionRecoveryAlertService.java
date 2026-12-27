package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
@Service
public class RestrictionRecoveryAlertService {
    public record Alert(String id,String restrictionId,String kind,String deliveryStatus,LocalDateTime createdAt,int attempts,LocalDateTime nextAttemptAt) {}
    public record Page(List<Alert> items,String nextCursor) {}
    private final RestrictionRecoveryAlertRepository alerts;
    private final RestrictionOperatorAuthorization authorization;
    private final RecruitmentSafetyGate gate;
    public RestrictionRecoveryAlertService(RestrictionRecoveryAlertRepository alerts,RestrictionOperatorAuthorization authorization,RecruitmentSafetyGate gate){this.alerts=alerts;this.authorization=authorization;this.gate=gate;}
    @Transactional(readOnly=true)
    public Page list(long operator,Long afterId,int limit){
        gate.requireReady(operator,"VIEW_RESTRICTION_ALERTS",""); authorization.requireAuthorized(operator);
        if(limit<1 || limit>100 || (afterId!=null && afterId<=0)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var rows=alerts.list(afterId,PageRequest.of(0,limit+1));var visible=rows.subList(0,Math.min(limit,rows.size()));
        return new Page(visible.stream().map(a->new Alert(a.getId().toString(),a.getRestrictionId().toString(),a.getKind().name(),a.getDeliveryStatus().name(),a.getCreatedAt(),a.getAttemptCount(),a.getNextAttemptAt())).toList(),rows.size()>limit?visible.get(visible.size()-1).getId().toString():null);
    }
}
