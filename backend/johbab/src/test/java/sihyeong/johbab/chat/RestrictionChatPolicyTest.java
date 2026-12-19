package sihyeong.johbab.chat;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import sihyeong.johbab.chat.application.RestrictionChatPolicy;
class RestrictionChatPolicyTest {
    final RestrictionChatPolicy policy=new RestrictionChatPolicy();
    final LocalDateTime start=LocalDateTime.of(2026,1,1,10,0),end=start.plusMinutes(5);
    @Test void groupRestrictedMemberCannotReadAfterRestrictionOrSend(){
        var a=policy.evaluate(new RestrictionChatPolicy.Facts(true,true,false,false,false,true,start,null,null,false));
        assertTrue(a.canRead());assertFalse(a.canSend());assertEquals(start,a.readBeforeExclusive());
    }
    @Test void afterAppealGroupMemberCanReadAndSendAgain(){
        var a=policy.evaluate(new RestrictionChatPolicy.Facts(true,true,false,false,false,false,start,null,null,false));
        assertTrue(a.canSend());assertNull(a.readBeforeExclusive());
    }
    @Test void cancelledGroupMemberKeepsRestrictionCutoff(){
        var a=policy.evaluate(new RestrictionChatPolicy.Facts(true,false,false,false,false,false,start,end,null,true));
        assertFalse(a.canSend());assertEquals(start,a.readBeforeExclusive());
    }
    @Test void oneToOnePendingIsReadOnlyWithoutRestrictionCutoff(){
        var a=policy.evaluate(new RestrictionChatPolicy.Facts(true,true,false,true,false,true,start,null,null,false));
        assertTrue(a.canRead());assertFalse(a.canSend());assertNull(a.readBeforeExclusive());
    }
    @Test void missingCancellationTimeAndOtherDenialAreFailClosed(){
        assertFalse(policy.evaluate(new RestrictionChatPolicy.Facts(true,true,true,true,false,false,null,null,null,false)).canRead());
        assertFalse(policy.evaluate(new RestrictionChatPolicy.Facts(false,true,false,true,false,false,null,null,null,false)).canRead());
    }
}
