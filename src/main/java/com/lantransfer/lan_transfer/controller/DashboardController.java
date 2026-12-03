package com.lantransfer.lan_transfer.controller;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.discovery.PeerRegistry;
import com.lantransfer.lan_transfer.transfer.TcpFileServer;
import com.lantransfer.lan_transfer.transfer.TransferManager;
import com.lantransfer.lan_transfer.transfer.TransferStatus;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.ui.Model;

@Controller
public class DashboardController {
  private final DiscoveryConfig config;
  private final TcpFileServer tcpServer;
  private final PeerRegistry peers;
  private final TransferManager transfers;

  public DashboardController(DiscoveryConfig config, TcpFileServer tcpServer, PeerRegistry peers,
      TransferManager transfers) {
    this.config = config;
    this.tcpServer = tcpServer;
    this.peers = peers;
    this.transfers = transfers;
  }

  @GetMapping({ "/", "/dashboard" })
  public String dashboard() {
    return "dashboard";
  }

  @GetMapping("/downloads")
  public String downloads(Model model) {
    Path directory = downloadDirectory();
    List<DownloadFile> files;
    try (var stream = Files.isDirectory(directory) ? Files.list(directory) : java.util.stream.Stream.<Path>empty()) {
      files = stream.filter(Files::isRegularFile)
          .map(path -> new DownloadFile(path.getFileName().toString(), size(path), modified(path)))
          .sorted(Comparator.comparing(DownloadFile::modified).reversed()).toList();
    } catch (Exception ignored) {
      files = List.of();
    }
    model.addAttribute("files", files);
    return "downloads";
  }

  @GetMapping("/downloads/{filename:.+}")
  @ResponseBody
  public ResponseEntity<Resource> download(@PathVariable String filename) {
    Path root = downloadDirectory();
    Path file = root.resolve(filename).normalize();
    if (!file.getParent().equals(root) || !Files.isRegularFile(file))
      return ResponseEntity.notFound().build();
    return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).header(HttpHeaders.CONTENT_DISPOSITION,
        ContentDisposition.attachment().filename(file.getFileName().toString()).build().toString())
        .body(new FileSystemResource(file));
  }

  @GetMapping("/api/dashboard/status")
  @ResponseBody
  public Map<String, Object> status() {
    String hostname = "unknown";
    String address = "unavailable";
    try {
      InetAddress local = InetAddress.getLocalHost();
      hostname = local.getHostName();
      address = local.getHostAddress();
    } catch (Exception ignored) {
    }
    long active = transfers.all().stream()
        .filter(t -> t.status() == TransferStatus.PENDING || t.status() == TransferStatus.IN_PROGRESS).count();
    long completed = transfers.all().stream().filter(t -> t.status() == TransferStatus.COMPLETED).count();
    long failed = transfers.all().stream().filter(t -> t.status() == TransferStatus.FAILED).count();
    return Map.of("hostname", hostname, "ipAddress", address, "tcpPort", tcpServer.getBoundPort(), "udpPort",
        config.getDiscovery().getUdpPort(), "peerCount", peers.getPeers().size(), "activeTransfers", active,
        "completedTransfers", completed, "failedTransfers", failed, "maxConcurrentTransfers",
        config.getTransfer().getMaxConcurrentTransfers(), "version", config.getProtocol().getVersion());
  }

  private Path downloadDirectory() {
    return Path.of(config.getTransfer().getDownloadDirectory()).toAbsolutePath().normalize();
  }

  private long size(Path path) {
    try {
      return Files.size(path);
    } catch (Exception ignored) {
      return 0;
    }
  }

  private long modified(Path path) {
    try {
      return Files.getLastModifiedTime(path).toMillis();
    } catch (Exception ignored) {
      return 0;
    }
  }

  public record DownloadFile(String name, long size, long modified) {
  }
}
