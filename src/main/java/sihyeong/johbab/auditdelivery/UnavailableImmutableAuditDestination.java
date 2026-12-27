package sihyeong.johbab.auditdelivery;
public class UnavailableImmutableAuditDestination implements ImmutableAuditDestination {
 public boolean ready(){return false;}
 public void submit(Envelope event) throws NotSubmitted {throw new NotSubmitted();}
 public Inspection inspect(Envelope event){return Inspection.unknown();}
}
