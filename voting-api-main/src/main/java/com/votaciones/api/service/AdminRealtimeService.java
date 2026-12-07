package com.votaciones.api.service;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class AdminRealtimeService {

    // Mapa de correo de admin -> lista de conexiones SSE activas (soporta multiples
    // pestanas o recargas)
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> connections = new ConcurrentHashMap<>();

    // Pulso periodico cada 10s para mantener viva la conexion SSE y detectar
    // pestanas cerradas rapido
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor();

    public AdminRealtimeService() {
        heartbeatScheduler.scheduleAtFixedRate(this::sendHeartbeat, 10, 10, TimeUnit.SECONDS);
    }

    public SseEmitter connect(String email) {
        String key = normalize(email);
        SseEmitter emitter = new SseEmitter(0L);

        connections.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> removeEmitter(key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        // Notifica de inmediato la lista actualizada de admins conectados a todos
        broadcastPresence();

        return emitter;
    }

    public void disconnectAllForAdmin(String email) {
        String key = normalize(email);
        CopyOnWriteArrayList<SseEmitter> list = connections.remove(key);
        if (list != null) {
            for (SseEmitter emitter : list) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                }
            }
            broadcastPresence();
        }
    }

    public List<String> getOnlineAdmins() {
        List<String> online = new ArrayList<>();
        connections.forEach((email, list) -> {
            if (list != null && !list.isEmpty()) {
                online.add(email);
            }
        });
        online.sort(String::compareTo);
        return online;
    }

    public boolean hasOtherAdminOnline(String requesterEmail) {
        String requester = normalize(requesterEmail);
        return getOnlineAdmins().stream().anyMatch(email -> !email.equals(requester));
    }

    public void sendToOtherAdmins(String excludeEmail, String eventName, Object payload) {
        String excluded = normalize(excludeEmail);
        connections.forEach((email, list) -> {
            if (!email.equals(excluded)) {
                sendToList(email, list, eventName, payload);
            }
        });
    }

    public void broadcastToAllAdmins(String eventName, Object payload) {
        connections.forEach((email, list) -> sendToList(email, list, eventName, payload));
    }

    public void broadcastPresence() {
        Map<String, Object> payload = Map.of("onlineAdmins", getOnlineAdmins());
        broadcastToAllAdmins("presence", payload);
    }

    private void sendHeartbeat() {
        boolean removedAny = false;
        for (Map.Entry<String, CopyOnWriteArrayList<SseEmitter>> entry : connections.entrySet()) {
            String email = entry.getKey();
            CopyOnWriteArrayList<SseEmitter> list = entry.getValue();
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().name("ping").data("ok"));
                } catch (Exception ex) {
                    list.remove(emitter);
                    removedAny = true;
                }
            }
            if (list.isEmpty()) {
                connections.remove(email, list);
            }
        }
        if (removedAny) {
            broadcastPresence();
        }
    }

    private void sendToList(String email, CopyOnWriteArrayList<SseEmitter> list, String eventName, Object payload) {
        boolean removedAny = false;
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(payload));
            } catch (Exception ex) {
                list.remove(emitter);
                removedAny = true;
            }
        }
        if (list.isEmpty()) {
            connections.remove(email, list);
        }
        if (removedAny && !"presence".equals(eventName)) {
            broadcastPresence();
        }
    }

    private void removeEmitter(String key, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = connections.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                connections.remove(key, list);
            }
            broadcastPresence();
        }
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    @PreDestroy
    public void shutdown() {
        heartbeatScheduler.shutdownNow();
    }
}