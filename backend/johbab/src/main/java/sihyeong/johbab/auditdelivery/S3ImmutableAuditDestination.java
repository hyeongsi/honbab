package sihyeong.johbab.auditdelivery;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
/** Opt-in candidate: exact version and COMPLIANCE retention must be verified before acknowledgement. */
public final class S3ImmutableAuditDestination implements ImmutableAuditDestination {
 private final S3Client s3; private final String bucket,prefix,owner; private final long days; private final Clock clock;
 public S3ImmutableAuditDestination(S3Client s3,String bucket,String prefix,String owner,String sourceAccount,long days,boolean separationAttested,Clock clock){
  if(s3==null || bucket==null || !bucket.matches("[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]") || prefix==null || !prefix.matches("[A-Za-z0-9_/-]{1,200}") || prefix.contains("//") || !owner.matches("[0-9]{12}") || !sourceAccount.matches("[0-9]{12}") || owner.equals(sourceAccount) || days<1 || days>36500 || !separationAttested) throw new IllegalArgumentException("Explicit independent storage configuration is required");
  this.s3=s3;this.bucket=bucket;this.prefix=prefix.endsWith("/")?prefix:prefix+"/";this.owner=owner;this.days=days;this.clock=clock;
 }
 @Override public boolean ready(){
  try{var lock=s3.getObjectLockConfiguration(GetObjectLockConfigurationRequest.builder().bucket(bucket).expectedBucketOwner(owner).build());var version=s3.getBucketVersioning(GetBucketVersioningRequest.builder().bucket(bucket).expectedBucketOwner(owner).build());
   return lock.objectLockConfiguration()!=null && "Enabled".equals(lock.objectLockConfiguration().objectLockEnabledAsString()) && "Enabled".equals(version.statusAsString());
  }catch(RuntimeException e){return false;}
 }
 private String key(Envelope event){try{if(!UUID.fromString(event.eventId()).toString().equals(event.eventId()))throw new IllegalArgumentException();}catch(RuntimeException e){throw new IllegalArgumentException("Invalid event identifier");}return prefix+event.eventId()+".txt";}
 private byte[] bytes(Envelope e){StringBuilder out=new StringBuilder("audit-v1|");for(String v:new String[]{e.eventId(),e.category(),e.createdAt(),e.payload()}){if(v==null)throw new IllegalArgumentException("Missing field");out.append(v.length()).append(':').append(v);}byte[] data=out.toString().getBytes(StandardCharsets.UTF_8);if(data.length>8192)throw new IllegalArgumentException("Oversized event");return data;}
 @Override public void submit(Envelope event){
  var retention=clock.instant().plus(Duration.ofDays(days)).plusSeconds(300);
  var request=PutObjectRequest.builder().bucket(bucket).key(key(event)).expectedBucketOwner(owner).ifNoneMatch("*").objectLockMode(ObjectLockMode.COMPLIANCE).objectLockRetainUntilDate(retention).contentType("text/plain; charset=utf-8").build();
  s3.putObject(request,RequestBody.fromBytes(bytes(event)));
 }
 @Override public Inspection inspect(Envelope event){
  var key=key(event);var head=s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).expectedBucketOwner(owner).build());
  if(head.versionId()==null || head.versionId().isBlank() || head.versionId().equals("null") || head.lastModified()==null || head.objectLockRetainUntilDate()==null || !"COMPLIANCE".equals(head.objectLockModeAsString()) || head.contentLength()==null || head.contentLength()>8192 || head.contentLength()<0 || head.objectLockRetainUntilDate().isBefore(head.lastModified().plus(Duration.ofDays(days))) || !head.objectLockRetainUntilDate().isAfter(clock.instant())) return Inspection.unknown();
  var result=s3.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).versionId(head.versionId()).expectedBucketOwner(owner).build());
  if(!head.versionId().equals(result.response().versionId()) || !Arrays.equals(bytes(event),result.asByteArray())) return Inspection.unknown();
  var version=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(head.versionId().getBytes(StandardCharsets.UTF_8));
  var reference="s3:"+owner+":"+bucket+":"+key+":"+version;
  if(reference.length()>2048) return Inspection.unknown();
  return new Inspection(Observation.VERIFIED,reference,head.objectLockRetainUntilDate());
 }
 @Configuration @ConditionalOnProperty(name="app.security-audit-destination.s3.enabled",havingValue="true")
 public static class S3Configuration {
  @Bean(destroyMethod="close") S3Client auditS3Client(@Value("${app.security-audit-destination.s3.region}") String region){
   if(!region.matches("[a-z]{2}(-gov)?-[a-z]+-[0-9]+") || region.startsWith("cn-"))throw new IllegalArgumentException("Unsupported S3 region");
   return S3Client.builder().region(Region.of(region)).endpointOverride(java.net.URI.create("https://s3."+region+".amazonaws.com")).overrideConfiguration(c->c.apiCallTimeout(Duration.ofSeconds(30)).apiCallAttemptTimeout(Duration.ofSeconds(10))).build();
  }
  @Bean ImmutableAuditDestination s3AuditDestination(S3Client auditS3Client,@Value("${app.security-audit-destination.s3.bucket}") String bucket,@Value("${app.security-audit-destination.s3.prefix}") String prefix,@Value("${app.security-audit-destination.s3.storage-account-id}") String owner,@Value("${app.security-audit-destination.s3.source-account-id}") String source,@Value("${app.security-audit-destination.s3.retention-days}") long days,@Value("${app.security-audit-destination.s3.independence-attested:false}") boolean attested){return new S3ImmutableAuditDestination(auditS3Client,bucket,prefix,owner,source,days,attested,Clock.systemUTC());}
 }
}
