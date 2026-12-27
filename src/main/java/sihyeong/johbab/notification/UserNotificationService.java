package sihyeong.johbab.notification;

import java.time.*;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@Service
public class UserNotificationService {
    public record Item(String id,String kind,String resourceId,String createdAt,String readAt) {}
    public record Page(List<Item> items,String nextBefore) {}
    private final UserNotificationRepository notifications;
    private final RecruitmentMemberRepository members;
    private final RecruitmentSafetyGate gate;
    public UserNotificationService(UserNotificationRepository notifications,RecruitmentMemberRepository members,RecruitmentSafetyGate gate){
        this.notifications=notifications;this.members=members;this.gate=gate;
    }
    // Called only by trusted domain services in the transaction that changes the domain state.
    @Transactional(propagation=Propagation.MANDATORY)
    public void record(long recipient,String eventKey,UserNotification.Kind kind,long resourceId){
        if(recipient<=0 || resourceId<=0 || eventKey==null || eventKey.isBlank() || eventKey.length()>64 || kind==null)
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        var member=members.findById(recipient).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        notifications.save(new UserNotification(member,eventKey,kind,resourceId,LocalDateTime.now(ZoneOffset.UTC)));
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void recordIfMissing(long recipient,String eventKey,UserNotification.Kind kind,long resourceId) {
        if(!notifications.existsByMember_IdAndEventKey(recipient,eventKey)) record(recipient,eventKey,kind,resourceId);
    }
    @Transactional(readOnly=true)
    public Page list(long actor,long before,int limit){
        gate.requireReady(actor,"LIST_NOTIFICATIONS","");
        if(actor<=0 || before<=0 || limit<1 || limit>50) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        var rows=notifications.before(actor,before,PageRequest.of(0,limit+1));
        var visible=rows.subList(0,Math.min(limit,rows.size()));
        return new Page(visible.stream().map(this::item).toList(),rows.size()>limit?visible.getLast().getId().toString():null);
    }
    @Transactional
    public void markRead(long actor,long id){
        gate.requireReady(actor,"READ_NOTIFICATION","");
        if(actor<=0 || id<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var notification=notifications.findOwnLocked(id,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        notification.markRead(LocalDateTime.now(ZoneOffset.UTC));
    }
    private Item item(UserNotification n){
        return new Item(n.getId().toString(),n.getKind().name(),n.getResourceId().toString(),
            n.getCreatedAt().atOffset(ZoneOffset.UTC).toString(),n.getReadAt()==null?null:n.getReadAt().atOffset(ZoneOffset.UTC).toString());
    }
}
