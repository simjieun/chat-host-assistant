package com.example.backend;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

// 컨트롤러에서 난 오류를 한곳에서 받아 한국어 안내로 바꾼다.
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(InvalidCsvException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleInvalidCsv(InvalidCsvException e) {
		return new ErrorResponse(e.getMessage());
	}

	@ExceptionHandler(OllamaException.class)
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ErrorResponse handleOllamaFailure(OllamaException e) {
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

}
