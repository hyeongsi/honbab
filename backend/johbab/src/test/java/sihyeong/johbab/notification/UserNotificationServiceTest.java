package sihyeong.johbab.notification;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@SpringBootTest(properties={
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:inbox_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class UserNotificationServiceTest {
 @MockitoBean RecruitmentSafetyGate gate;
 @Autowired UserNotificationService service;
 @Autowired UserNotificationRepository notifications;
 @Autowired RecruitmentMemberRepository members;
 @Autowired PlatformTransactionManager manager;
 @Test void recordsAtomicallyAndOnlyRecipientCanRead() {
  var tx=new TransactionTemplate(manager);
  long one=members.saveAndFlush(Member.builder().createdById("test").nickname("one").build()).getId();
  long two=members.saveAndFlush(Member.builder().createdById("test").nickname("two").build()).getId();
  tx.executeWithoutResult(t->service.record(one,"event-1",UserNotification.Kind.CHANGE_PROPOSED,42));
  var page=service.list(one,Long.MAX_VALUE,20);
  assertEquals(1,page.items().size());assertTrue(service.list(two,Long.MAX_VALUE,20).items().isEmpty());
  long id=Long.parseLong(page.items().getFirst().id());
  assertEquals(404,assertThrows(BizException.class,()->service.markRead(two,id)).getErrorCode().getStatus().value());
  service.markRead(one,id);String first=service.list(one,Long.MAX_VALUE,20).items().getFirst().readAt();
  assertNotNull(first);service.markRead(one,id);
  assertEquals(first,service.list(one,Long.MAX_VALUE,20).items().getFirst().readAt());
  tx.executeWithoutResult(t->{service.record(one,"event-rollback",UserNotification.Kind.CHANGE_RESULT,42);t.setRollbackOnly();});
  assertEquals(1,service.list(one,Long.MAX_VALUE,20).items().size());
 }
}
