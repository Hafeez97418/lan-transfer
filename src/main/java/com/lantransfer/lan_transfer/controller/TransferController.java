package com.lantransfer.lan_transfer.controller;

import com.lantransfer.lan_transfer.transfer.TransferResult;
import com.lantransfer.lan_transfer.transfer.TransferService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {
  private final TransferService service;

  public TransferController(TransferService service) {
    this.service = service;
  }

  @GetMapping
  public List<TransferResult> all() {
    return service.manager().all();
  }

  @GetMapping("/{transferId}")
  public ResponseEntity<TransferResult> get(@PathVariable String transferId) {
    return service.manager().find(transferId).map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/send")
  public ResponseEntity<Map<String, String>> send(@Valid @RequestBody SendTransferRequest request) {
    try {
      String id = service.queueSend(request.peerInstanceId(), request.sourcePath());
      return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("transferId", id, "status", "PENDING"));
    } catch (IllegalStateException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }
  }

  @PostMapping(path = "/send-upload", consumes = "multipart/form-data")
  public ResponseEntity<Map<String, String>> sendUpload(@RequestParam String peerInstanceId,
      @RequestParam MultipartFile file) {
    try {
      String id = service.queueUpload(peerInstanceId, file);
      return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("transferId", id, "status", "PENDING"));
    } catch (IllegalStateException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }
  }

  @PostMapping("/{transferId}/cancel")
  public ResponseEntity<Map<String, String>> cancel(@PathVariable String transferId) {
    if (service.manager().find(transferId).isEmpty())
      return ResponseEntity.notFound().build();
    if (!service.manager().cancel(transferId))
      return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Transfer cannot be cancelled"));
    return ResponseEntity.ok(Map.of("transferId", transferId, "status", "CANCELLED"));
  }

  public record SendTransferRequest(@NotBlank String peerInstanceId, @NotBlank String sourcePath) {
  }
}
