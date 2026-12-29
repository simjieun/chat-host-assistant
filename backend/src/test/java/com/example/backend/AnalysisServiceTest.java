package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class AnalysisServiceTest {

	private final OllamaClient ollamaClient = mock(OllamaClient.class);
	private final AnalysisService service = new AnalysisService(new ChatCsvParser(), ollamaClient, 40);

	@Test
	void 최근_메시지만_분석한다() throws IOException {
		answerWith();

		AnalysisResult result = analyze("""
				d1,민수,첫번째메시지입니
				d2,지영,두번째메시지입니
				d3,현우,세번째메시지입니
				""");

		verify(ollamaClient).analyze(List.of(
				new ChatMessage("d2", "지영", "두번째메시지입니"),
				new ChatMessage("d3", "현우", "세번째메시지입니")));
		assertThat(result).isEqualTo(new AnalysisResult(3, 2, "d2", "d3", "요약", List.of("주제"), List.of()));
	}

	@Test
	void 너무_긴_메시지_하나는_잘라서_보낸다() throws IOException {
		answerWith();

		AnalysisResult result = analyze("""
				d1,민수,짧은말
				d2,지영,일이삼사오육칠팔구십일이삼사오육칠팔구십일이삼사오육칠팔구십
				""");

		verify(ollamaClient).analyze(List.of(new ChatMessage("d2", "지영", "일이삼사오육칠팔구십일이삼사오육칠팔구십일이삼사오육칠팔")));
		assertThat(result.analyzedMessages()).isEqualTo(1);
	}

	@Test
	void 이모지는_반으로_자르지_않는다() throws IOException {
		answerWith();

		analyze("d1,지영,일이삼사오육칠팔구십일이삼사오육칠팔구십일이삼사오육칠😀끝\n");

		verify(ollamaClient).analyze(List.of(new ChatMessage("d1", "지영", "일이삼사오육칠팔구십일이삼사오육칠팔구십일이삼사오육칠")));
	}

	@Test
	void 짧은_메시지가_많으면_줄마다_붙는_글자도_센다() throws IOException {
		answerWith();
		AnalysisService largeService = new AnalysisService(new ChatCsvParser(), ollamaClient, 2000);
		String csv = "Date,User,Message\n" + "d1,가나다,ㅋㅋ\n".repeat(400);

		AnalysisResult result = largeService.analyze(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

		assertThat(result.analyzedMessages()).isEqualTo(133);
	}

	@Test
	void 근거_메시지를_붙인다() throws IOException {
		answerWith(new AiAnswer.Action("계좌 안내", "높음", 1));

		AnalysisResult result = analyze("d1,민수,계좌요\n");

		assertThat(result.actionItems()).containsExactly(
				new AnalysisResult.ActionItem("계좌 안내", "높음", new ChatMessage("d1", "민수", "계좌요")));
	}

	@Test
	void 근거_번호는_AI에_보낸_목록을_기준으로_한다() throws IOException {
		answerWith(new AiAnswer.Action("답장", "높음", 1));

		AnalysisResult result = analyze("""
				d1,민수,첫번째메시지입니
				d2,지영,두번째메시지입니
				d3,현우,세번째메시지입니
				""");

		assertThat(result.actionItems().getFirst().evidence())
				.isEqualTo(new ChatMessage("d2", "지영", "두번째메시지입니"));
	}

	@Test
	void 없는_번호는_근거를_비운다() throws IOException {
		answerWith(new AiAnswer.Action("첫째", "보통", 0), new AiAnswer.Action("둘째", "낮음", 99));

		AnalysisResult result = analyze("d1,민수,계좌요\n");

		assertThat(result.actionItems()).containsExactly(
				new AnalysisResult.ActionItem("첫째", "보통", null),
				new AnalysisResult.ActionItem("둘째", "낮음", null));
	}

	private void answerWith(AiAnswer.Action... actions) {
		when(ollamaClient.analyze(any())).thenReturn(new AiAnswer("요약", List.of("주제"), List.of(actions)));
	}

	private AnalysisResult analyze(String rows) throws IOException {
		String csv = "Date,User,Message\n" + rows;
		return service.analyze(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
	}

}
