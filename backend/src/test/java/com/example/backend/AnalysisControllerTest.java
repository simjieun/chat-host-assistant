package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@WebMvcTest(AnalysisController.class)
@ExtendWith(OutputCaptureExtension.class)
class AnalysisControllerTest {

	private static final MockMultipartFile FILE = new MockMultipartFile("file", "chat.csv", "text/csv", new byte[0]);

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AnalysisService analysisService;

	@Test
	void 분석_결과를_돌려준다() throws Exception {
		ChatMessage evidence = new ChatMessage("2026-12-28 14:02:00", "민수", "회비 어디로 보내요?");
		when(analysisService.analyze(any())).thenReturn(new AnalysisResult(1, 1, evidence.date(), evidence.date(),
				"회비 문의", List.of("회비"), List.of(new AnalysisResult.ActionItem("계좌 안내", "높음", evidence))));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.summary").value("회비 문의"))
				.andExpect(jsonPath("$.actionItems[0].evidence.sender").value("민수"));
	}

	@Test
	void AI_호출이_실패하면_502를_돌려준다() throws Exception {
		when(analysisService.analyze(any())).thenThrow(new OllamaException("이유", null));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.message").value("이유"));
	}

	@Test
	void AI_실패_원인은_클래스_이름과_상태_코드만_로그에_남긴다(CapturedOutput output) throws Exception {
		HttpServerErrorException cause = HttpServerErrorException.create("비밀 예외 메시지",
				HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", HttpHeaders.EMPTY,
				"비밀 응답 본문".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
		when(analysisService.analyze(any())).thenThrow(new OllamaException("이유", cause));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isBadGateway());

		assertThat(output)
				.contains("WARN", "InternalServerError", "status=500")
				.doesNotContain("비밀");
	}

	@Test
	void 잘못된_CSV는_400을_돌려준다() throws Exception {
		when(analysisService.analyze(any())).thenThrow(new InvalidCsvException("이유"));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("이유"));
	}

	@Test
	void 너무_큰_파일은_413을_돌려준다() throws Exception {
		when(analysisService.analyze(any())).thenThrow(new MaxUploadSizeExceededException(10));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.message").value("파일이 너무 큽니다. 10MB 이하만 올릴 수 있습니다."));
	}

	@Test
	void 파일이_없으면_400을_돌려준다() throws Exception {
		mockMvc.perform(multipart("/api/analysis"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("CSV 파일을 선택해 주세요."));
	}

}
