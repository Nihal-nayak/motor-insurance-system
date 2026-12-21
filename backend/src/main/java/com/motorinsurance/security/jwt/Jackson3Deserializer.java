package com.motorinsurance.security.jwt;

import io.jsonwebtoken.io.DeserializationException;
import io.jsonwebtoken.io.Deserializer;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.Reader;
import java.util.Map;

/**
 * JJWT Deserializer implementation backed by Spring Boot 4's Jackson 3 (tools.jackson).
 *
 * Deserializes JSON payloads into Map<String, Object> claims without requiring
 * com.fasterxml.jackson.
 */
public class Jackson3Deserializer implements Deserializer<Map<String, ?>> {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public Jackson3Deserializer() {
        this(new ObjectMapper());
    }

    public Jackson3Deserializer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    @Override
    public Map<String, ?> deserialize(byte[] bytes) throws DeserializationException {
        try {
            return objectMapper.readValue(bytes, MAP_TYPE);
        } catch (Exception e) {
            throw new DeserializationException("Unable to deserialize JWT claims from JSON bytes: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, ?> deserialize(Reader reader) throws DeserializationException {
        try {
            return objectMapper.readValue(reader, MAP_TYPE);
        } catch (Exception e) {
            throw new DeserializationException("Unable to deserialize JWT claims from Reader: " + e.getMessage(), e);
        }
    }
}
