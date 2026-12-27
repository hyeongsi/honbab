package sihyeong.johbab.common.file.domain.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.Comment;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_CM_STORED_FILE`",
    uniqueConstraints = {@UniqueConstraint(name = "uk_stored_file_storage_1", columnNames = {"`STORAGE_TYPE_CD`", "`STORAGE_KEY_ID`"})})
@Comment("저장 파일 메타데이터")
@Check(name = "ck_tb_cm_stored_file_file_size", constraints = "FILE_SIZE_VAL > 0")
public class StoredFile extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`FILE_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("파일 식별자")
    private Long id;

    @Column(name = "`ORIGINAL_NM`", nullable = false, length = 255)
    @Comment("사용자 원본 파일명")
    private String originalName;

    @Column(name = "`STORAGE_KEY_ID`", nullable = false, length = 255)
    @Comment("실제 저장소 식별 키")
    private String storageKey;

    @Column(name = "`STORAGE_TYPE_CD`", nullable = false, length = 20)
    @Comment("저장소 타입 (Local, S3 등)")
    private String storageType;

    @Column(name = "`CONTENT_TYPE_VAL`", nullable = false, length = 100)
    @Comment("서버에서 확인한 MIME Type")
    private String contentType;

    @Column(name = "`EXTENSION_VAL`", nullable = false, length = 20)
    @Comment("파일 확장자")
    private String extension;

    @Column(name = "`FILE_SIZE_VAL`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("파일 크기(Byte)")
    private Long fileSize;

    @Column(name = "`PURPOSE_CN`", nullable = false, length = 30)
    @Comment("파일 사용 목적")
    private String purpose;

    @Column(name = "`STATUS_CD`", nullable = false, length = 20)
    @Comment("파일 관리 상태")
    private String status;

}
