package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.ObjectMapper;

// MockRestServiceServer는 실제 HTTP를 거치지 않으므로, 진짜 서버를 띄워 요청 모양을 확인한다.
@SpringBootTest(properties = "spring.http.clients.read-timeout=1s")
class OllamaHttpTest {

	private static final List<ChatMessage> MESSAGES = List.of(
			new ChatMessage("2026-12-28 14:02:00", "민수", "회비 어디로 보내요?"));
	private static final String ANSWER = """
			{"message":{"content":"{\\"summary\\":\\"요약\\",\\"topics\\":[],\\"actions\\":[]}"}}""";

	private static final HttpServer SERVER = startServer();

	private static int status;
	private static boolean sendsAuthenticateHeader;
	private static long delayMillis;
	private static String upgradeHeader;
	private static String requestBody;

	@Autowired
	private OllamaClient client;

	@Autowired
	private RestClient.Builder builder;

	@Autowired
	private ObjectMapper objectMapper;

	@DynamicPropertySource
	static void ollamaUrl(DynamicPropertyRegistry registry) {
		registry.add("ollama.base-url", () -> "http://localhost:" + SERVER.getAddress().getPort());
	}

	@BeforeEach
	void resetServer() {
		status = 200;
		sendsAuthenticateHeader = false;
		delayMillis = 0;
	}

	@AfterAll
	static void stopServer() {
		SERVER.stop(0);
	}

	@Test
	void HTTP2_업그레이드_없이_본문을_보낸다() {
		assertThat(client.analyze(MESSAGES).summary()).isEqualTo("요약");

		assertThat(upgradeHeader).isNull();
		assertThat(requestBody).contains("회비 어디로 보내요?");
	}

	@Test
	void 인증_실패는_API_키_안내를_한다() {
		status = 401;
		assertFails("Open WebUI API 키를 확인해 주세요.");

		sendsAuthenticateHeader = true;
		assertFails("Open WebUI API 키를 확인해 주세요.");
	}

	@Test
	void 응답_시간_제한이_적용된다() {
		delayMillis = 2000;

		assertFails("AI 답변이 너무 오래 걸려 멈췄습니다. 잠시 후 다시 시도해 주세요.");
	}

	@Test
	void 헤더에_쓸_수_없는_키는_보내지_않고_API_키_안내를_한다() {
		for (String apiKey : List.of("dummy가", "dummy\u001b[A", "dummy\n")) {
			OllamaClient badKeyClient = new OllamaClient(builder, objectMapper,
					"http://localhost:" + SERVER.getAddress().getPort(), apiKey, "model", 4096, 1024);

			assertThatThrownBy(() -> badKeyClient.analyze(MESSAGES))
					.isInstanceOf(OllamaException.class)
					.hasMessage("Open WebUI API 키를 확인해 주세요.")
					.hasNoCause();
		}
	}

	private void assertFails(String message) {
		assertThatThrownBy(() -> client.analyze(MESSAGES))
				.isInstanceOf(OllamaException.class)
				.hasMessage(message);
	}

	private static HttpServer startServer() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/api/chat", OllamaHttpTest::handle);
			server.start();
			return server;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void handle(HttpExchange exchange) throws IOException {
		upgradeHeader = exchange.getRequestHeaders().getFirst("Upgrade");
		requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		try {
			Thread.sleep(delayMillis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (sendsAuthenticateHeader) {
			exchange.getResponseHeaders().add("WWW-Authenticate", "Bearer");
		}
		byte[] body = ANSWER.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, body.length);
		try (OutputStream output = exchange.getResponseBody()) {
			output.write(body);
		}
	}

}
