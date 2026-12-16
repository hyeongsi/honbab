package sihyeong.johbab.auth;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, Long> {
    @EntityGraph(attributePaths="member")
    Optional<ExternalIdentity> findByIssuerAndSubject(String issuer, String subject);
}
