package com.lantransfer.lan_transfer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.lantransfer.lan_transfer.model.BeaconMessage;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class BeaconMessageTests {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void serializesAndDeserializesBeacon() throws Exception {
        BeaconMessage beacon = new BeaconMessage("instance-1", "laptop", 9090, "1.0");
        String json = mapper.writeValueAsString(beacon);

        assertEquals(beacon, mapper.readValue(json, BeaconMessage.class));
    }
}
