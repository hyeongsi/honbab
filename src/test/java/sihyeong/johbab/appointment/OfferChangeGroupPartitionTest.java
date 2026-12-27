package sihyeong.johbab.appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Destructive network injection is confined to the separately labelled disposable group. */
@EnabledIfEnvironmentVariable(named="HONBAB_OFFER_GROUP_TEST", matches="1")
class OfferChangeGroupPartitionTest {
 private static final String A="codex-offer-group-a", B="codex-offer-group-b", C="codex-offer-group-c", NET="codex-offer-group-isolated", SIDE="codex-offer-group-netem";
 private static String docker(String... a)throws Exception{return OfferChangeGroupElectionTest.docker(a);}
 private static String query(String n,String sql)throws SQLException {try(var c=OfferChangeGroupElectionTest.db(n);var s=c.createStatement();var r=s.executeQuery(sql)){return r.next()?r.getString(1):null;}}
 private static void execute(String n,String sql)throws SQLException {try(var c=OfferChangeGroupElectionTest.db(n);var s=c.createStatement()){s.execute(sql);}}
 private static String ip(String n)throws Exception{return docker("inspect","-f","{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}",n);}
 private static void waitFor(java.util.concurrent.Callable<Boolean> condition,String message)throws Exception {for(int i=0;i<90;i++){try{if(condition.call())return;}catch(SQLException ignored){}Thread.sleep(1000);}fail(message);}
 @Test void asymmetricPartitionFencesOldPrimaryAndItRejoinsAsSecondary()throws Exception {
  OfferChangeGroupElectionTest.verifyGroup();
  assertEquals("offer_group_isolated",docker("inspect","-f","{{.Config.Labels.honbab_test}}",SIDE));
  assertEquals("container:"+docker("inspect","-f","{{.Id}}",A),docker("inspect","-f","{{.HostConfig.NetworkMode}}",SIDE));
  assertEquals(A,OfferChangeGroupElectionTest.primary(A));
  execute(A,"SET GLOBAL group_replication_unreachable_majority_timeout=8");
  execute(A,"CREATE TABLE IF NOT EXISTS quorum_probe (id INT PRIMARY KEY) ENGINE=InnoDB");
  try {
   // Drop only traffic sent by A to B and C; the reverse direction is not filtered.
   docker("exec",SIDE,"tc","qdisc","add","dev","eth0","root","handle","1:","prio");
   for(String peer:new String[]{B,C})docker("exec",SIDE,"tc","filter","add","dev","eth0","protocol","ip","parent","1:","prio","1","u32","match","ip","dst",ip(peer)+"/32","action","drop");
   waitFor(()->{String p=OfferChangeGroupElectionTest.primary(B);return p!=null && !A.equals(p) && p.equals(OfferChangeGroupElectionTest.primary(C));},"majority did not elect a primary");
   String elected=OfferChangeGroupElectionTest.primary(B);
   waitFor(()->"1".equals(query(A,"SELECT @@global.super_read_only")),"old primary was not fenced");
   assertThrows(SQLException.class,()->execute(A,"INSERT INTO quorum_probe VALUES (1001)"));
   execute(elected,"INSERT INTO quorum_probe VALUES (1002)");
   assertEquals("1",query(elected,"SELECT COUNT(*) FROM quorum_probe WHERE id=1002"));
  } finally {try{docker("exec",SIDE,"tc","qdisc","del","dev","eth0","root");}catch(Exception ignored){}}
  // An expelled member is not trusted as a primary; join it to the elected group explicitly.
  waitFor(()->{execute(A,"STOP GROUP_REPLICATION");return true;},"old primary did not finish leaving");
  waitFor(()->{execute(A,"START GROUP_REPLICATION");return true;},"old primary did not start rejoining");
  waitFor(()->"ONLINE".equals(query(A,"SELECT MEMBER_STATE FROM performance_schema.replication_group_members WHERE MEMBER_ID=@@server_uuid")),"old primary did not rejoin");
  assertEquals("SECONDARY",query(A,"SELECT MEMBER_ROLE FROM performance_schema.replication_group_members WHERE MEMBER_ID=@@server_uuid"));
  assertEquals("1",query(A,"SELECT @@global.super_read_only"));
  assertEquals("1",query(A,"SELECT COUNT(*) FROM quorum_probe WHERE id=1002"));
  assertEquals("0",query(A,"SELECT COUNT(*) FROM quorum_probe WHERE id=1001"));
  assertThrows(SQLException.class,()->execute(A,"INSERT INTO quorum_probe VALUES (1003)"));
 }
}
