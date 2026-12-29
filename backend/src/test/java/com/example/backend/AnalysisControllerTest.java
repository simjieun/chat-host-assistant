package com.example.backend;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@WebMvcTest(AnalysisController.class)
class AnalysisControllerTest {

	private static final MockMultipartFile FILE = new MockMultipartFile("file", "chat.csv", "text/csv", new byte[0]);

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ChatCsvParser parser;

	@Test
	void 메시지_개수를_돌려준다() throws Exception {
		ChatMessage message = new ChatMessage("2026-12-28 14:02:00", "민수", "안녕하세요");
		when(parser.parse(any())).thenReturn(List.of(message, message));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.messageCount").value(2));
	}

	@Test
	void 잘못된_CSV는_400을_돌려준다() throws Exception {
		when(parser.parse(any())).thenThrow(new InvalidCsvException("이유"));

		mockMvc.perform(multipart("/api/analysis").file(FILE))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("이유"));
	}

	@Test
	void 너무_큰_파일은_413을_돌려준다() throws Exception {
		when(parser.parse(any())).thenThrow(new MaxUploadSizeExceededException(10));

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
