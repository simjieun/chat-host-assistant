package com.example.backend;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AnalysisService {

	// AI에 보낼 때 줄마다 붙는 "[번호] ", ": ", 줄바꿈도 분량이라 함께 센다.
	private static final int LINE_OVERHEAD = 10;

	private final ChatCsvParser parser;
	private final OllamaClient ollamaClient;
	private final int maxChars;

	public AnalysisService(ChatCsvParser parser, OllamaClient ollamaClient,
			@Value("${ollama.max-chars}") int maxChars) {
		this.parser = parser;
		this.ollamaClient = ollamaClient;
		this.maxChars = maxChars;
	}

	public AnalysisResult analyze(InputStream csv) throws IOException {
		List<ChatMessage> messages = parser.parse(csv);
		List<ChatMessage> recent = selectRecent(messages);
		AiAnswer answer = ollamaClient.analyze(recent);

		List<AnalysisResult.ActionItem> actionItems = answer.actions().stream()
				.map(action -> new AnalysisResult.ActionItem(
						action.title(), action.priority(), findEvidence(recent, action.messageNumber())))
				.toList();
		return new AnalysisResult(messages.size(), recent.size(),
				recent.getFirst().date(), recent.getLast().date(),
				answer.summary(), answer.topics(), actionItems);
	}

	// 파일은 오래된 순서라고 보고, 뒤에서부터 maxChars까지만 고른다.
	private List<ChatMessage> selectRecent(List<ChatMessage> messages) {
		int start = messages.size();
		int totalChars = 0;
		while (start > 0 && totalChars + length(messages.get(start - 1)) <= maxChars) {
			start--;
			totalChars += length(messages.get(start));
		}
		if (start == messages.size()) {
			return List.of(cut(messages.getLast()));
		}
		return messages.subList(start, messages.size());
	}

	private int length(ChatMessage message) {
		return message.sender().length() + message.text().length() + LINE_OVERHEAD;
	}

	private ChatMessage cut(ChatMessage message) {
		int end = Math.max(0, maxChars - message.sender().length() - LINE_OVERHEAD);
		// 이모지는 두 칸짜리라 가운데를 자르면 글자가 깨진다.
		if (end > 0 && Character.isHighSurrogate(message.text().charAt(end - 1))) {
			end--;
		}
		return new ChatMessage(message.date(), message.sender(), message.text().substring(0, end));
	}

	// AI가 없는 번호를 답하면 근거를 비운다.
	private ChatMessage findEvidence(List<ChatMessage> sent, int messageNumber) {
		if (messageNumber < 1 || messageNumber > sent.size()) {
			return null;
		}
		return sent.get(messageNumber - 1);
	}

}
