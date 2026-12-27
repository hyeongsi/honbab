package sihyeong.johbab.safety;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;

class RestrictionRecoveryServiceTest {
    final RecruitmentSafetyGate gate=mock(RecruitmentSafetyGate.class);
    final RestrictionOperatorAuthorization auth=mock(RestrictionOperatorAuthorization.class);
    final RecruitmentMemberRepository members=mock(RecruitmentMemberRepository.class);
    final MemberRestrictionRepository restrictions=mock(MemberRestrictionRepository.class);
    final ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    final MemberRestrictionService service=new MemberRestrictionService(gate,auth,members,restrictions,mock(ApplicationRepository.class),mock(RevisionRepository.class),mock(MealOfferRepository.class),events);
    @Test void unauthorizedOperatorCannotReadOrRetry() {
        doThrow(new BizException(sihyeong.johbab.common.response.code.CommonErrorCode.FORBIDDEN)).when(auth).requireAuthorized(5);
        assertThrows(BizException.class,()->service.unresolved(5,null,10));
        assertThrows(BizException.class,()->service.retry(5,12));
        verifyNoInteractions(restrictions,events);
    }
    @Test void listReturnsMinimumInformationAndCursor() {
        var first=mock(MemberRestriction.class);var second=mock(MemberRestriction.class);
        when(first.getId()).thenReturn(1L);when(first.getCancellationStatus()).thenReturn(MemberRestriction.CancellationStatus.REVIEW);
        when(second.getId()).thenReturn(2L);
        when(restrictions.findUnresolved(anyCollection(),isNull(),any(Pageable.class))).thenReturn(List.of(first,second));
        var result=service.unresolved(5,null,1);
        assertEquals("1",result.nextCursor()); assertEquals("REVIEW",result.items().get(0).cancellationStatus());
    }
    @Test void retryCannotResumeAfterAppeal() {
        var member=mock(Member.class);var restriction=MemberRestriction.create(member,5,LocalDateTime.now(),7);
        restriction.cancellationNeedsReview(); restriction.release(5,LocalDateTime.now());
        when(restrictions.findMemberId(12)).thenReturn(Optional.of(7L));
        when(members.findLocked(7)).thenReturn(Optional.of(member));
        when(restrictions.findLocked(12)).thenReturn(Optional.of(restriction));
        assertThrows(BizException.class,()->service.retry(5,12)); verifyNoInteractions(events);
    }
}
