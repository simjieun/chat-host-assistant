package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.http.HttpConnectTimeoutException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestClientTest(value = OllamaClient.class, properties = "ollama.api-key=test-key")
class OllamaClientTest {

	private static final String URL = "http://localhost:3001/ollama/api/chat";
	private static final List<ChatMessage> MESSAGES = List.of(
			new ChatMessage("2026-12-28 14:02:00", "민수", "회비 어디로 보내요?"));
	private static final String ANSWER = """
			{"summary":"회비 문의","topics":["회비"],"actions":[{"title":"계좌 안내","priority":"높음","messageNumber":1}]}""";
	private static final String BROKEN_ANSWER_MESSAGE = "AI 답변을 읽지 못했습니다. 다시 시도해 주세요.";
	private static final String CONNECTION_MESSAGE = "AI에 연결하지 못했습니다. SSH 터널과 Open WebUI가 켜져 있는지 확인해 주세요.";

	@Autowired
	private OllamaClient client;

	@Autowired
	private MockRestServiceServer server;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void 번호를_붙인_메시지를_보낸다() {
		server.expect(requestTo(URL))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "Bearer test-key"))
				.andExpect(jsonPath("$.model").value("gemma3:4b"))
				.andExpect(jsonPath("$.stream").value(false))
				.andExpect(jsonPath("$.options.num_ctx").value(4096))
				.andExpect(jsonPath("$.options.num_predict").value(1024))
				.andExpect(jsonPath("$.format.type").value("object"))
				.andExpect(jsonPath("$.messages[-1].content").value(allOf(
						containsString("[1] 민수: 회비 어디로 보내요?"),
						not(containsString("2026-12-28")))))
				.andRespond(answer(ANSWER));

		client.analyze(MESSAGES);

		server.verify();
	}

	@Test
	void 답변_형식의_속성_순서를_고정한다() {
		server.expect(requestTo(URL))
				.andExpect(request -> {
					JsonNode properties = objectMapper
							.readTree(((MockClientHttpRequest) request).getBodyAsString())
							.at("/format/properties");
					assertThat(properties.propertyNames()).containsExactly("summary", "topics", "actions");
					assertThat(properties.at("/actions/items/properties").propertyNames())
							.containsExactly("title", "priority", "messageNumber");
				})
				.andRespond(answer(ANSWER));

		client.analyze(MESSAGES);

		server.verify();
	}

	@Test
	void 우선순위는_높음_보통_낮음으로만_답하게_한다() {
		server.expect(requestTo(URL))
				.andExpect(jsonPath("$.format.properties.actions.items.properties.priority.enum")
						.value(contains("높음", "보통", "낮음")))
				.andRespond(answer(ANSWER));

		client.analyze(MESSAGES);

		server.verify();
	}

	@Test
	void 답변을_읽는다() {
		server.expect(requestTo(URL)).andRespond(answer(ANSWER));

		assertThat(client.analyze(MESSAGES)).isEqualTo(new AiAnswer(
				"회비 문의", List.of("회비"), List.of(new AiAnswer.Action("계좌 안내", "높음", 1))));
	}

	@Test
	void 깨진_JSON은_실패한다() {
		assertFails(answer("{\"summary\":"), BROKEN_ANSWER_MESSAGE);
	}

	@Test
	void 필드가_빠진_답변은_실패한다() {
		assertFails(answer("{\"topics\":[],\"actions\":[]}"), BROKEN_ANSWER_MESSAGE);
		assertFails(answer("{\"summary\":\"요약\",\"actions\":[]}"), BROKEN_ANSWER_MESSAGE);
		assertFails(answer("{\"summary\":\"요약\",\"topics\":[]}"), BROKEN_ANSWER_MESSAGE);
		assertFails(answer("{\"summary\":\"요약\",\"topics\":[],\"actions\":[null]}"), BROKEN_ANSWER_MESSAGE);
		assertFails(answer("null"), BROKEN_ANSWER_MESSAGE);
		assertFails(withSuccess("{}", MediaType.APPLICATION_JSON), BROKEN_ANSWER_MESSAGE);
	}

	@Test
	void 서버_오류와_연결_실패를_알린다() {
		assertFails(withStatus(HttpStatus.INTERNAL_SERVER_ERROR), CONNECTION_MESSAGE);
		assertFails(withException(new IOException()), CONNECTION_MESSAGE);
		assertFails(withException(new HttpConnectTimeoutException("연결 시간 초과")), CONNECTION_MESSAGE);
	}

	@Test
	void API_키가_틀리면_알린다() {
		assertFails(withStatus(HttpStatus.UNAUTHORIZED), "Open WebUI API 키를 확인해 주세요.");
		assertFails(withStatus(HttpStatus.FORBIDDEN), "Open WebUI API 키를 확인해 주세요.");
	}

	private ResponseCreator answer(String content) {
		String body = objectMapper.writeValueAsString(Map.of("message", Map.of("content", content)));
		return withSuccess(body, MediaType.APPLICATION_JSON);
	}

	private void assertFails(ResponseCreator response, String message) {
		server.reset();
		server.expect(requestTo(URL)).andRespond(response);

		assertThatThrownBy(() -> client.analyze(MESSAGES))
				.isInstanceOf(OllamaException.class)
				.hasMessage(message);
	}

}
