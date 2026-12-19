package sihyeong.johbab.chat.application;

import java.time.LocalDateTime;

/** 이용 제한에 관한 규칙만 판정한다. 호출자는 기본 참여·차단 권한을 별도로 검증해야 한다. */
public final class RestrictionChatPolicy {
    public record Facts(boolean baselineAccessAllowed, boolean currentlyJoined, boolean appointmentCancelled,
                        boolean oneToOne, boolean authorRestrictionPending, boolean memberRestrictionPending,
                        LocalDateTime restrictionStartedAt, LocalDateTime leftAt, LocalDateTime cancelledAt,
                        boolean restrictionCausedDeparture) {}
    public record Access(boolean canRead,boolean canSend,LocalDateTime readBeforeExclusive) {}
    public Access evaluate(Facts f) {
        if(!f.baselineAccessAllowed()) return new Access(false,false,null);
        LocalDateTime cutoff=null;
        if(f.appointmentCancelled()) {
            if(f.cancelledAt()==null) return new Access(false,false,null);
            cutoff=f.cancelledAt();
        }
        if(!f.currentlyJoined()) {
            if(f.leftAt()==null) return new Access(false,false,null);
            cutoff=earlier(cutoff,f.leftAt());
        }
        boolean groupMemberRestriction=!f.oneToOne() && f.memberRestrictionPending();
        if(groupMemberRestriction || (!f.oneToOne() && f.restrictionCausedDeparture())) {
            if(f.restrictionStartedAt()==null) return new Access(false,false,null);
            cutoff=earlier(cutoff,f.restrictionStartedAt());
        }
        boolean blockedByRestriction=f.authorRestrictionPending() || f.memberRestrictionPending();
        return new Access(true,f.currentlyJoined() && !f.appointmentCancelled() && !blockedByRestriction,cutoff);
    }
    private LocalDateTime earlier(LocalDateTime first,LocalDateTime second){return first==null || second.isBefore(first)?second:first;}
}
