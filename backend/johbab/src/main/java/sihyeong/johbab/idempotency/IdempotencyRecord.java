package sihyeong.johbab.idempotency;
import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
@Entity
@Table(name="`TB_API_IDEMPOTENCY`", uniqueConstraints=@UniqueConstraint(name="uk_idem_actor_operation_key",columnNames={"member_id","operation","key_hash"}))
@Comment("멱등 요청 결과")
public class IdempotencyRecord {
    @Comment("식별자") @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Comment("회원 식별자") @Column(name="member_id",nullable=false) private Long memberId;
    @Comment("작업 종류") @Column(nullable=false,length=48) private String operation;
    @Comment("키 해시") @Column(name="key_hash",nullable=false,length=64) private String keyHash;
    @Comment("요청 해시") @Column(name="request_hash",nullable=false,length=64) private String requestHash;
    @Comment("처리 결과") @Column(name="result_value",nullable=false,length=512) private String resultValue;
    protected IdempotencyRecord() {}
    public IdempotencyRecord(long memberId,String operation,String keyHash,String requestHash,String resultValue) {
        this.memberId=memberId;this.operation=operation;this.keyHash=keyHash;this.requestHash=requestHash;this.resultValue=resultValue;
    }
    public String getRequestHash(){return requestHash;}
    public String getResultValue(){return resultValue;}
}
