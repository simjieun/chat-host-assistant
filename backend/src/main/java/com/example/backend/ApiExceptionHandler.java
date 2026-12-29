package com.example.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

// 컨트롤러에서 난 오류를 한곳에서 받아 한국어 안내로 바꾼다.
@RestControllerAdvice
public class ApiExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(InvalidCsvException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleInvalidCsv(InvalidCsvException e) {
		return new ErrorResponse(e.getMessage());
	}

	@ExceptionHandler(OllamaException.class)
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ErrorResponse handleOllamaFailure(OllamaException e) {
		logCause(e.getCause());
		return new ErrorResponse(e.getMessage());
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleMissingFile() {
		return new ErrorResponse("CSV 파일을 선택해 주세요.");
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	@ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
	public ErrorResponse handleTooLargeFile() {
		return new ErrorResponse("파일이 너무 큽니다. 10MB 이하만 올릴 수 있습니다.");
	}

	// 예외 메시지와 응답 본문에는 대화가 섞일 수 있어, 클래스 이름과 상태 코드만 남긴다.
	private void logCause(Throwable cause) {
		String causeName = "없음";
		String rootName = "없음";
		String status = "없음";
		if (cause != null) {
			causeName = cause.getClass().getSimpleName();
			Throwable root = cause;
			while (root.getCause() != null) {
				root = root.getCause();
			}
			rootName = root.getClass().getSimpleName();
		}
		if (cause instanceof RestClientResponseException responseError) {
			status = String.valueOf(responseError.getStatusCode().value());
		}
		log.warn("AI 호출 실패: cause={}, root={}, status={}", causeName, rootName, status);
	}

}
