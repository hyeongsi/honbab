package sihyeong.johbab.auth;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@Service
public class RegistrationService {
    private final ExternalIdentityRepository identities;
    private final RecruitmentMemberRepository members;
    public RegistrationService(ExternalIdentityRepository identities, RecruitmentMemberRepository members) {
        this.identities = identities;
        this.members = members;
    }

    @Transactional
    public RegistrationController.Result register(Jwt token, String nickname) {
        String issuer = token.getClaimAsString("iss"), subject = token.getSubject();
        if (issuer == null || issuer.isBlank() || issuer.length() > 384 ||
            subject == null || subject.isBlank() || subject.length() > 255 ||
            nickname == null || nickname.isBlank() || nickname.length() > 50)
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        var existing = identities.findByIssuerAndSubject(issuer, subject);
        if (existing.isPresent()) return new RegistrationController.Result(existing.get().getMember().getId().toString());
        Member member = members.saveAndFlush(Member.builder().createdById("registration").nickname(nickname).build());
        identities.saveAndFlush(new ExternalIdentity(issuer, subject, member));
        return new RegistrationController.Result(member.getId().toString());
    }
}
