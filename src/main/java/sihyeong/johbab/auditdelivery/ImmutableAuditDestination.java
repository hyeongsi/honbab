package sihyeong.johbab.auditdelivery;
/** Adapter MUST verify independent append-only retention and match the event contents before returning VERIFIED. */
public interface ImmutableAuditDestination {
 record Envelope(String eventId,String category,String payload,String createdAt) {}
 enum Observation { VERIFIED, UNKNOWN }
 record Inspection(Observation observation,String reference,java.time.Instant retainUntil) {
  public static Inspection unknown(){return new Inspection(Observation.UNKNOWN,null,null);}
 }
 /** False unless the destination and retention controls have been independently configured and verified. */
 boolean ready();
 /** Must use eventId as an atomic create-only key, never overwrite. Any ambiguous failure must throw. */
 void submit(Envelope event) throws Exception;
 /** Read-only verification of exact event and immutable retention; missing, in-flight, or unverifiable means UNKNOWN. */
 Inspection inspect(Envelope event) throws Exception;
 /** Only use if it is certain no remote write was attempted. */
 class NotSubmitted extends Exception { public NotSubmitted(){super("not submitted");} }
}
