package com.lantransfer.lan_transfer.transfer;

/** Public STOMP payload; deliberately excludes source and destination filesystem paths. */
public record TransferProgressEvent(String eventType, String transferId, String filename,
        TransferDirection direction, TransferStatus status, long totalBytes, long transferredBytes,
        int progressPercent, String errorMessage) { }
