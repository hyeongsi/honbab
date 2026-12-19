package sihyeong.johbab.appointment.application;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
@Service
public class MyAppointmentService {
    public record Page(List<ChatService.AppointmentItem> items,String nextCursor) {}
    private final RecruitmentSafetyGate gate;private final RecruitmentMemberRepository members;private final AppointmentMemberRepository participants;private final ChatService chat;
    public MyAppointmentService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,AppointmentMemberRepository participants,ChatService chat){this.gate=gate;this.members=members;this.participants=participants;this.chat=chat;}
    public Page list(long actor,int limit,String cursor){
        gate.requireReady(actor,"LIST_MY_APPOINTMENTS","");
        if(actor<=0 || limit<1 || limit>50)throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor))throw new BizException(CommonErrorCode.UNAUTHORIZED);
        long last=decode(actor,limit,cursor);var result=new ArrayList<ChatService.AppointmentItem>();boolean more=false;
        for(int batch=0;batch<5 && result.size()<limit;batch++){
            var ids=participants.listOwnAppointmentIds(actor,last,PageRequest.of(0,limit+1));
            if(ids.isEmpty()){more=false;break;}
            int scanned=0;
            for(long id:ids){
                if(scanned==limit || result.size()==limit)break;
                scanned++;last=id;
                try {chat.listAppointment(actor,id).ifPresent(result::add);}
                catch(BizException ex){if(ex.getErrorCode()!=CommonErrorCode.NOT_FOUND)throw ex;}
            }
            more=ids.size()>scanned;if(!more)break;
        }
        return new Page(List.copyOf(result),more?encode(actor,limit,last):null);
    }
    private static String encode(long actor,int limit,long before){return Base64.getUrlEncoder().withoutPadding().encodeToString((actor+":"+limit+":"+before).getBytes(StandardCharsets.UTF_8));}
    private static long decode(long actor,int limit,String cursor){
        if(cursor==null)return Long.MAX_VALUE;
        if(cursor.length()>256)throw new BizException(CommonErrorCode.BAD_REQUEST);
        try{var v=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8).split(":",-1);if(v.length!=3 || Long.parseLong(v[0])!=actor || Integer.parseInt(v[1])!=limit)throw new IllegalArgumentException();long id=Long.parseLong(v[2]);if(id<=0)throw new IllegalArgumentException();return id;}
        catch(IllegalArgumentException ex){throw new BizException(CommonErrorCode.BAD_REQUEST);}
    }
}
