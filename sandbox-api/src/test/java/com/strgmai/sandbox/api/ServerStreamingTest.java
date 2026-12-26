package com.strgmai.sandbox.api;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.strgmai.sandbox.api.server.ReadOnlyFilesApi;
import com.strgmai.sandbox.api.server.WorkspaceApi;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A server built from the generated interface reads each upload as a stream. The interface takes an
 * {@link InputStreamResource}, and Spring's server converter hands over the request's own stream, without copying it.
 */
class ServerStreamingTest {

    private static final byte[] WORKSPACE = "stands in for a workspace archive".getBytes(UTF_8);
    private static final MediaType GZIP = MediaType.parseMediaType("application/gzip");

    static Stream<Arguments> uploadOperations() {
        return Stream.of(
                Arguments.of(WorkspaceApi.class, "replaceWorkspace"),
                Arguments.of(WorkspaceApi.class, "writeFile"),
                Arguments.of(ReadOnlyFilesApi.class, "placeReadOnlyFiles")
        );
    }

    @ParameterizedTest
    @MethodSource("uploadOperations")
    void theGeneratedServerTakesEachUploadAsAnInputStreamResource(
            final Class<?> serverApi,
            final String operation
    ) {
        final var operationMethod = Arrays.stream(serverApi.getMethods())
                .filter(method -> method.getName().equals(operation))
                .findFirst()
                .orElseThrow();

        final var bodyTypes = Arrays.stream(operationMethod.getParameters())
                .filter(parameter -> parameter.isAnnotationPresent(RequestBody.class))
                .map(Parameter::getType)
                .toList();

        assertThat(bodyTypes).containsExactly(InputStreamResource.class);
    }

    @Test
    void springsServerConverterHandsTheRequestsOwnStreamOver() throws IOException {
        final var serverConverters = HttpMessageConverters.forServer()
                .registerDefaults()
                .build();
        final var resourceConverter = StreamSupport.stream(serverConverters.spliterator(), false)
                .filter(ResourceHttpMessageConverter.class::isInstance)
                .map(ResourceHttpMessageConverter.class::cast)
                .findFirst()
                .orElseThrow();
        final var requestBody = new ByteArrayInputStream(WORKSPACE);

        final var upload = resourceConverter.read(
                InputStreamResource.class,
                new UploadMessage(requestBody)
        );

        assertThat(upload.getInputStream()).isSameAs(requestBody);
    }

    private record UploadMessage(InputStream requestBody) implements HttpInputMessage {

        @Override
        public InputStream getBody() {
            return requestBody;
        }

        @Override
        public HttpHeaders getHeaders() {
            final var headers = new HttpHeaders();
            headers.setContentType(GZIP);
            return headers;
        }
    }
}
