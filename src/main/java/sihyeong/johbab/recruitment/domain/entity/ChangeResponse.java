package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import sihyeong.johbab.appointment.domain.entity.AppointmentMember;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_RCT_CHANGE_RESPONSE`", uniqueConstraints = {@UniqueConstraint(name = "uk_rct_change_response_1", columnNames = {"`PROPOSAL_ID`", "`APPOINTMENT_MEMBER_ID`"})}, indexes = {@Index(name = "ix_rct_change_response_1", columnList = "`APPOINTMENT_MEMBER_ID`")})
@Comment("모집 조건 변경 응답")
public class ChangeResponse extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`RESPONSE_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("조건 변경 응답 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`PROPOSAL_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 조건 변경 제안 식별자")
    private ChangeProposal proposal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPOINTMENT_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("약속 참여 이력 식별자")
    private AppointmentMember appointmentMember;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`RESPONSE_STATUS_CD`", nullable = false, length = 20)
    @Comment("조건 변경 응답 상태 코드")
    private Status status;

    @Column(name = "`PROCESSED_AT_DTM`")
    @Comment("응답 또는 처리 일시")
    private LocalDateTime processedAt;

    public void respond(Status outcome,LocalDateTime at) {
        if(status!=Status.PENDING || (outcome!=Status.AGREED && outcome!=Status.REJECTED && outcome!=Status.EXPIRED))
            throw new IllegalStateException("Invalid response transition");
        status=outcome;processedAt=at;
    }
    public enum Status { PENDING, AGREED, REJECTED, EXPIRED }
}
