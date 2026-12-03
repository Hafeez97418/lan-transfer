package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class TcpFileServer {
    private static final Logger log=LoggerFactory.getLogger(TcpFileServer.class);
    private final DiscoveryConfig config; private final FileReceiver receiver; private final ExecutorService executor; private final ExecutorService acceptExecutor; private final AtomicBoolean running=new AtomicBoolean(); private volatile ServerSocket serverSocket; private volatile int boundPort=-1;
    public TcpFileServer(DiscoveryConfig config, FileReceiver receiver, @Qualifier("transferExecutor") ExecutorService executor, @Qualifier("tcpAcceptExecutor") ExecutorService acceptExecutor) { this.config=config; this.receiver=receiver; this.executor=executor; this.acceptExecutor=acceptExecutor; }
    @PostConstruct public void start() { for(int port=config.getTransfer().getTcpPort();port<=config.getTransfer().getFallbackPortEnd();port++) { if(port!=config.getTransfer().getTcpPort() && port<config.getTransfer().getFallbackPortStart()) continue; try { serverSocket=new ServerSocket(port); boundPort=port; running.set(true); acceptExecutor.submit(this::acceptLoop); log.info("TCP file server listening on {}",port); return; } catch(Exception ignored) { } } log.warn("TCP file server could not bind configured port range"); }
    public int getBoundPort() { return boundPort; }
    private void acceptLoop() { while(running.get()) try { Socket socket=serverSocket.accept(); try { executor.submit(() -> handle(socket)); } catch(RejectedExecutionException e) { socket.close(); log.warn("Rejecting transfer connection because executor is saturated"); } } catch(Exception e) { if(running.get()) log.warn("TCP accept failed: {}",e.getMessage()); } }
    private void handle(Socket socket) { try(socket; DataInputStream input=new DataInputStream(new BufferedInputStream(socket.getInputStream()))) { socket.setSoTimeout(config.getTransfer().getSocketReadTimeout()); receiver.receive(input); } catch(Exception e) { log.debug("Incoming transfer failed: {}",e.getMessage()); } }
    @PreDestroy public void stop() { running.set(false); try { if(serverSocket!=null) serverSocket.close(); } catch(Exception ignored) { } }
}
