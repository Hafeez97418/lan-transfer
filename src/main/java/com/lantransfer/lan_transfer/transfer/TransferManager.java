package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class TransferManager {
    private final ConcurrentMap<String, State> transfers = new ConcurrentHashMap<>();
    private final SimpMessagingTemplate messaging;
    private final DiscoveryConfig config;

    public TransferManager(SimpMessagingTemplate messaging, DiscoveryConfig config) { this.messaging = messaging; this.config = config; }

    public String create(TransferDirection direction, String filename, long size) {
        String id = UUID.randomUUID().toString();
        State state = new State(id, direction, filename, size);
        transfers.put(id, state);
        publish("TRANSFER_CREATED", state);
        return id;
    }

    public void started(String id) { update(id, state -> { state.status = TransferStatus.IN_PROGRESS; state.startedAt = System.currentTimeMillis(); }); }
    public void progress(String id, long bytes) {
        State state = transfers.get(id);
        if (state == null) return;
        synchronized (state) {
            if (state.status != TransferStatus.IN_PROGRESS) return;
            state.transferredBytes = bytes;
            long now = System.currentTimeMillis();
            if (bytes == state.totalBytes || now - state.lastProgressEvent >= config.getTransfer().getProgressUpdateInterval()) {
                state.lastProgressEvent = now;
                publish("TRANSFER_PROGRESS", state);
            }
        }
    }
    public void completed(String id, String checksum) { update(id, state -> { state.transferredBytes = state.totalBytes; state.checksum = checksum; state.status = TransferStatus.COMPLETED; state.completedAt = System.currentTimeMillis(); }); }
    public void failed(String id, String message) { update(id, state -> { if (state.status != TransferStatus.CANCELLED) { state.status = TransferStatus.FAILED; state.error = message; state.completedAt = System.currentTimeMillis(); } }); }
    public boolean cancel(String id) {
        State state = transfers.get(id);
        if (state == null) return false;
        synchronized (state) {
            if (state.status == TransferStatus.COMPLETED || state.status == TransferStatus.FAILED) return false;
            state.status = TransferStatus.CANCELLED;
            state.completedAt = System.currentTimeMillis();
            publish("TRANSFER_CANCELLED", state);
            return true;
        }
    }
    public boolean isCancelled(String id) { State state = transfers.get(id); return state != null && state.status == TransferStatus.CANCELLED; }
    public Optional<TransferResult> find(String id) { return Optional.ofNullable(transfers.get(id)).map(this::snapshot); }
    public List<TransferResult> all() { return transfers.values().stream().map(this::snapshot).sorted(Comparator.comparing(TransferResult::startedAt).reversed()).toList(); }

    private void update(String id, java.util.function.Consumer<State> mutator) {
        State state = transfers.get(id);
        if (state == null) return;
        synchronized (state) {
            if (state.status == TransferStatus.CANCELLED) return;
            mutator.accept(state);
            String event = state.status == TransferStatus.COMPLETED ? "TRANSFER_COMPLETED" : state.status == TransferStatus.FAILED ? "TRANSFER_FAILED" : state.status == TransferStatus.IN_PROGRESS && state.transferredBytes == 0 ? "TRANSFER_STARTED" : "TRANSFER_PROGRESS";
            publish(event, state);
        }
    }
    private TransferResult snapshot(State s) { synchronized (s) { return new TransferResult(s.id, s.filename, s.totalBytes, s.checksum, s.direction, s.status, s.transferredBytes, s.startedAt, s.completedAt, s.error); } }
    private void publish(String type, State s) { int percent = s.totalBytes == 0 ? (s.status == TransferStatus.COMPLETED ? 100 : 0) : (int) Math.min(100, s.transferredBytes * 100 / s.totalBytes); messaging.convertAndSend("/topic/transfers", new TransferProgressEvent(type, s.id, s.filename, s.direction, s.status, s.totalBytes, s.transferredBytes, percent, s.error)); }
    private static final class State { final String id; final TransferDirection direction; final String filename; final long totalBytes; long transferredBytes; long startedAt; long lastProgressEvent; Long completedAt; String checksum; String error; TransferStatus status = TransferStatus.PENDING; State(String id, TransferDirection d, String f, long size) { this.id=id; direction=d; filename=f; totalBytes=size; } }
}
