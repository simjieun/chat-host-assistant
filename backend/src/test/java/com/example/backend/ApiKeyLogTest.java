package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

// 처리하지 못한 예외는 Tomcat이 로그에 남기므로, 앱을 실제로 띄우고 CSV를 올려 확인한다.
// 요청이 새어 나가도 아무 데도 닿지 않게 base-url은 쓰지 않는 포트로 둔다.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "ollama.api-key=dummy가", "ollama.base-url=http://localhost:1" })
@ExtendWith(OutputCaptureExtension.class)
class ApiKeyLogTest {

	@LocalServerPort
	private int port;

	@Test
	void 잘못된_글자가_섞인_키는_로그에_남기지_않고_안내한다(CapturedOutput output) {
		ByteArrayResource file = new ByteArrayResource(
				"Date,User,Message\nd1,민수,계좌요\n".getBytes(StandardCharsets.UTF_8)) {
			@Override
			public String getFilename() {
				return "chat.csv";
			}
		};
		LinkedMultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
		body.add("file", file);

		String response = RestClient.create("http://localhost:" + port).post()
				.uri("/api/analysis")
				.body(body)
				.exchange((request, result) -> result.getStatusCode().value() + " "
						+ new String(result.getBody().readAllBytes(), StandardCharsets.UTF_8));

		assertThat(response).startsWith("502 ").contains("Open WebUI API 키를 확인해 주세요.");
		assertThat(output.getAll()).doesNotContain("dummy");
	}

}
