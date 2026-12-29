package com.example.backend;

import java.util.List;

// 화면에 돌려주는 분석 결과. evidence는 근거를 찾지 못하면 null이다.
public record AnalysisResult(int totalMessages, int analyzedMessages, String from, String to,
		String summary, List<String> topics, List<ActionItem> actionItems) {

	public record ActionItem(String title, String priority, ChatMessage evidence) {
	}

}
