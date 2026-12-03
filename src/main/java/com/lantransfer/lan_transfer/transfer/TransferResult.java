package com.lantransfer.lan_transfer.transfer;

public record TransferResult(String transferId, String filename, long fileSize, String checksum,
        TransferDirection direction, TransferStatus status, long transferredBytes,
        long startedAt, Long completedAt, String errorMessage) { }
