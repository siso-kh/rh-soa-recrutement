package tn.essths.rh.candidature.util;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import tn.essths.rh.candidature.service.ApiException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** One shared ObjectMapper. Dates travel as ISO-8601 local date-times, e.g. 2026-12-21T10:30:00. */
public final class Json {

    public static final ObjectMapper MAPPER = build();

    private Json() {
    }

    private static ObjectMapper build() {
        SimpleModule dates = new SimpleModule();
        dates.addSerializer(LocalDateTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers)
                    throws IOException {
                gen.writeString(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(value.truncatedTo(ChronoUnit.SECONDS)));
            }
        });
        dates.addDeserializer(LocalDateTime.class, new JsonDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser parser, DeserializationContext ctxt) throws IOException {
                String text = parser.getValueAsString();
                try {
                    return LocalDateTime.parse(text);
                } catch (DateTimeParseException | NullPointerException e) {
                    return (LocalDateTime) ctxt.handleWeirdStringValue(LocalDateTime.class, text,
                            "format attendu : yyyy-MM-ddTHH:mm:ss");
                }
            }
        });
        return JsonMapper.builder()
                .addModule(dates)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
                .build();
    }

    /** Parses a request body. Any malformed input becomes a 400, never a 500. */
    public static <T> T read(byte[] body, Class<T> type) {
        if (body == null || body.length == 0) {
            throw new ApiException(400, "CORPS_REQUIS", "Le corps de la requête JSON est obligatoire");
        }
        try {
            return MAPPER.readValue(body, type);
        } catch (JsonProcessingException e) {
            throw new ApiException(400, "JSON_INVALIDE", "JSON invalide : " + e.getOriginalMessage());
        } catch (IOException e) {
            throw new ApiException(400, "JSON_INVALIDE", "Corps de requête illisible");
        }
    }

    public static byte[] write(Object value) {
        try {
            return MAPPER.writeValueAsBytes(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Sérialisation JSON impossible", e);
        }
    }
}
