package com.example.backend;

import java.util.List;

// AI가 답하는 모양. 근거는 메시지 번호로만 받는다.
public record AiAnswer(String summary, List<String> topics, List<Action> actions) {

	public record Action(String title, String priority, int messageNumber) {
	}

}
