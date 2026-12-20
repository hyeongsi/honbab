package sihyeong.johbab.member;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.member.application.MyProfileService;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@SpringBootTest(properties = {
    "spring.config.import=optional:classpath:config/database-dev.properties",
    "spring.datasource.url=jdbc:h2:mem:profile_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"
})
class MyProfileServiceTest {
    @Autowired MyProfileService service;
    @Autowired RecruitmentMemberRepository members;

    private long member(String name) {
        return members.saveAndFlush(Member.builder().createdById("test").nickname(name).introduction("hello").build()).getId();
    }

    @Test void updatesOnlyAuthenticatedMemberAndRecordsActor() {
        long first = member("first"), second = member("second");
        var updated = service.update(first, Map.of("nickname", "updated"));
        assertEquals("updated", updated.nickname());
        assertEquals("hello", updated.introduction());
        assertEquals("second", service.get(second).nickname());
        assertEquals("member:" + first, members.findById(first).orElseThrow().getUpdatedById());
    }

    @Test void acceptsExplicitNullIntroductionButRejectsInvalidAndUnsupportedFields() {
        long id = member("first");
        Map<String, Object> clear = new HashMap<>();
        clear.put("introduction", null);
        assertNull(service.update(id, clear).introduction());
        assertThrows(BizException.class, () -> service.update(id, Map.of("nickname", " ")));
        assertThrows(BizException.class, () -> service.update(id, Map.of("nickname", "x".repeat(51))));
        assertThrows(BizException.class, () -> service.update(id, Map.of("introduction", "x".repeat(1001))));
        assertThrows(BizException.class, () -> service.update(id, Map.of("photo", "https://example.org")));
        assertThrows(BizException.class, () -> service.update(id, Map.of()));
        assertEquals("first", service.get(id).nickname());
    }
}
