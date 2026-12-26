package com.strgmai.sandbox.api;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strgmai.sandbox.api.client.WorkspaceApi;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * The generated client streams a workspace both ways, through Spring's {@link RestClient}, against a local HTTP
 * server. A download needs the converter that the README tells a client to register: Spring's default client converter
 * refuses to stream an {@link InputStreamResource}. An upload is sent in chunks, without a {@code Content-Length}.
 */
class ClientStreamingTest {

    private static final UUID SANDBOX_ID = UUID.fromString("01a29e11-f3c0-7d2a-8b1e-5c4d3a2b1f00");
    private static final byte[] WORKSPACE = "stands in for a workspace archive".getBytes(UTF_8);
    private static final String REPR_DIGEST =
            "sha-256=:X48E9qOokqqrvdts8nOJRJN3OWDUoyWxBf7kbu9DBPE=:";
    private static final int ANY_FREE_PORT = 0;
    private static final int SYSTEM_DEFAULT_BACKLOG = 0;
    private static final int OK = 200;
    private static final int NO_CONTENT = 204;
    private static final long NO_RESPONSE_BODY = -1;
    private static final int STOP_AT_ONCE = 0;

    private final List<RecordedUpload> recordedUploads = new CopyOnWriteArrayList<>();
    private @Nullable HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), ANY_FREE_PORT),
                SYSTEM_DEFAULT_BACKLOG
        );
        server.createContext("/sandboxes/", this::answer);
        server.start();
    }

    @AfterEach
    void stopServer() {
        startedServer().stop(STOP_AT_ONCE);
    }

    @Test
    void downloadsAWorkspaceAsAStreamWithTheConverterThatTheReadmeRegisters() throws IOException {
        final var workspace = requireNonNull(
                workspaceClient(streamingRestClient()).getWorkspace(SANDBOX_ID).getBody(),
                "a 200 has a body"
        );

        try (var workspaceStream = workspace.getInputStream()) {
            assertThat(workspaceStream.readAllBytes()).isEqualTo(WORKSPACE);
        }
    }

    @Test
    void springsDefaultClientRefusesToStreamADownload() {
        final var defaultClient = workspaceClient(RestClient.builder());

        assertThatThrownBy(() -> defaultClient.getWorkspace(SANDBOX_ID))
                .isInstanceOf(RestClientException.class)
                .hasRootCauseInstanceOf(HttpMessageNotReadableException.class);
    }

    @Test
    void uploadsAWorkspaceInChunksWithoutAContentLength() {
        final var upload = new InputStreamResource(new ByteArrayInputStream(WORKSPACE));

        workspaceClient(streamingRestClient()).replaceWorkspace(SANDBOX_ID, REPR_DIGEST, upload);

        assertThat(recordedUploads).singleElement().satisfies(recordedUpload -> {
            assertThat(recordedUpload.body()).isEqualTo(WORKSPACE);
            assertThat(recordedUpload.contentLength()).isNull();
            assertThat(recordedUpload.transferEncoding()).isEqualToIgnoringCase("chunked");
        });
    }

    /** The client that the README describes: Spring's {@link RestClient}, with a converter that streams. */
    private static RestClient.Builder streamingRestClient() {
        return RestClient.builder()
                .configureMessageConverters(converters -> converters
                        .addCustomConverter(new ResourceHttpMessageConverter(true)));
    }

    private WorkspaceApi workspaceClient(final RestClient.Builder restClientBuilder) {
        final var port = startedServer().getAddress().getPort();
        final var restClient = restClientBuilder
                .baseUrl("http://127.0.0.1:%s".formatted(port))
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(WorkspaceApi.class);
    }

    private HttpServer startedServer() {
        return requireNonNull(server, "the server starts before each test");
    }

    private void answer(final HttpExchange httpExchange) throws IOException {
        try (httpExchange) {
            if ("GET".equals(httpExchange.getRequestMethod())) {
                httpExchange.getResponseHeaders().set("Content-Type", "application/gzip");
                httpExchange.sendResponseHeaders(OK, WORKSPACE.length);
                httpExchange.getResponseBody().write(WORKSPACE);
                return;
            }
            final var requestHeaders = httpExchange.getRequestHeaders();
            recordedUploads.add(new RecordedUpload(
                    httpExchange.getRequestBody().readAllBytes(),
                    requestHeaders.getFirst("Content-Length"),
                    requestHeaders.getFirst("Transfer-Encoding")
            ));
            httpExchange.sendResponseHeaders(NO_CONTENT, NO_RESPONSE_BODY);
        }
    }

    private record RecordedUpload(
            byte[] body,
            @Nullable String contentLength,
            @Nullable String transferEncoding
    ) {
    }
}
