package sihyeong.johbab.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.hibernate.annotations.ColumnDefault;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
@MappedSuperclass
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class AuditableEntity {
    @Column(name = "`CREATED_BY_ID`", nullable = false, length = 100, updatable = false)
    private String createdById;
    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "`CREATED_AT_DTM`", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @Column(name = "`UPDATED_BY_ID`", nullable = false, length = 100)
    private String updatedById;
    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "`UPDATED_AT_DTM`", nullable = false)
    private LocalDateTime updatedAt;
    @Transient
    private boolean updateActorProvided;

    public void recordUpdatedBy(String actorId) {
        validateActor(actorId);
        this.updatedById = actorId;
        this.updateActorProvided = true;
    }

    @PrePersist
    protected void prepareInsert() {
        validateActor(createdById);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        this.createdAt = now;
        this.updatedAt = now;
        this.updatedById = createdById;
    }

    @PreUpdate
    protected void prepareUpdate() {
        if (!updateActorProvided) {
            throw new IllegalStateException("수정 행위자를 먼저 지정해야 합니다.");
        }
        this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
        this.updateActorProvided = false;
    }

    private static void validateActor(String actorId) {
        if (actorId == null || actorId.isBlank() || actorId.length() > 100) {
            throw new IllegalArgumentException("유효한 행위자 식별자가 필요합니다.");
        }
    }
}
