package sihyeong.johbab.chat.realtime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
@Configuration
@EnableWebSocket
@org.springframework.scheduling.annotation.EnableScheduling
@ConditionalOnProperty(name="app.chat.websocket.enabled",havingValue="true")
public class ChatWebSocketConfiguration implements WebSocketConfigurer {
    private final ChatSocketHandler handler;
    public ChatWebSocketConfiguration(ChatSocketHandler handler){this.handler=handler;}
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry){
        registry.addHandler(handler,"/ws/chat/{appointmentId}");
    }
}
