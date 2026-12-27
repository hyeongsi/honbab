package sihyeong.johbab.auditdelivery;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
class S3ImmutableAuditDestinationTest {
 final Clock clock=Clock.fixed(Instant.parse("2026-12-19T00:00:00Z"),ZoneOffset.UTC);
 final ImmutableAuditDestination.Envelope event=new ImmutableAuditDestination.Envelope(UUID.randomUUID().toString(),"AUTHENTICATION_FAILURE","v1|OTHER","2026-12-19T00:00:00Z");
 S3ImmutableAuditDestination create(S3Client client){return new S3ImmutableAuditDestination(client,"test-audit-bucket","events/","123456789012","210987654321",30,true,clock);}
 @Test void conditionalCreateAndVerifiedVersionRequireExactContentAndRetention() throws Exception {
  var s3=mock(S3Client.class);var adapter=create(s3);
  when(s3.getObjectLockConfiguration(any(GetObjectLockConfigurationRequest.class))).thenReturn(GetObjectLockConfigurationResponse.builder().objectLockConfiguration(ObjectLockConfiguration.builder().objectLockEnabled(ObjectLockEnabled.ENABLED).build()).build());
  when(s3.getBucketVersioning(any(GetBucketVersioningRequest.class))).thenReturn(GetBucketVersioningResponse.builder().status(BucketVersioningStatus.ENABLED).build());assertTrue(adapter.ready());
  adapter.submit(event);var request=ArgumentCaptor.forClass(PutObjectRequest.class);var body=ArgumentCaptor.forClass(RequestBody.class);verify(s3).putObject(request.capture(),body.capture());
  assertEquals("*",request.getValue().ifNoneMatch());assertEquals(ObjectLockMode.COMPLIANCE,request.getValue().objectLockMode());assertEquals("123456789012",request.getValue().expectedBucketOwner());var bytes=body.getValue().contentStreamProvider().newStream().readAllBytes();
  var head=HeadObjectResponse.builder().versionId("v1").lastModified(clock.instant()).objectLockMode(ObjectLockMode.COMPLIANCE).objectLockRetainUntilDate(clock.instant().plus(Duration.ofDays(31))).contentLength((long)bytes.length).build();
  when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head);when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().versionId("v1").build(),bytes));
  assertEquals(ImmutableAuditDestination.Observation.VERIFIED,adapter.inspect(event).observation());var get=ArgumentCaptor.forClass(GetObjectRequest.class);verify(s3).getObjectAsBytes(get.capture());assertEquals("v1",get.getValue().versionId());
  when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().versionId("wrong").build(),bytes));assertEquals(ImmutableAuditDestination.Observation.UNKNOWN,adapter.inspect(event).observation());
  when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().versionId("v1").build(),"tampered".getBytes(StandardCharsets.UTF_8)));assertEquals(ImmutableAuditDestination.Observation.UNKNOWN,adapter.inspect(event).observation());
 }
 @Test void rejectsUnverifiedProtectionOrWeakConfiguration(){
  var s3=mock(S3Client.class);var adapter=create(s3);assertFalse(adapter.ready());
  when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().versionId("v1").lastModified(clock.instant()).objectLockMode(ObjectLockMode.GOVERNANCE).objectLockRetainUntilDate(clock.instant().plus(Duration.ofDays(31))).contentLength(100L).build());
  assertEquals(ImmutableAuditDestination.Observation.UNKNOWN,adapter.inspect(event).observation());
  when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().versionId("v1").lastModified(clock.instant()).objectLockMode(ObjectLockMode.COMPLIANCE).objectLockRetainUntilDate(clock.instant().plus(Duration.ofDays(29))).contentLength(100L).build());assertEquals(ImmutableAuditDestination.Observation.UNKNOWN,adapter.inspect(event).observation());
  assertThrows(IllegalArgumentException.class,()->new S3ImmutableAuditDestination(s3,"test-audit-bucket","events/","123456789012","123456789012",30,true,clock));
  assertThrows(IllegalArgumentException.class,()->new S3ImmutableAuditDestination(s3,"test-audit-bucket","events/","123456789012","210987654321",0,true,clock));
  assertThrows(IllegalArgumentException.class,()->new S3ImmutableAuditDestination(s3,"test-audit-bucket","events/","123456789012","210987654321",30,false,clock));
 }
 @Test void optionalConfigurationRequiresExplicitValues(){
  new org.springframework.boot.test.context.runner.ApplicationContextRunner().withUserConfiguration(AuditDeliveryConfiguration.class,S3ImmutableAuditDestination.S3Configuration.class).run(c->assertInstanceOf(UnavailableImmutableAuditDestination.class,c.getBean(ImmutableAuditDestination.class)));
  new org.springframework.boot.test.context.runner.ApplicationContextRunner().withUserConfiguration(AuditDeliveryConfiguration.class,S3ImmutableAuditDestination.S3Configuration.class).withPropertyValues("app.security-audit-destination.s3.enabled=true").run(c->assertNotNull(c.getStartupFailure()));
  new org.springframework.boot.test.context.runner.ApplicationContextRunner().withUserConfiguration(AuditDeliveryConfiguration.class,S3ImmutableAuditDestination.S3Configuration.class).withPropertyValues("app.security-audit-destination.s3.enabled=true","app.security-audit-destination.s3.region=ap-northeast-2","app.security-audit-destination.s3.bucket=test-audit-bucket","app.security-audit-destination.s3.prefix=events","app.security-audit-destination.s3.storage-account-id=123456789012","app.security-audit-destination.s3.source-account-id=210987654321","app.security-audit-destination.s3.retention-days=30","app.security-audit-destination.s3.independence-attested=true").run(c->assertInstanceOf(S3ImmutableAuditDestination.class,c.getBean(ImmutableAuditDestination.class)));
 }
}
