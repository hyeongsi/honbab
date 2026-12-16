package sihyeong.johbab.common.file.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import sihyeong.johbab.common.file.domain.entity.StoredFile;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
    Optional<StoredFile> findByIdAndCreatedByIdAndStatus(Long id, String actor, String status);
}
