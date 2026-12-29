package com.example.backend;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class AnalysisController {

	private final AnalysisService analysisService;

	public AnalysisController(AnalysisService analysisService) {
		this.analysisService = analysisService;
	}

	@PostMapping("/api/analysis")
	public AnalysisResult analyze(@RequestParam("file") MultipartFile file) throws IOException {
		try (InputStream input = file.getInputStream()) {
			return analysisService.analyze(input);
		}
	}

}
