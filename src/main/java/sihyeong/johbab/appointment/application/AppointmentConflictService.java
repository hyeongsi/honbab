package sihyeong.johbab.appointment.application;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@Service
public class AppointmentConflictService {
    public record Item(String appointmentId, OffsetDateTime startAt, OffsetDateTime endAt, String food) {}
    public record Page(List<Item> items, String nextCursor) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final AppointmentMemberRepository participants;
    public AppointmentConflictService(RecruitmentSafetyGate gate, RecruitmentMemberRepository members, AppointmentMemberRepository participants) {
        this.gate=gate; this.members=members; this.participants=participants;
    }
    @Transactional(readOnly=true)
    public Page find(long actor, OffsetDateTime from, OffsetDateTime to, Long exclude, int limit, String cursor) {
        gate.requireReady(actor,"LIST_APPOINTMENT_CONFLICTS","");
        if(actor<=0 || from==null || to==null || !to.isAfter(from) || limit<1 || limit>50 || (exclude!=null && exclude<=0)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        if(exclude!=null && !participants.ownsActiveAppointment(actor,exclude)) throw new BizException(CommonErrorCode.NOT_FOUND);
        LocalDateTime start=LocalDateTime.ofInstant(from.toInstant(),ZoneOffset.UTC), end=LocalDateTime.ofInstant(to.toInstant(),ZoneOffset.UTC);
        String filter=actor+"|"+start+"|"+end+"|"+(exclude==null?"":exclude)+"|"+limit;
        long before=decode(cursor,filter);
        var rows=participants.ownConflicts(actor,start,end,exclude,before,PageRequest.of(0,limit+1));
        boolean more=rows.size()>limit;
        var items=rows.stream().limit(limit).map(row->{var a=row.getAppointment();return new Item(a.getId().toString(),a.getMealStart().atOffset(ZoneOffset.UTC),a.getMealEnd().atOffset(ZoneOffset.UTC),a.getFood());}).toList();
        String next=more?Base64.getUrlEncoder().withoutPadding().encodeToString((filter+"|"+items.getLast().appointmentId()).getBytes(StandardCharsets.UTF_8)):null;
        return new Page(items,next);
    }
    private long decode(String cursor,String filter){
        if(cursor==null)return Long.MAX_VALUE;
        if(cursor.length()>512)throw new BizException(CommonErrorCode.BAD_REQUEST);
        try {String raw=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8);String prefix=filter+"|";if(!raw.startsWith(prefix))throw new IllegalArgumentException();long id=Long.parseLong(raw.substring(prefix.length()));if(id<=0)throw new IllegalArgumentException();return id;}
        catch(IllegalArgumentException e){throw new BizException(CommonErrorCode.BAD_REQUEST);}
    }
}
