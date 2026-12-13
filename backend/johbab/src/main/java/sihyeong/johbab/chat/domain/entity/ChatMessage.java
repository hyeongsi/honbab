package sihyeong.johbab.chat.domain.entity;

import jakarta.persistence.*;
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
@Table(name = "`TB_CHT_MESSAGE`", indexes = {@Index(name = "ix_cht_message_1", columnList = "`APPOINTMENT_ID`, `CREATED_AT_DTM`, `MESSAGE_ID`"), @Index(name = "ix_cht_message_2", columnList = "`SENDER_MEMBER_ID`")})
public class ChatMessage extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MESSAGE_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`SENDER_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Member sender;

    @Column(name = "`MESSAGE_CN`", nullable = false, columnDefinition = "TEXT")
    private String message;
}
