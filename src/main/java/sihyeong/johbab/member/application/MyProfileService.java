package sihyeong.johbab.member.application;

import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@Service
public class MyProfileService {
    private final RecruitmentMemberRepository members;
    public record Profile(String memberId, String nickname, String introduction, String photo, boolean discoveryEnabled) {}

    public MyProfileService(RecruitmentMemberRepository members) { this.members = members; }

    @Transactional(readOnly = true)
    public Profile get(long actor) {
        return profile(members.findById(actor).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND)));
    }

    @Transactional
    public Profile update(long actor, Map<String, Object> request) {
        if (request.isEmpty() || !Set.of("nickname", "introduction").containsAll(request.keySet()))
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        Member member = members.findLocked(actor).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        String nickname = member.getNickname();
        String introduction = member.getIntroduction();
        if (request.containsKey("nickname")) {
            Object value = request.get("nickname");
            if (!(value instanceof String text) || text.isBlank() || text.length() > 50)
                throw new BizException(CommonErrorCode.BAD_REQUEST);
            nickname = text;
        }
        if (request.containsKey("introduction")) {
            Object value = request.get("introduction");
            if (value != null && (!(value instanceof String) || ((String) value).length() > 1000))
                throw new BizException(CommonErrorCode.BAD_REQUEST);
            introduction = (String) value;
        }
        member.updateProfile(nickname, introduction, "member:" + actor);
        return profile(member);
    }

    private Profile profile(Member member) {
        // Photo disclosure and upload linking require a separate authorization policy.
        return new Profile(member.getId().toString(), member.getNickname(), member.getIntroduction(), null, member.isDiscoveryEnabled());
    }
}
