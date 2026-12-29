package com.example.backend;

public class InvalidCsvException extends RuntimeException {

	public InvalidCsvException(String message) {
		super(message);
	}

}
