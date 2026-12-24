package com.strgmai.sandbox.api;

import static com.strgmai.sandbox.api.model.SandboxState.READY;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.strgmai.sandbox.api.model.Sandbox;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;

/**
 * A client reads a response that has gained a property in a minor version: the document's evolution rule.
 */
class UnknownPropertyTest {

    private static final String SANDBOX_JSON_FROM_A_LATER_VERSION = """
            {
              "sandbox_id": "01a29e12-0afe-7cbe-9809-a6a3ba6ad3e2",
              "state": "READY",
              "property_added_in_a_later_version": {"any": "value"}
            }
            """;

    @Test
    void springsConverterReadsASandboxWithAPropertyThatItDoesntKnow() throws IOException {
        final var converter = new JacksonJsonHttpMessageConverter();
        final var inputMessage = jsonMessage(SANDBOX_JSON_FROM_A_LATER_VERSION);

        final var sandbox = (Sandbox) converter.read(Sandbox.class, inputMessage);

        assertThat(sandbox.getState()).isEqualTo(READY);
    }

    private static HttpInputMessage jsonMessage(final String body) {
        return new HttpInputMessage() {
            @Override
            public InputStream getBody() {
                return new ByteArrayInputStream(body.getBytes(UTF_8));
            }

            @Override
            public HttpHeaders getHeaders() {
                return new HttpHeaders();
            }
        };
    }
}
