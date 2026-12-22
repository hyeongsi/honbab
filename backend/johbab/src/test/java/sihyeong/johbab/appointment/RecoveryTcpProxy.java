package sihyeong.johbab.appointment;

import java.io.IOException;
import java.net.*;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Test-only local proxy: changing target or partitioning closes existing DB connections. */
final class RecoveryTcpProxy implements AutoCloseable {
 private final ServerSocket listener;
 private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
 private volatile int targetPort; private volatile boolean partitioned; private volatile boolean closed;
 RecoveryTcpProxy(int targetPort)throws IOException{
  this.targetPort=targetPort;listener=new ServerSocket(0,32,InetAddress.getByName("127.0.0.1"));
  var accept=new Thread(this::accept,"offer-recovery-proxy");accept.setDaemon(true);accept.start();
 }
 int port(){return listener.getLocalPort();}
 synchronized void partition(){partitioned=true;disconnect();}
 synchronized void restore(){partitioned=false;}
 synchronized void switchTarget(int port){partitioned=true;disconnect();targetPort=port;partitioned=false;}
 private void disconnect(){for(var socket:sockets)try{socket.close();}catch(IOException ignored){}sockets.clear();}
 private void accept(){while(!closed){try{Socket client=listener.accept();synchronized(this){if(partitioned || closed){client.close();continue;}sockets.add(client);int port=targetPort;var thread=new Thread(()->connect(client,port),"offer-proxy-connection");thread.setDaemon(true);thread.start();}}catch(IOException e){if(!closed)throw new IllegalStateException(e);}}}
 private void connect(Socket client,int port){Socket upstream=null;try{
  upstream=new Socket();synchronized(this){if(partitioned || closed)throw new IOException("partitioned");sockets.add(upstream);}upstream.connect(new InetSocketAddress("127.0.0.1",port),2000);
  final Socket target=upstream;var reverse=new Thread(()->copy(target,client),"offer-proxy-reverse");reverse.setDaemon(true);reverse.start();copy(client,target);
 }catch(IOException ignored){}finally{closeSocket(client);if(upstream!=null)closeSocket(upstream);}}
 private void copy(Socket from,Socket to){try{from.getInputStream().transferTo(to.getOutputStream());}catch(IOException ignored){}finally{closeSocket(from);closeSocket(to);}}
 private void closeSocket(Socket socket){sockets.remove(socket);try{socket.close();}catch(IOException ignored){}}
 @Override public synchronized void close()throws IOException{closed=true;disconnect();listener.close();}
}
