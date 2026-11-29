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

package com.alibaba.cloud.ai.dashscope.sdk.chat;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeCacheStrategy;
import com.alibaba.dashscope.aigc.generation.GenerationOutput;
import com.alibaba.dashscope.aigc.generation.GenerationParam;
import com.alibaba.dashscope.aigc.generation.GenerationResult;
import com.alibaba.dashscope.aigc.generation.GenerationUsage;
import com.alibaba.dashscope.common.Message;
import com.alibaba.dashscope.tools.ToolCallFunction;
import com.sun.net.httpserver.HttpServer;
import io.reactivex.Flowable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.StreamingParts;
import org.springframework.ai.chat.messages.part.ToolCallPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.chat.messages.part.UnknownPart;
import org.springframework.ai.chat.messages.part.TextPart;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.lang.reflect.Constructor;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DashScopeSdkChatModelTests {

	private static final String TEST_MODEL = "qwen-plus";

	private static final String TEST_REQUEST_ID = "test-request-id";

	private FakeGenerationClient generationClient;

	private DashScopeSdkChatModel chatModel;

	@BeforeEach
	void setUp() {
		this.generationClient = new FakeGenerationClient();
		DashScopeSdkChatOptions defaultOptions = DashScopeSdkChatOptions.builder().model(TEST_MODEL).build();
		this.chatModel = DashScopeSdkChatModel.builder()
			.generationClient(this.generationClient)
			.defaultOptions(defaultOptions)
			.apiKey("test-key")
			.workspaceId("workspace-id")
			.connectionHeaders(Map.of("x-test", "v"))
			.build();
	}

	@Test
	void testBasicChatCompletion() {
		this.generationClient.callResult = createResult("Hello from SDK", "stop", false);

		ChatResponse response = this.chatModel.call(new Prompt(List.of(new UserMessage("Hello"))));

		assertThat(response).isNotNull();
		assertThat(response.getResult().getOutput().getText()).isEqualTo("Hello from SDK");
		assertThat(response.getMetadata().getId()).isEqualTo(TEST_REQUEST_ID);
		assertThat(this.generationClient.lastCallParam).isNotNull();
		assertThat(this.generationClient.lastCallParam.getModel()).isEqualTo(TEST_MODEL);
	}

	@Test
	void testStreamChatCompletion() {
		GenerationResult chunk1 = createResult("I am ", null, false);
		GenerationResult chunk2 = createResult("streaming", "stop", false);
		chunk2.setUsage(GenerationUsage.builder().inputTokens(2304).outputTokens(128)
			.promptTokensDetails(GenerationUsage.PromptTokensDetails.builder()
				.cachedTokens(1024).cacheCreationInputTokens(1024).build()).build());
		this.generationClient.streamResult = Flowable.just(chunk1, chunk2);

		Flux<ChatResponse> responses = this.chatModel.stream(new Prompt(List.of(new UserMessage("Hi"))));

		StepVerifier.create(responses)
			.assertNext(response -> assertThat(response.getResult().getOutput().getText()).isEqualTo("I am "))
			.assertNext(response -> {
				assertThat(response.getResult().getOutput().getText()).isEqualTo("streaming");
				var usage = response.getMetadata().getUsage();
				assertThat(usage.getPromptTokens()).isEqualTo(2304);
				assertThat(usage.getCacheReadInputTokens()).isEqualTo(1024L);
				assertThat(usage.getCacheWriteInputTokens()).isEqualTo(1024L);
			})
			.verifyComplete();
	}

	@Test
	void streamsArgumentDeltasAndCompletesTheToolCallOnce() {
		var first = createResult("", null, true);
		var lastDelta = createResult("", null, true);
		var finish = createResult("", "tool_calls", false);
		var firstMessage = first.getOutput().getChoices().get(0).getMessage();
		var nextMessage = lastDelta.getOutput().getChoices().get(0).getMessage();
		var firstTool = (ToolCallFunction) firstMessage.getToolCalls().get(0);
		var nextTool = (ToolCallFunction) nextMessage.getToolCalls().get(0);
		firstTool.setIndex(0);
		nextTool.setIndex(0);
		nextTool.setId(null);
		nextTool.getFunction().setName(null);
		firstTool.getFunction().setArguments("{\"city\":");
		nextTool.getFunction().setArguments("\"Hangzhou\"}");
		firstMessage.setReasoningContent("look");
		nextMessage.setReasoningContent(" up");
		this.generationClient.streamResult = Flowable.just(first, lastDelta, finish);
		var aggregated = new AtomicReference<ChatResponse>();

		StepVerifier.create(new MessageAggregator().aggregate(this.chatModel.stream(new Prompt("Hi")), aggregated::set))
			.assertNext(response -> {
				var output = response.getResult().getOutput();
				assertThat(output.getToolCalls()).isEmpty();
				assertThat(output.getParts()).anyMatch(part -> part instanceof ToolCallPart
						&& StreamingParts.isPartial(part) && StreamingParts.partIndex(part) == 2);
			})
			.assertNext(response -> assertThat(response.hasToolCalls()).isFalse())
			.assertNext(response -> assertThat(response.getResult().getOutput().getToolCalls())
				.containsExactly(new AssistantMessage.ToolCall("tool-call-id-1", "function", "get_weather",
						"{\"city\":\"Hangzhou\"}")))
			.verifyComplete();
		assertThat(aggregated.get().getResult().getOutput().getToolCalls()).hasSize(1);
		assertThat(aggregated.get().getResult().getOutput().getReasoning())
			.containsExactly(ReasoningPart.of("look up"));
	}

	@Test
	void replaysReasoningFromThePreviousSdkReply() {
		var result = createResult("first", "stop", false);
		result.getOutput().getChoices().get(0).getMessage().setReasoningContent("prior reasoning");
		this.generationClient.callResult = result;
		UserMessage first = new UserMessage("first");
		var previous = this.chatModel.call(new Prompt(first)).getResult().getOutput();

		this.generationClient.callResult = createResult("second", "stop", false);
		this.chatModel.call(new Prompt(List.of(first, previous, new UserMessage("follow up"))));

		assertThat(this.generationClient.lastCallParam.getMessages().get(1).getReasoningContent())
			.isEqualTo("prior reasoning");
	}

	@Test
	void streamRequestDefaultsIncrementalOutputWhenUnset() {
		GenerationResult chunk = createResult("streaming", "stop", false);
		this.generationClient.streamResult = Flowable.just(chunk);

		StepVerifier.create(this.chatModel.stream(new Prompt(List.of(new UserMessage("Hi")))))
			.assertNext(response -> assertThat(response.getResult().getOutput().getText()).isEqualTo("streaming"))
			.verifyComplete();

		assertThat(this.generationClient.lastStreamParam.getIncrementalOutput()).isTrue();
	}

	@Test
	void callUsesRuntimeOptionsAsReplacement() {
		DashScopeSdkChatOptions defaultOptions = DashScopeSdkChatOptions.builder()
			.model(TEST_MODEL)
			.enableSearch(true)
			.incrementalOutput(false)
			.build();
		DashScopeSdkChatModel model = DashScopeSdkChatModel.builder()
			.generationClient(this.generationClient)
			.defaultOptions(defaultOptions)
			.build();
		this.generationClient.callResult = createResult("Hello from SDK", "stop", false);

		model.call(new Prompt(List.of(new UserMessage("Hello")),
				DashScopeSdkChatOptions.builder().model("runtime-model").temperature(0.7).build()));

		GenerationParam request = this.generationClient.lastCallParam;
		assertThat(request.getModel()).isEqualTo("runtime-model");
		assertThat(request.getTemperature()).isEqualTo(0.7f);
	}

	@Test
	void testToolCallMapping() {
		this.generationClient.callResult = createResult("", "tool_calls", true);

		ChatResponse response = this.chatModel.call(new Prompt(List.of(new UserMessage("call tool"))));

		assertThat(response.getResult().getOutput().getToolCalls()).hasSize(1);
		assertThat(response.getResult().getOutput().getToolCalls().get(0).name()).isEqualTo("get_weather");
	}

	@Test
	void testToolCallResponseIsReturnedWithoutExecutingToolCalls() {
		ToolCallingManager toolCallingManager = mock(ToolCallingManager.class);
		when(toolCallingManager.resolveToolDefinitions(any())).thenReturn(List.of(DefaultToolDefinition.builder()
			.name("get_weather")
			.description("Get weather information")
			.inputSchema("{\"type\":\"object\",\"properties\":{}}")
			.build()));
		DashScopeSdkChatModel toolChatModel = DashScopeSdkChatModel.builder()
			.generationClient(this.generationClient)
			.defaultOptions(DashScopeSdkChatOptions.builder().model(TEST_MODEL).build())
			.toolCallingManager(toolCallingManager)
			.build();
		this.generationClient.callResult = createResult("", "tool_calls", true);

		ChatResponse response = toolChatModel.call(new Prompt(List.of(new UserMessage("call tool"))));

		assertThat(response.hasToolCalls()).isTrue();
		assertThat(response.getResult().getOutput().getToolCalls()).hasSize(1);
		assertThat(response.getResult().getOutput().getToolCalls().get(0).name()).isEqualTo("get_weather");
		assertThat(this.generationClient.callCount).isEqualTo(1);
		assertThat(this.generationClient.lastCallParam.getTools()).hasSize(1);
		verify(toolCallingManager).resolveToolDefinitions(any());
		verify(toolCallingManager, never()).executeToolCalls(any(), any());
	}

	@Test
	void testCreateRequestContainsExtraBody() {
		DashScopeSdkChatOptions runtimeOptions = DashScopeSdkChatOptions.builder()
			.model(TEST_MODEL)
			.extraBody(Map.of("custom_field", "custom_value"))
			.build();

		Prompt requestPrompt = new Prompt(List.of(new UserMessage("Hello")), runtimeOptions);
		GenerationParam generationParam = this.chatModel.createRequest(requestPrompt, false);

		assertThat(generationParam.getParameters()).containsEntry("custom_field", "custom_value");
	}

	@Test
	void testCreateRequestContainsHeadersAndExtraBody() {
		DashScopeSdkChatOptions runtimeOptions = DashScopeSdkChatOptions.builder()
			.model(TEST_MODEL)
			.httpHeaders(Map.of("x-runtime", "r", "x-override", "runtime"))
			.extraBody(Map.of("runtimeKey", "runtimeValue", "overridden", "from-runtime"))
			.build();

		GenerationParam generationParam = this.chatModel
			.createRequest(new Prompt(List.of(new UserMessage("Hello")), runtimeOptions),
					false);

		assertThat(generationParam.getHeaders()).containsEntry("x-test", "v")
			.containsEntry("x-runtime", "r")
			.containsEntry("x-override", "runtime");
		assertThat(generationParam.getParameters())
			.containsEntry("runtimeKey", "runtimeValue")
			.containsEntry("overridden", "from-runtime");
	}

	@Test
	void testStopMappingForNumbers() {
		DashScopeSdkChatOptions numericStopOptions = DashScopeSdkChatOptions.builder()
			.model(TEST_MODEL)
			.stop(List.of(10, 20))
			.build();

		GenerationParam numericStopRequest = this.chatModel.createRequest(
                new Prompt(List.of(new UserMessage("Hello")), numericStopOptions),
				false);

		assertThat(numericStopRequest.getStopTokens()).contains(List.of(10, 20));
	}

	@Test
	void testGenericStopSequencesMapToSdkRequestStopStrings() {
		DashScopeSdkChatOptions runtimeOptions = DashScopeSdkChatOptions.builder()
			.model(TEST_MODEL)
			.combineWith(ChatOptions.builder().stopSequences(List.of("END", "STOP")))
			.build();
		GenerationParam generationParam = this.chatModel.createRequest(new Prompt(List.of(new UserMessage("Hello")),
				runtimeOptions), false);

		assertThat(generationParam.getStopStrings()).containsExactly("END", "STOP");
	}

	@Test
	void testToolResponseMessageIsMappedToSdkToolRole() {
		ToolResponseMessage toolResponseMessage = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("call-1", "get_weather", "{\"city\":\"HZ\"}")))
			.metadata(Map.of())
			.build();

		GenerationParam request = this.chatModel.createRequest(
                new Prompt(List.of(toolResponseMessage), DashScopeSdkChatOptions.builder().model(TEST_MODEL).build()),
				false);

		assertThat(request.getMessages()).hasSize(1);
		assertThat(request.getMessages().get(0).getRole()).isEqualTo("tool");
		assertThat(request.getMessages().get(0).getName()).isEqualTo("get_weather");
		assertThat(request.getMessages().get(0).getToolCallId()).isEqualTo("call-1");
		assertThat(request.getMessages().get(0).getContent()).isEqualTo("{\"city\":\"HZ\"}");
	}

	@Test
	void preservesToolErrorStatusInSdkMessage() {
		var result = new ToolResultPart("call-1", "lookup", List.of(TextPart.of("failed")), true, null, Map.of());
		var tool = ToolResponseMessage.builder().results(List.of(result)).build();
		var request = this.chatModel.createRequest(
				new Prompt(List.of(tool), DashScopeSdkChatOptions.builder().model(TEST_MODEL).build()), false);

		assertThat(request.getMessages()).singleElement().satisfies(message -> {
			assertThat(message.getToolCallId()).isEqualTo("call-1");
			assertThat(JsonMapper.shared().readTree(message.getContent()))
				.isEqualTo(JsonMapper.shared().valueToTree(Map.of("content", "failed", "is_error", true)));
		});
	}

	@Test
	void writesCacheControlIntoTheSdkTextRequest() {
		var options = DashScopeSdkChatOptions.builder().model(TEST_MODEL)
			.cacheStrategy(DashScopeCacheStrategy.SYSTEM_ONLY).build().copy();
		var request = this.chatModel.createRequest(
				new Prompt(List.of(new SystemMessage("Stable context"), new UserMessage("Question")), options), true);
		var body = JsonMapper.shared().readTree(request.getInput().toString());
		assertThat(body.at("/messages/0/content/0/cache_control/type").asText()).isEqualTo("ephemeral");
		assertThat(body.at("/messages/1/content").asText()).isEqualTo("Question");
	}

	@Test
	void roundTripsMultimodalSdkContentOverHttp() throws Exception {
		String blocks = """
				[{"text":"before "},{"image":"https://example.test/image.png"},
				 {"type":"vendor_block","value":1},{"text":"after"}]
				""";
		byte[] response = """
				{"request_id":"test-request-id","output":{"choices":[{"finish_reason":"stop",
				 "message":{"role":"assistant","content":%s}}]}}
				""".formatted(blocks).getBytes(StandardCharsets.UTF_8);
		var recorded = new AtomicReference<String>();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			try (exchange) {
				recorded.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, response.length);
				exchange.getResponseBody().write(response);
			}
		});
		server.start();
		try {
			var options = DashScopeSdkChatOptions.builder().model("qwen4-max").build();
			var model = DashScopeSdkChatModel.builder().apiKey("test-key")
				.baseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1").defaultOptions(options).build();
			var output = model.call(new Prompt("hello", options)).getResult().getOutput();

			assertThat(output.getParts()).anyMatch(MediaPart.class::isInstance).anyMatch(UnknownPart.class::isInstance);
			assertThat(output.getText()).isEqualTo("before after");

			model.call(new Prompt(List.of(output, new UserMessage("Continue")), options));
			var content = JsonMapper.shared().readTree(recorded.get()).at("/input/messages/0/content");
			assertThat(content).isEqualTo(JsonMapper.shared().readTree(blocks));

			var cached = options.mutate().cacheStrategy(DashScopeCacheStrategy.CONVERSATION_HISTORY).build();
			model.call(new Prompt(List.of(output, new UserMessage("Continue")), cached));
			var cachedContent = JsonMapper.shared().readTree(recorded.get()).at("/input/messages/0/content");
			assertThat(cachedContent.get(1)).isEqualTo(content.get(1));
			assertThat(cachedContent.at("/3/cache_control/type").asText()).isEqualTo("ephemeral");
		}
		finally {
			server.stop(0);
		}
	}

	@Test
	void testCallWrapsClientException() {
		this.generationClient.throwOnCall = new RuntimeException("call failed");

		assertThatThrownBy(() -> this.chatModel.call(new Prompt(List.of(new UserMessage("Hello")))))
			.isInstanceOf(com.alibaba.cloud.ai.dashscope.sdk.common.DashScopeSdkException.class)
			.hasMessageContaining("Failed to call DashScope SDK generation API")
			.hasCause(this.generationClient.throwOnCall);
	}

	@Test
	void testStreamWrapsClientException() {
		this.generationClient.throwOnStream = new RuntimeException("stream failed");

		StepVerifier.create(this.chatModel.stream(new Prompt(List.of(new UserMessage("Hi")))))
			.expectErrorSatisfies(error -> {
				assertThat(error)
					.isInstanceOf(com.alibaba.cloud.ai.dashscope.sdk.common.DashScopeSdkException.class)
					.hasMessageContaining("Failed to stream DashScope SDK generation API")
					.hasCause(this.generationClient.throwOnStream);
			})
			.verify();
	}

	@Test
	void testTextOnlyOutputWithoutChoices() {
		GenerationResult result = instantiateGenerationResult();
		GenerationOutput output = new GenerationOutput();
		output.setText("text-only");
		output.setFinishReason("stop");
		result.setRequestId(TEST_REQUEST_ID);
		result.setOutput(output);
		result.setUsage(GenerationUsage.builder().inputTokens(1).outputTokens(1).build());
		this.generationClient.callResult = result;

		ChatResponse response = this.chatModel.call(new Prompt(List.of(new UserMessage("Hello"))));

		assertThat(response.getResults()).hasSize(1);
		assertThat(response.getResult().getOutput().getText()).isEqualTo("text-only");
	}

	@Test
	void testNullResultReturnsEmptyGenerations() {
		this.generationClient.callResult = null;

		ChatResponse response = this.chatModel.call(new Prompt(List.of(new UserMessage("Hello"))));

		assertThat(response.getResults()).isEmpty();
	}

	private GenerationResult createResult(String content, String finishReason, boolean withToolCall) {
		GenerationOutput output = new GenerationOutput();
		GenerationOutput.Choice choice = output.new Choice();
		choice.setFinishReason(finishReason);
		choice.setIndex(0);

		Message message = Message.builder().role("assistant").content(content).build();
		if (withToolCall) {
			ToolCallFunction toolCallFunction = new ToolCallFunction();
			toolCallFunction.setId("tool-call-id-1");
			toolCallFunction.setType("function");
			ToolCallFunction.CallFunction function = toolCallFunction.new CallFunction();
			function.setName("get_weather");
			function.setArguments("{\"city\":\"Hangzhou\"}");
			toolCallFunction.setFunction(function);
			message.setToolCalls(List.of(toolCallFunction));
		}

		choice.setMessage(message);
		output.setChoices(List.of(choice));
		output.setText(content);
		output.setFinishReason(finishReason);

		GenerationUsage usage = GenerationUsage.builder().inputTokens(10).outputTokens(5).totalTokens(15).build();

		GenerationResult result = instantiateGenerationResult();
		result.setRequestId(TEST_REQUEST_ID);
		result.setOutput(output);
		result.setUsage(usage);
		return result;
	}

	private GenerationResult instantiateGenerationResult() {
		try {
			Constructor<GenerationResult> constructor = GenerationResult.class.getDeclaredConstructor();
			constructor.setAccessible(true);
			return constructor.newInstance();
		}
		catch (Exception ex) {
			throw new RuntimeException(ex);
		}
	}

	private static final class FakeGenerationClient implements DashScopeSdkGenerationClient {

		private GenerationResult callResult;

		private Flowable<GenerationResult> streamResult;

		private GenerationParam lastCallParam;

		private GenerationParam lastStreamParam;

		private int callCount;

		private RuntimeException throwOnCall;

		private RuntimeException throwOnStream;

		@Override
		public GenerationResult call(GenerationParam generationParam) {
			if (this.throwOnCall != null) {
				throw this.throwOnCall;
			}
			this.callCount++;
			this.lastCallParam = generationParam;
			return this.callResult;
		}

		@Override
		public Flowable<GenerationResult> stream(GenerationParam generationParam) {
			if (this.throwOnStream != null) {
				throw this.throwOnStream;
			}
			this.lastStreamParam = generationParam;
			return this.streamResult;
		}

	}

}
