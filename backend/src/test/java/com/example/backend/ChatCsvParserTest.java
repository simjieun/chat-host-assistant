package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class ChatCsvParserTest {

	private static final ChatMessage QUESTION = new ChatMessage("2026-12-28 14:02:00", "민수", "회비 어디로 보내요?");

	private final ChatCsvParser parser = new ChatCsvParser();

	@Test
	void 메시지를_읽는다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	@Test
	void 한국어_제목_줄을_읽는다() throws IOException {
		assertThat(parse("날짜,이름,메시지\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	@Test
	void 메시지_안의_쉼표와_줄바꿈을_읽는다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:02:00,민수,\"토요일, 7시\n강남역\"\n"))
				.extracting(ChatMessage::text)
				.containsExactly("토요일, 7시\n강남역");
	}

	@Test
	void BOM이_붙은_UTF8을_읽는다() throws IOException {
		assertThat(parse("\uFEFFDate,User,Message\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	@Test
	void 빈_메시지는_건너뛴다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:01:00,영희,\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	@Test
	void 공백만_있는_메시지는_건너뛴다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:01:00,영희,\"  \n \"\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	@Test
	void 모르는_제목_줄은_거절한다() {
		assertRejected("a,b,c\n1,2,3\n", "CSV 첫 줄은 \"Date,User,Message\" 또는 \"날짜,이름,메시지\"여야 합니다.");
	}

	@Test
	void 칸_수가_틀리면_거절한다() {
		assertRejected("Date,User,Message\n2026-12-28 14:02:00,민수\n", "2번째 줄의 칸 수가 3개가 아닙니다.");
	}

	@Test
	void 칸_수가_틀린_줄은_파일의_실제_줄_번호로_알린다() {
		assertRejected("Date,User,Message\nd1,민수,\"첫 줄😀\n둘째 줄\n셋째 줄\"\nd2,지영\n", "5번째 줄의 칸 수가 3개가 아닙니다.");
		assertRejected("Date,User,Message\r\nd1,민수,안녕\r\n\r\nd2,지영\r\n", "4번째 줄의 칸 수가 3개가 아닙니다.");
	}

	@Test
	void UTF8이_아니면_거절한다() {
		byte[] ms949 = "날짜,이름,메시지\n2026-12-28 14:02:00,민수,안녕하세요\n".getBytes(Charset.forName("MS949"));

		assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream(ms949)))
				.isInstanceOf(InvalidCsvException.class)
				.hasMessage("파일을 읽을 수 없습니다. CSV를 UTF-8 형식으로 저장해 주세요.");
	}

	@Test
	void 메시지가_없으면_거절한다() {
		assertRejected("", "CSV에 메시지가 없습니다.");
		assertRejected("Date,User,Message\n", "CSV에 메시지가 없습니다.");
	}

	@Test
	void 따옴표가_닫히지_않으면_거절한다() {
		assertRejected("Date,User,Message\n2026-12-28 14:02:00,민수,\"안녕\n", "CSV 형식이 올바르지 않습니다.");
	}

	@Test
	void 탭으로_나뉜_파일을_읽는다() throws IOException {
		assertThat(parse("Date\tUser\tMessage\n2026-12-28 14:02:00\t민수\t토요일, 7시, 강남역\n"))
				.containsExactly(new ChatMessage("2026-12-28 14:02:00", "민수", "토요일, 7시, 강남역"));
	}

	@Test
	void 쉼표로_나뉜_파일은_메시지에_탭이_있어도_쉼표로_나눈다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:02:00,민수,토요일\t7시\n"))
				.containsExactly(new ChatMessage("2026-12-28 14:02:00", "민수", "토요일\t7시"));
	}

	@Test
	void 중간에_반복된_제목_줄은_건너뛴다() throws IOException {
		assertThat(parse("Date,User,Message\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"
				+ "Date,User,Message\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION, QUESTION);
	}

	@Test
	void 제목_줄의_대소문자와_공백은_무시한다() throws IOException {
		assertThat(parse(" date , USER ,message\n2026-12-28 14:02:00,민수,회비 어디로 보내요?\n"))
				.containsExactly(QUESTION);
	}

	private List<ChatMessage> parse(String csv) throws IOException {
		return parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
	}

	private void assertRejected(String csv, String message) {
		assertThatThrownBy(() -> parse(csv))
				.isInstanceOf(InvalidCsvException.class)
				.hasMessage(message);
	}

}
