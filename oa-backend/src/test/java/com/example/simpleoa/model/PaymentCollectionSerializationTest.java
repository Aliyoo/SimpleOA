package com.example.simpleoa.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class PaymentCollectionSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void contractAndVoidAuditFieldsAreNotSerializedThroughLegacyCollectionApi() {
        PaymentCollection collection = new PaymentCollection();
        collection.setId(1L);
        collection.setProjectContract(new ProjectContract());
        collection.setVoidReason("作废");
        collection.setVoidedBy(new User());

        JsonNode serialized = objectMapper.valueToTree(collection);

        assertFalse(serialized.has("projectContract"));
        assertFalse(serialized.has("voidReason"));
        assertFalse(serialized.has("voidedBy"));
        assertFalse(serialized.has("voidTime"));
    }

    @Test
    void contractAndVoidAuditFieldsCannotBeForgedThroughLegacyCollectionApi() throws Exception {
        String json = "{\"projectContract\":{\"id\":1},\"voidReason\":\"伪造\",\"voidedBy\":{\"id\":1}}";

        PaymentCollection collection = objectMapper.readValue(json, PaymentCollection.class);

        assertNull(collection.getProjectContract());
        assertNull(collection.getVoidReason());
        assertNull(collection.getVoidedBy());
    }
}
