package sihyeong.johbab.auditdelivery;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class AuditDeliveryConfiguration {
 @Bean @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.security-audit-destination.s3.enabled",havingValue="false",matchIfMissing=true) @ConditionalOnMissingBean(ImmutableAuditDestination.class) ImmutableAuditDestination unavailableAuditDestination(){return new UnavailableImmutableAuditDestination();}
}
