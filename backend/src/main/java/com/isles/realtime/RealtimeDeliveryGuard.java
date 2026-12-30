package com.isles.realtime;

import com.isles.apps.service.VoiceRoomPresence;
import com.isles.auth.mapper.SessionAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** 订阅存活时间可能超过在房或账号权限。按接收连接校验，不能把发送者当作接收者。 */
@Component
@RequiredArgsConstructor
public class RealtimeDeliveryGuard implements ChannelInterceptor {
    private static final Pattern VOICE = Pattern.compile("^/topic/voice/([^/]+)/(signal|state)$");
    private final SessionAccountMapper accounts;
    private final VoiceRoomPresence presence;
    private final Map<String, String> recipients = new ConcurrentHashMap<>();

    @EventListener
    public void connected(SessionConnectedEvent event) {
        String session = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (session != null && event.getUser() instanceof StompPrincipal principal) {
            recipients.put(session, principal.userId());
        }
    }

    @EventListener
    public void disconnected(SessionDisconnectEvent event) {
        recipients.remove(event.getSessionId());
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var headers = message.getHeaders();
        if (SimpMessageHeaderAccessor.getMessageType(headers) != SimpMessageType.MESSAGE) return message;
        String dest = SimpMessageHeaderAccessor.getDestination(headers);
        if (dest == null) return message;
        String session = SimpMessageHeaderAccessor.getSessionId(headers);
        String recipient = session == null ? null : recipients.get(session);
        if (recipient == null) return null;

        var voice = VOICE.matcher(dest);
        if (!voice.matches()) return accounts.isActive(recipient) ? message : null;
        String room = voice.group(1);
        boolean allowed = accounts.canReceiveVoice(recipient, room,
                presence.isPresent(room, recipient), "state".equals(voice.group(2)));
        return allowed ? message : null;
    }
}
