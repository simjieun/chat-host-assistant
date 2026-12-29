package com.example.backend;

import java.net.http.HttpClient;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HttpClientConfig {

	// 기본값(HTTP/2)은 업그레이드 헤더를 붙이는데, Open WebUI 서버(uvicorn)가 그러면 본문을 받지 못한다.
	@Bean
	public ClientHttpRequestFactoryBuilder<?> clientHttpRequestFactoryBuilder() {
		return ClientHttpRequestFactoryBuilder.jdk()
				.withHttpClientCustomizer(client -> client.version(HttpClient.Version.HTTP_1_1));
	}

}
