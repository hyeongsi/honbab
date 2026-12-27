package sihyeong.johbab.chat.application;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.domain.entity.Appointment;
import sihyeong.johbab.appointment.domain.entity.AppointmentMember;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.chat.domain.entity.ChatMessage;
import sihyeong.johbab.chat.infrastructure.ChatMessageRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.*;

@Service
public class ChatService {
    public record Message(String messageId,String senderId,String body,String createdAt) {}
    public record Page(List<Message> items,String nextBeforeId) {}
    public record Sent(String messageId,String createdAt) {}
    public record SyncPage(List<Message> items,String lastMessageId,boolean hasMore) {}
    private record Context(Appointment appointment,AppointmentMember member,RestrictionChatPolicy.Access access) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants;
    private final MemberRestrictionRepository restrictions;
    private final MemberBlockRepository blocks;
    private final ChatMessageRepository messages;
    private final IdempotencyExecutor idempotency;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final RestrictionChatPolicy policy=new RestrictionChatPolicy();
    public ChatService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,AppointmentRepository appointments,AppointmentMemberRepository participants,MemberRestrictionRepository restrictions,MemberBlockRepository blocks,ChatMessageRepository messages,IdempotencyExecutor idempotency,org.springframework.context.ApplicationEventPublisher events){
        this.gate=gate;this.members=members;this.appointments=appointments;this.participants=participants;this.restrictions=restrictions;this.blocks=blocks;this.messages=messages;this.idempotency=idempotency;this.events=events;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Page list(long actor,long appointmentId,Long beforeId,int limit){
        gate.requireReady(actor,"READ_CHAT","");
        if(appointmentId<=0 || limit<1 || limit>100 || (beforeId!=null && beforeId<=0)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var context=context(actor,appointmentId);
        if(!context.access().canRead()) throw new BizException(CommonErrorCode.NOT_FOUND);
        var rows=messages.visible(appointmentId,beforeId==null?Long.MAX_VALUE:beforeId,context.member().getJoinedAt(),context.access().readBeforeExclusive(),PageRequest.of(0,limit+1));
        var visible=rows.subList(0,Math.min(limit,rows.size()));
        return new Page(visible.stream().map(m->new Message(m.getId().toString(),m.getSender().getId().toString(),m.getMessage(),m.getCreatedAt().atOffset(ZoneOffset.UTC).toString())).toList(),rows.size()>limit?visible.get(visible.size()-1).getId().toString():null);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SyncPage sync(long actor,long appointmentId,long afterId,int limit){
        gate.requireReady(actor,"READ_CHAT","");
        if(appointmentId<=0 || afterId<0 || limit<1 || limit>100) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var ctx=context(actor,appointmentId);
        if(!ctx.access().canRead()) throw new BizException(CommonErrorCode.NOT_FOUND);
        var rows=messages.visibleAfter(appointmentId,afterId,ctx.member().getJoinedAt(),ctx.access().readBeforeExclusive(),PageRequest.of(0,limit+1));
        var visible=rows.subList(0,Math.min(limit,rows.size()));
        var items=visible.stream().map(m->new Message(m.getId().toString(),m.getSender().getId().toString(),m.getMessage(),m.getCreatedAt().atOffset(ZoneOffset.UTC).toString())).toList();
        return new SyncPage(items,visible.isEmpty()?Long.toString(afterId):visible.get(visible.size()-1).getId().toString(),rows.size()>limit);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Sent send(long actor,long appointmentId,String key,String body){
        gate.requireReady(actor,"SEND_CHAT",key);
        if(appointmentId<=0 || body==null || body.isBlank() || body.length()>2000) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var context=context(actor,appointmentId);
        if(!context.access().canSend()) throw new BizException(CommonErrorCode.FORBIDDEN);
        return idempotency.execute(actor,"SEND_CHAT",key,IdempotencyExecutor.fingerprint(appointmentId,body),()->{
            var message=messages.saveAndFlush(ChatMessage.builder().createdById("member:"+actor).appointment(context.appointment()).sender(context.member().getMember()).message(body).build());
            events.publishEvent(new ChatMessageStored(appointmentId,message.getId()));
            return new Sent(message.getId().toString(),message.getCreatedAt().atOffset(ZoneOffset.UTC).toString());
        },r->r.messageId()+"|"+r.createdAt(),value->{var parts=value.split("\\|",2);return new Sent(parts[0],parts[1]);});
    }
    public record SendResult(String status,String messageId,String createdAt) {}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SendResult result(long actor,long appointmentId,String key,String body){
        gate.requireReady(actor,"READ_CHAT","");
        if(appointmentId<=0 || body==null || body.isBlank() || body.length()>2000) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var ctx=context(actor,appointmentId);
        if(!ctx.access().canRead()) throw new BizException(CommonErrorCode.NOT_FOUND);
        var record=idempotency.lookup(actor,"SEND_CHAT",key,IdempotencyExecutor.fingerprint(appointmentId,body));
        if(record.isEmpty()) return new SendResult("UNKNOWN",null,null);
        var parts=record.get().split("\\|",2);
        if(parts.length!=2) throw new IllegalStateException("Invalid chat result");
        var message=messages.findById(Long.parseLong(parts[0])).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var created=message.getCreatedAt(); var until=ctx.access().readBeforeExclusive();
        if(!message.getAppointment().getId().equals(appointmentId) || !message.getSender().getId().equals(actor) || created.isBefore(ctx.member().getJoinedAt()) || (until!=null && !created.isBefore(until))) throw new BizException(CommonErrorCode.NOT_FOUND);
        return new SendResult("CONFIRMED",parts[0],parts[1]);
    }
    public record AppointmentTerms(String startAt,String endAt,String food) {}
    public record AppointmentItem(String appointmentId,AppointmentTerms mealTerms,String status,String sourceType) {}
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
    public java.util.Optional<AppointmentItem> listAppointment(long actor,long appointmentId){
        gate.requireReady(actor,"READ_CHAT","");
        var ctx=context(actor,appointmentId);
        if(!ctx.access().canRead()) return java.util.Optional.empty();
        var a=ctx.appointment(); var participant=ctx.member();
        boolean left=participant.getLeftAt()!=null;
        var start=left?participant.getReportBasisMealStart():a.getMealStart();
        var end=left?participant.getLeftMealEnd():a.getMealEnd();
        var food=left?participant.getLeftFood():a.getFood();
        // 이전 기록은 취소 시점의 조건을 복원할 수 없어 현재 조건을 노출하지 않는다.
        if(start==null || end==null || food==null) return java.util.Optional.empty();
        return java.util.Optional.of(new AppointmentItem(a.getId().toString(),new AppointmentTerms(start.atOffset(ZoneOffset.UTC).toString(),end.atOffset(ZoneOffset.UTC).toString(),food),left?"CANCELLED":a.getStatus().name(),a.getRecruitment()!=null?"RECRUITMENT":"OFFER"));
    }
    public record ChatMessageStored(long appointmentId,long messageId) {}
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
    public void authorizeSocket(long actor,long appointmentId){
        gate.requireReady(actor,"READ_CHAT","");
        if(appointmentId<=0 || !context(actor,appointmentId).access().canRead()) throw new BizException(CommonErrorCode.NOT_FOUND);
    }
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
    public long initializeSocket(long actor,long appointmentId,Runnable notify){
        gate.requireReady(actor,"READ_CHAT","");
        if(appointmentId<=0 || !context(actor,appointmentId).access().canRead()) throw new BizException(CommonErrorCode.NOT_FOUND);
        long latest=messages.latestId(appointmentId);
        notify.run();
        return latest;
    }
    @Transactional(readOnly=true,propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public long latestMessageId(long appointmentId){return messages.latestId(appointmentId);}
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
    public boolean notifyIfReadable(long actor,long appointmentId,long messageId,Runnable notify){
        gate.requireReady(actor,"READ_CHAT","");
        var ctx=context(actor,appointmentId);
        if(!ctx.access().canRead()) return false;
        var message=messages.findById(messageId).orElse(null);
        if(message==null || !message.getAppointment().getId().equals(appointmentId)) return false;
        var created=message.getCreatedAt();
        var until=ctx.access().readBeforeExclusive();
        if(created.isBefore(ctx.member().getJoinedAt()) || (until!=null && !created.isBefore(until))) return false;
        notify.run();
        return true;
    }
    private Context context(long actor,long id){
        var ids=participants.memberIds(id);
        if(!ids.contains(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        // 모든 참여자의 회원 행을 차단·제한과 같은 순서로 잠가 검사와 메시지 저장을 직렬화한다.
        for(long memberId:ids) members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var appointment=appointments.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var history=participants.history(id);
        if(!history.stream().map(m->m.getMember().getId()).distinct().allMatch(ids::contains)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var self=history.stream().filter(m->m.getMember().getId().equals(actor)).findFirst().orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(self.getLeftAt()!=null && self.getRestrictionReadBefore()==null) return new Context(appointment,self,new RestrictionChatPolicy.Access(false,false,null));
        boolean oneToOne=appointment.getRecruitment()==null || appointment.getRecruitment().getParticipantCapacity()==2;
        LocalDateTime cutoff=self.getRestrictionReadBefore();
        boolean selfPending=false,wholePending=false;
        var pending=restrictions.unresolvedForMembers(ids,List.of(MemberRestriction.CancellationStatus.PENDING,MemberRestriction.CancellationStatus.REVIEW),appointment.getMealStart());
        for(var restriction:pending){
            var memberHistory=history.stream().filter(m->m.getMember().getId().equals(restriction.getMemberId()) && m.getLeftAt()==null).findFirst();
            if(memberHistory.isEmpty()) continue;
            var start=restriction.getStartsAt();
            if(start==null) return new Context(appointment,self,new RestrictionChatPolicy.Access(false,false,null));
            if(oneToOne) wholePending=true;
            else if(appointment.getRecruitment().getAuthor().getId().equals(restriction.getMemberId())) wholePending=true;
            else if(restriction.getMemberId().equals(actor)){selfPending=true;cutoff=earlier(cutoff,start);}
        }
        var a=policy.evaluate(new RestrictionChatPolicy.Facts(true,self.getLeftAt()==null,appointment.getStatus()==Appointment.Status.CANCELLED,oneToOne,wholePending,selfPending,cutoff,self.getLeftAt(),appointment.getCancelledAt(),self.getRestrictionReadBefore()!=null));
        if(oneToOne){
            for(long other:ids) if(other!=actor) for(var block:blocks.activeBetween(actor,other)) {
                if(block.getActiveSince()==null) return new Context(appointment,self,new RestrictionChatPolicy.Access(false,false,null));
                a=new RestrictionChatPolicy.Access(a.canRead(),false,earlier(a.readBeforeExclusive(),block.getActiveSince()));
            }
        }
        return new Context(appointment,self,a);
    }
    private LocalDateTime earlier(LocalDateTime a,LocalDateTime b){if(a==null)return b;if(b==null)return a;return a.isBefore(b)?a:b;}
}
