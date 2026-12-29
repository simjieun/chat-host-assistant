package com.example.backend;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

@Component
public class ChatCsvParser {

	private static final List<String> ENGLISH_HEADER = List.of("date", "user", "message");
	private static final List<String> KOREAN_HEADER = List.of("날짜", "이름", "메시지");
	private static final int COLUMN_COUNT = 3;

	public List<ChatMessage> parse(InputStream input) throws IOException {
		String csv = decodeUtf8(input);
		List<CSVRecord> records = readRecords(csv);
		if (records.isEmpty()) {
			throw new InvalidCsvException("CSV에 메시지가 없습니다.");
		}
		List<String> header = columnNames(records.get(0));
		checkHeader(header);

		List<ChatMessage> messages = new ArrayList<>();
		for (CSVRecord record : records.subList(1, records.size())) {
			// 내보낸 파일을 이어 붙이면 제목 줄이 중간에 다시 나온다.
			if (columnNames(record).equals(header)) {
				continue;
			}
			if (record.size() != COLUMN_COUNT) {
				throw new InvalidCsvException(lineNumberOf(record, csv) + "번째 줄의 칸 수가 3개가 아닙니다.");
			}
			if (!record.get(2).isBlank()) {
				messages.add(new ChatMessage(record.get(0), record.get(1), record.get(2)));
			}
		}
		if (messages.isEmpty()) {
			throw new InvalidCsvException("CSV에 메시지가 없습니다.");
		}
		return messages;
	}

	// new String(...)은 깨진 글자를 조용히 바꿔 버리므로, 오류를 알려주는 디코더를 쓴다.
	private String decodeUtf8(InputStream input) throws IOException {
		try {
			String text = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(input.readAllBytes()))
					.toString();
			// Excel이 파일 맨 앞에 붙이는 BOM 표시를 지운다.
			return text.startsWith("\uFEFF") ? text.substring(1) : text;
		} catch (MalformedInputException e) {
			throw new InvalidCsvException("파일을 읽을 수 없습니다. CSV를 UTF-8 형식으로 저장해 주세요.");
		}
	}

	private List<CSVRecord> readRecords(String csv) throws IOException {
		try {
			CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(delimiterOf(csv)).get();
			return format.parse(new StringReader(csv)).getRecords();
		} catch (UncheckedIOException e) {
			throw new InvalidCsvException("CSV 형식이 올바르지 않습니다.");
		}
	}

	// getRecordNumber()는 여러 줄짜리 메시지를 하나로 세고 빈 줄은 세지 않아, 앞에 있는 줄을 직접 센다.
	private long lineNumberOf(CSVRecord record, String csv) {
		int start = (int) record.getCharacterPosition();
		while (csv.charAt(start) == '\r' || csv.charAt(start) == '\n') {
			start++;
		}
		return csv.substring(0, start).lines().count() + 1;
	}

	// 첫 줄에 탭이 있으면 탭으로 나뉜 파일로 본다.
	private char delimiterOf(String csv) {
		boolean hasTab = csv.lines().findFirst().orElse("").contains("\t");
		return hasTab ? '\t' : ',';
	}

	private List<String> columnNames(CSVRecord record) {
		return record.stream()
				.map(name -> name.strip().toLowerCase(Locale.ROOT))
				.toList();
	}

	private void checkHeader(List<String> names) {
		if (!names.equals(ENGLISH_HEADER) && !names.equals(KOREAN_HEADER)) {
			throw new InvalidCsvException("CSV 첫 줄은 \"Date,User,Message\" 또는 \"날짜,이름,메시지\"여야 합니다.");
		}
	}

}
