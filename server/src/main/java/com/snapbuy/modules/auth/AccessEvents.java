package com.snapbuy.modules.auth;

import com.snapbuy.core.secure.utils.SecureUtil;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 连接只接收失效信号。角色、菜单、会话状态始终由鉴权后的上下文接口读取。 */
@Component
public class AccessEvents {
    private record Client(String userId, List<String> roles, boolean admin) {}
    private record Change(Predicate<Client> affected) {}
    private final Map<SseEmitter, Client> clients = new ConcurrentHashMap<>();
    private final ApplicationEventPublisher publisher;
    private volatile String revision = UUID.randomUUID().toString();

    public AccessEvents(ApplicationEventPublisher publisher) { this.publisher = publisher; }

    public String revision() { return revision; }

    public SseEmitter subscribe() {
        var user = SecureUtil.getUser();
        var stream = new SseEmitter(300_000L);
        stream.onCompletion(() -> clients.remove(stream));
        stream.onError(error -> clients.remove(stream));
        stream.onTimeout(stream::complete);
        clients.put(stream, new Client(user.userId(), user.access().roles(), user.access().adminAccess()));
        // 先订阅再回传修订号，覆盖登录响应与连接建立之间的变更。
        send(stream, "ready " + revision);
        return stream;
    }

    public void userChanged(String id) {
        publisher.publishEvent(new Change(c -> c.userId.equals(id)));
    }

    public void roleChanged(String code, boolean reactivated) {
        // 停用期间登录的账号没有该角色编码；重新启用时需覆盖这部分连接。
        publisher.publishEvent(new Change(c -> reactivated || c.roles.contains(code)));
    }

    public void menuChanged(int side) {
        publisher.publishEvent(new Change(c -> side == 1 || c.admin));
    }

    @TransactionalEventListener
    void afterCommit(Change change) {
        revision = UUID.randomUUID().toString();
        clients.forEach((stream, client) -> {
            if (change.affected.test(client)) send(stream, "changed");
        });
    }

    @Scheduled(fixedDelay = 15000)
    void heartbeat() {
        clients.keySet().forEach(stream -> send(stream, "ping"));
    }

    private void send(SseEmitter stream, String signal) {
        try {
            stream.send(SseEmitter.event().data(signal));
        } catch (IOException | IllegalStateException closed) {
            clients.remove(stream);
        }
    }
}
