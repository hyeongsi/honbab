package sihyeong.johbab.recruitment.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import sihyeong.johbab.area.domain.entity.Area;
public interface RecruitmentAreaRepository extends JpaRepository<Area,Long> {}
