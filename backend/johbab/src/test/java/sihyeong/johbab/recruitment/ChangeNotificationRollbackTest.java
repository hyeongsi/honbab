package sihyeong.johbab.recruitment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.notification.UserNotificationService;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;

@SpringBootTest(properties={
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:change_rollback;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class ChangeNotificationRollbackTest {
 @MockitoBean RecruitmentSafetyGate gate;
 @MockitoBean UserNotificationService notifications;
 @Autowired ChangeTermsService service;
 @Autowired RecruitmentMemberRepository members;
 @Autowired RecruitmentAreaRepository areas;
 @Autowired RecruitmentRepository recruitments;
 @Autowired RevisionRepository revisions;
 @Autowired ChangeProposalRepository proposals;
 @Autowired AppointmentRepository appointments;
 @Autowired AppointmentMemberRepository participants;
 @Test void notificationFailureRollsBackProposalAndCanRetry() {
  var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
  var other=members.saveAndFlush(Member.builder().createdById("test").nickname("other").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("change-rollback").name("area").build());
  var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(2).status(Recruitment.Status.OPEN).build());
  var now=LocalDateTime.now(ZoneOffset.UTC);
  var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("old").build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(rev.getMealStart()).mealEnd(rev.getMealEnd()).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(author).joinedAt(now.minusDays(1)).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(other).joinedAt(now.minusDays(1)).build());
  doThrow(new IllegalStateException("storage down")).doNothing().when(notifications).record(anyLong(),anyString(),any(),anyLong());
  var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
  assertThrows(IllegalStateException.class,()->service.propose(author.getId(),"retry-key",r.getId(),rev.getId(),start,start.plusHours(1),"new",null));
  assertEquals(0,proposals.count());
  assertEquals("old",appointments.findById(ap.getId()).orElseThrow().getFood());
  assertEquals("PENDING",service.propose(author.getId(),"retry-key",r.getId(),rev.getId(),start,start.plusHours(1),"new",null).state());
  assertEquals(1,proposals.count());
 }
}
