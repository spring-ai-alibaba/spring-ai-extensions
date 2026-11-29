/*
 * Copyright 2024-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.alibaba.cloud.ai.reader.youtube;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author XiaoYunTao
 * @since 2025/1/18
 */
public class YoutubeDocumentReaderTest {

	@Test
	void readsCaptionsFromTheVideoPage() throws IOException {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/captions", exchange -> {
			byte[] transcript = "<transcript><text>Hello &amp; welcome.</text></transcript>"
				.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "text/xml; charset=UTF-8");
			exchange.sendResponseHeaders(200, transcript.length);
			try (var response = exchange.getResponseBody()) {
				response.write(transcript);
			}
		});
		server.start();
		try {
			String watchUrl = "https://www.youtube.com/watch?v=test-video";
			String page = """
					<html><script>var ytInitialPlayerResponse = {
					  "captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[
					    {"languageCode":"en","baseUrl":"http://127.0.0.1:%d/captions"}
					  ]}},"videoDetails":{}
					};</script></html>
					""".formatted(server.getAddress().getPort());
			WebClient webClient = WebClient.builder().exchangeFunction(request -> {
				assertThat(request.url()).hasToString(watchUrl);
				return Mono.just(ClientResponse.create(HttpStatus.OK).body(page).build());
			}).build();
			var reader = new YoutubeDocumentReader(watchUrl, webClient);

			assertThat(reader.get()).extracting(Document::getText).containsExactly("Language: en\nHello & welcome.\n\n\n");
		}
		finally {
			server.stop(0);
		}
	}

}
