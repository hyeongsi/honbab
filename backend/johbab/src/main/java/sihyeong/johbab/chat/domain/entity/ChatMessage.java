package sihyeong.johbab.chat.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import sihyeong.johbab.appointment.domain.entity.Appointment;
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.member.domain.entity.Member;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_CHT_MESSAGE`", indexes = {@Index(name = "ix_cht_message_1", columnList = "`APPOINTMENT_ID`, `CREATED_AT_DTM`, `MESSAGE_ID`"), @Index(name = "ix_cht_message_2", columnList = "`SENDER_MEMBER_ID`"), @Index(name = "ix_cht_message_3", columnList = "`APPOINTMENT_ID`, `MESSAGE_ID`")})
@Comment("약속 채팅 메시지")
public class ChatMessage extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MESSAGE_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("채팅 메시지 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("약속 식별자")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`SENDER_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("발신자 회원 식별자")
    private Member sender;

    @Column(name = "`MESSAGE_CN`", nullable = false, columnDefinition = "TEXT")
    @Comment("채팅 메시지 내용")
    private String message;
}
