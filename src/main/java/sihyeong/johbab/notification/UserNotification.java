package sihyeong.johbab.notification;

import java.time.LocalDateTime;
import jakarta.persistence.*;
import org.hibernate.annotations.Comment;

@Entity
@Table(name="`TB_NTF_INBOX`", uniqueConstraints=@UniqueConstraint(name="uk_ntf_recipient_event",columnNames={"`MEMBER_ID`","`EVENT_KEY`"}),
       indexes=@Index(name="ix_ntf_member_id",columnList="`MEMBER_ID`, `NOTIFICATION_ID`"))
@Comment("사용자 알림 보관함")
public class UserNotification {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="`NOTIFICATION_ID`",columnDefinition="BIGINT UNSIGNED") @Comment("알림 식별자")
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="`MEMBER_ID`",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("수신 회원")
    private sihyeong.johbab.member.domain.entity.Member member;
    @Column(name="`EVENT_KEY`",nullable=false,length=64) @Comment("이벤트 식별자")
    private String eventKey;
    @Column(name="`KIND_CD`",nullable=false,length=40) @Comment("알림 종류")
    @Enumerated(EnumType.STRING) private Kind kind;
    @Column(name="`RESOURCE_ID`",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("관련 조건 변경 식별자")
    private Long resourceId;
    @Column(name="`CREATED_AT_DTM`",nullable=false) @Comment("생성 시각")
    private LocalDateTime createdAt;
    @Column(name="`READ_AT_DTM`") @Comment("읽음 시각")
    private LocalDateTime readAt;
    public enum Kind { CHANGE_PROPOSED, CHANGE_REMINDER, CHANGE_RESULT, CHANGE_WITHDRAWN, OFFER_CHANGE_PROPOSED, OFFER_CHANGE_RESULT, OFFER_CHANGE_WITHDRAWN }
    protected UserNotification(){}
    public UserNotification(sihyeong.johbab.member.domain.entity.Member member,String eventKey,Kind kind,long resourceId,LocalDateTime now){
        this.member=member;this.eventKey=eventKey;this.kind=kind;this.resourceId=resourceId;this.createdAt=now;
    }
    public Long getId(){return id;} public Kind getKind(){return kind;} public Long getResourceId(){return resourceId;}
    public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getReadAt(){return readAt;}
    public void markRead(LocalDateTime at){if(readAt==null) readAt=at;}
}
