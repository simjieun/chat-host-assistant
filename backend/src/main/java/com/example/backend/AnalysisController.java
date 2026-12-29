package com.example.backend;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class AnalysisController {

	private final ChatCsvParser parser;

	public AnalysisController(ChatCsvParser parser) {
		this.parser = parser;
	}

	@PostMapping("/api/analysis")
	public Map<String, Integer> analyze(@RequestParam("file") MultipartFile file) throws IOException {
		try (InputStream input = file.getInputStream()) {
			return Map.of("messageCount", parser.parse(input).size());
		}
	}

}
