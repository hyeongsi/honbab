package sihyeong.johbab.chat.realtime;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import sihyeong.johbab.chat.application.ChatService;
@Component
@ConditionalOnProperty(name="app.chat.websocket.enabled",havingValue="true")
public class ChatSocketHandler extends TextWebSocketHandler {
    private static final class Connection {
        final long member,appointment;
        final Instant expiresAt;
        final WebSocketSession session;
        long lastNotified;
        Connection(long member,long appointment,Instant expiresAt,WebSocketSession session,long lastNotified){this.member=member;this.appointment=appointment;this.expiresAt=expiresAt;this.session=session;this.lastNotified=lastNotified;}
    }
    private static final Logger log=LoggerFactory.getLogger(ChatSocketHandler.class);
    private final ChatService chat;
    private final ConcurrentHashMap<String,Connection> connections=new ConcurrentHashMap<>();
    public ChatSocketHandler(ChatService chat){this.chat=chat;}
    @Override public void afterConnectionEstablished(WebSocketSession raw) throws Exception {
        try {
            if(!(raw.getPrincipal() instanceof JwtAuthenticationToken auth) || !auth.isAuthenticated() || auth.getToken().getExpiresAt()==null || !auth.getToken().getExpiresAt().isAfter(Instant.now()) || raw.getUri()==null || raw.getUri().getRawQuery()!=null) throw new IllegalArgumentException();
            long member=Long.parseLong(auth.getName());var path=raw.getUri().getPath();int slash=path.lastIndexOf('/');long appointment=Long.parseLong(path.substring(slash+1));
            if(member<=0 || appointment<=0) throw new IllegalArgumentException();
            var session=new ConcurrentWebSocketSessionDecorator(raw,1000,4096);
            var expires=auth.getToken().getExpiresAt();
            long latest=chat.initializeSocket(member,appointment,()->sendHint(session,expires));
            connections.put(raw.getId(),new Connection(member,appointment,expires,session,latest));
        } catch(RuntimeException ex) {raw.close(CloseStatus.POLICY_VIOLATION);}
    }
    @Override protected void handleTextMessage(WebSocketSession session,TextMessage message) throws Exception {session.close(CloseStatus.POLICY_VIOLATION);}
    @Override public void afterConnectionClosed(WebSocketSession session,CloseStatus status){connections.remove(session.getId());}
    @Override public void handleTransportError(WebSocketSession session,Throwable error) throws Exception {connections.remove(session.getId());if(session.isOpen())session.close(CloseStatus.SERVER_ERROR);}
    @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
    public void afterMessage(ChatService.ChatMessageStored event){
        for(var connection:connections.values()) if(connection.appointment==event.appointmentId()) deliver(connection,event.messageId());
    }
    @Scheduled(fixedDelayString="${app.chat.websocket.poll-ms:2000}")
    public void poll(){
        var latestByAppointment=new HashMap<Long,Long>();
        for(var connection:connections.values()){
            if(!connection.expiresAt.isAfter(Instant.now())){close(connection);continue;}
            try {
                long latest=latestByAppointment.computeIfAbsent(connection.appointment,chat::latestMessageId);
                deliver(connection,latest);
            } catch(RuntimeException ex){log.warn("채팅 동기화 조회 실패; 다음 주기에 재시도합니다");}
        }
    }
    private void deliver(Connection connection,long messageId){
        synchronized(connection){
            if(messageId<=connection.lastNotified)return;
            if(!connection.expiresAt.isAfter(Instant.now())){close(connection);return;}
            try {
                boolean delivered=chat.notifyIfReadable(connection.member,connection.appointment,messageId,()->sendHint(connection.session,connection.expiresAt));
                if(delivered) connection.lastNotified=messageId; else close(connection);
            } catch(RuntimeException ex){log.debug("채팅 실시간 연결 정리");close(connection);}
        }
    }
    private static void sendHint(WebSocketSession session,Instant expires){
        if(!expires.isAfter(Instant.now()))throw new IllegalStateException("expired");
        try{session.sendMessage(new TextMessage("{\"type\":\"messages_changed\"}"));}catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    private void close(Connection connection){
        connections.remove(connection.session.getId(),connection);
        try{if(connection.session.isOpen())connection.session.close(CloseStatus.POLICY_VIOLATION);}catch(IOException ignored){}
    }
}
