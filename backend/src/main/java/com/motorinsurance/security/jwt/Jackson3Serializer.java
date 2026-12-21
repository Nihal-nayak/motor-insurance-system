package com.motorinsurance.security.jwt;

import io.jsonwebtoken.io.SerializationException;
import io.jsonwebtoken.io.Serializer;
import tools.jackson.databind.ObjectMapper;

import java.io.OutputStream;
import java.util.Map;

/**
 * JJWT Serializer implementation backed by Spring Boot 4's Jackson 3 (tools.jackson).
 *
 * This avoids introducing Jackson 2 (com.fasterxml.jackson) dependencies,
 * preventing classpath conflicts with Spring Boot 4.1.1.
 */
public class Jackson3Serializer implements Serializer<Map<String, ?>> {

    private final ObjectMapper objectMapper;

    public Jackson3Serializer() {
        this(new ObjectMapper());
    }

    public Jackson3Serializer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    @Override
    public byte[] serialize(Map<String, ?> map) throws SerializationException {
        try {
            return objectMapper.writeValueAsBytes(map);
        } catch (Exception e) {
            throw new SerializationException("Unable to serialize JWT claims to JSON: " + e.getMessage(), e);
        }
    }

    @Override
    public void serialize(Map<String, ?> map, OutputStream out) throws SerializationException {
        try {
            objectMapper.writeValue(out, map);
        } catch (Exception e) {
            throw new SerializationException("Unable to serialize JWT claims to OutputStream: " + e.getMessage(), e);
        }
    }
}
