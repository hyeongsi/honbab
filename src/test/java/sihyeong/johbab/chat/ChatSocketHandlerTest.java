package sihyeong.johbab.chat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.chat.realtime.ChatSocketHandler;
class ChatSocketHandlerTest {
    private JwtAuthenticationToken principal(Instant expires){var jwt=Jwt.withTokenValue("test").header("alg","none").subject("1").issuedAt(expires.minusSeconds(3600)).expiresAt(expires).build();return new JwtAuthenticationToken(jwt,List.of(),"1");}
    private WebSocketSession session(String uri,Instant expires){
        var session=mock(WebSocketSession.class);when(session.getId()).thenReturn("socket-1");when(session.getUri()).thenReturn(URI.create(uri));when(session.getPrincipal()).thenReturn(principal(expires));when(session.isOpen()).thenReturn(true);return session;
    }
    @Test void expiredJwtAndQueryParameterAreRejected() throws Exception {
        var chat=mock(ChatService.class);var handler=new ChatSocketHandler(chat);
        var expired=session("ws://localhost/ws/chat/5",Instant.now().minusSeconds(1));handler.afterConnectionEstablished(expired);verify(expired).close(CloseStatus.POLICY_VIOLATION);
        var query=session("ws://localhost/ws/chat/5?token=value",Instant.now().plusSeconds(30));handler.afterConnectionEstablished(query);verify(query).close(CloseStatus.POLICY_VIOLATION);
        verifyNoInteractions(chat);
    }
    @Test void revokedReadAccessClosesWithoutSending() throws Exception {
        var chat=mock(ChatService.class);var handler=new ChatSocketHandler(chat);var socket=session("ws://localhost/ws/chat/5",Instant.now().plusSeconds(30));
        handler.afterConnectionEstablished(socket);verify(chat).initializeSocket(eq(1L),eq(5L),any(Runnable.class));
        when(chat.notifyIfReadable(eq(1L),eq(5L),eq(9L),any(Runnable.class))).thenReturn(false);
        handler.afterMessage(new ChatService.ChatMessageStored(5,9));
        verify(socket,never()).sendMessage(any());verify(socket).close(CloseStatus.POLICY_VIOLATION);
    }
    @Test void outOfOrderEventsDoNotSendDuplicateOlderSignals() throws Exception {
        var chat=mock(ChatService.class);var handler=new ChatSocketHandler(chat);var socket=session("ws://localhost/ws/chat/5",Instant.now().plusSeconds(30));
        handler.afterConnectionEstablished(socket);
        when(chat.notifyIfReadable(eq(1L),eq(5L),eq(11L),any(Runnable.class))).thenReturn(true);
        handler.afterMessage(new ChatService.ChatMessageStored(5,11));handler.afterMessage(new ChatService.ChatMessageStored(5,10));handler.afterMessage(new ChatService.ChatMessageStored(5,11));
        verify(chat,times(1)).notifyIfReadable(eq(1L),eq(5L),eq(11L),any(Runnable.class));
        verify(chat,never()).notifyIfReadable(eq(1L),eq(5L),eq(10L),any(Runnable.class));
    }
    @Test void databasePollingFailureRetriesOnNextCycle() throws Exception {
        var chat=mock(ChatService.class);var handler=new ChatSocketHandler(chat);var socket=session("ws://localhost/ws/chat/5",Instant.now().plusSeconds(30));
        handler.afterConnectionEstablished(socket);
        when(chat.latestMessageId(5)).thenThrow(new IllegalStateException()).thenReturn(9L);
        when(chat.notifyIfReadable(eq(1L),eq(5L),eq(9L),any(Runnable.class))).thenReturn(true);
        handler.poll();handler.poll();
        verify(chat,times(2)).latestMessageId(5);verify(chat).notifyIfReadable(eq(1L),eq(5L),eq(9L),any(Runnable.class));verify(socket,never()).close(any());
    }
}
