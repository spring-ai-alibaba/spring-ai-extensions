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
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.tool.DefaultToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Options for DashScope SDK chat model.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DashScopeSdkChatOptions implements ToolCallingChatOptions {

	@JsonProperty("model")
	private final @Nullable String model;

	@JsonIgnore
	private final @Nullable Boolean stream;

	@JsonProperty("temperature")
	private final @Nullable Double temperature;

	@JsonProperty("seed")
	private final @Nullable Integer seed;

	@JsonProperty("top_p")
	private final @Nullable Double topP;

	@JsonProperty("top_k")
	private final @Nullable Integer topK;

	@JsonProperty("stop")
	private final @Nullable Object stop;

	@JsonProperty("enable_search")
	private final @Nullable Boolean enableSearch;

	@JsonProperty("max_tokens")
	private final @Nullable Integer maxTokens;

	@JsonProperty("incremental_output")
	private final @Nullable Boolean incrementalOutput;

	@JsonProperty("repetition_penalty")
	private final @Nullable Double repetitionPenalty;

	@JsonProperty("tool_choice")
	private final @Nullable Object toolChoice;

	@JsonIgnore
	private final @Nullable Map<String, String> httpHeaders;

	@JsonIgnore
	private final @Nullable List<ToolCallback> toolCallbacks;

	@JsonIgnore
	private final @Nullable Map<String, Object> toolContext;

	@JsonProperty("extra_body")
	private final @Nullable Map<String, Object> extraBody;

	private final @Nullable DashScopeCacheStrategy cacheStrategy;

	protected DashScopeSdkChatOptions(@Nullable String model, @Nullable Boolean stream, @Nullable Double temperature,
			@Nullable Integer seed, @Nullable Double topP, @Nullable Integer topK, @Nullable Object stop,
			@Nullable Boolean enableSearch, @Nullable Integer maxTokens, @Nullable Boolean incrementalOutput,
			@Nullable Double repetitionPenalty, @Nullable Object toolChoice, @Nullable Map<String, String> httpHeaders,
			@Nullable List<ToolCallback> toolCallbacks, @Nullable Map<String, Object> toolContext,
			@Nullable Map<String, Object> extraBody) {
		this(model, stream, temperature, seed, topP, topK, stop, enableSearch, maxTokens, incrementalOutput,
				repetitionPenalty, toolChoice, httpHeaders, toolCallbacks, toolContext, extraBody, null);
	}

	private DashScopeSdkChatOptions(@Nullable String model, @Nullable Boolean stream, @Nullable Double temperature,
			@Nullable Integer seed, @Nullable Double topP, @Nullable Integer topK, @Nullable Object stop,
			@Nullable Boolean enableSearch, @Nullable Integer maxTokens, @Nullable Boolean incrementalOutput,
			@Nullable Double repetitionPenalty, @Nullable Object toolChoice, @Nullable Map<String, String> httpHeaders,
			@Nullable List<ToolCallback> toolCallbacks, @Nullable Map<String, Object> toolContext,
			@Nullable Map<String, Object> extraBody, @Nullable DashScopeCacheStrategy cacheStrategy) {
		this.model = model;
		this.stream = stream;
		this.temperature = temperature;
		this.seed = seed;
		this.topP = topP;
		this.topK = topK;
		this.stop = stop != null ? copyStop(stop) : null;
		this.enableSearch = enableSearch;
		this.maxTokens = maxTokens;
		this.incrementalOutput = incrementalOutput;
		this.repetitionPenalty = repetitionPenalty;
		this.toolChoice = toolChoice;
		this.httpHeaders = httpHeaders != null ? Map.copyOf(httpHeaders) : null;
		this.toolCallbacks = toolCallbacks != null ? List.copyOf(toolCallbacks) : null;
		this.toolContext = toolContext != null ? Map.copyOf(toolContext) : null;
		this.extraBody = extraBody != null ? Map.copyOf(extraBody) : null;
		this.cacheStrategy = cacheStrategy;
	}

	public @Nullable DashScopeCacheStrategy getCacheStrategy() {
		return this.cacheStrategy;
	}

    @SuppressWarnings("unchecked")
    private static @Nullable Object copyStop(@Nullable Object stop) {
        if (stop instanceof List<?> list) {
            return List.copyOf((List<Object>) list);
        }
        return stop;
    }

	@Override
	public @Nullable String getModel() {
		return this.model;
	}

	public @Nullable Boolean getStream() {
		return this.stream;
	}

	@Override
	public @Nullable Double getTemperature() {
		return this.temperature;
	}

	public @Nullable Integer getSeed() {
		return this.seed;
	}

	@Override
	public @Nullable Double getTopP() {
		return this.topP;
	}

	@Override
	public @Nullable Integer getTopK() {
		return this.topK;
	}

	public @Nullable Object getStop() {
		return this.stop;
	}

	public @Nullable Boolean getEnableSearch() {
		return this.enableSearch;
	}

	@Override
	public @Nullable Integer getMaxTokens() {
		return this.maxTokens;
	}

	public @Nullable Boolean getIncrementalOutput() {
		return this.incrementalOutput;
	}

	public @Nullable Double getRepetitionPenalty() {
		return this.repetitionPenalty;
	}

	public @Nullable Object getToolChoice() {
		return this.toolChoice;
	}

	public @Nullable Map<String, String> getHttpHeaders() {
		return this.httpHeaders;
	}

	@Override
	@JsonIgnore
	public @Nullable List<ToolCallback> getToolCallbacks() {
		return this.toolCallbacks;
	}

	@Override
	public @Nullable Map<String, Object> getToolContext() {
		return this.toolContext;
	}

	public @Nullable Boolean getMultiModel() {
		return this.extraBody != null && this.extraBody.get("multi_model") instanceof Boolean enabled ? enabled : null;
	}

	public @Nullable Map<String, Object> getExtraBody() {
		return this.extraBody;
	}

	@Override
	public @Nullable Double getFrequencyPenalty() {
		return null;
	}

	@Override
	public @Nullable Double getPresencePenalty() {
		return null;
	}

	@Override
	@SuppressWarnings("unchecked")
	public @Nullable List<String> getStopSequences() {
		if (this.stop instanceof List<?> list && list.stream().allMatch(String.class::isInstance)) {
			return (List<String>) list;
		}
		return null;
	}

	public DashScopeSdkChatOptions copy() {
		return mutate().build();
	}

	@Override
	public Builder mutate() {
		return builder()
				.model(this.model)
				.stream(this.stream)
				.temperature(this.temperature)
				.seed(this.seed)
				.topP(this.topP)
				.topK(this.topK)
				.stop(this.stop)
				.enableSearch(this.enableSearch)
				.maxTokens(this.maxTokens)
				.incrementalOutput(this.incrementalOutput)
				.repetitionPenalty(this.repetitionPenalty)
				.toolChoice(this.toolChoice)
				.httpHeaders(this.httpHeaders)
				.toolCallbacks(this.toolCallbacks)
				.toolContext(this.toolContext)
				.cacheStrategy(this.cacheStrategy)
				.extraBody(this.extraBody);
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		DashScopeSdkChatOptions that = (DashScopeSdkChatOptions) o;
		return Objects.equals(this.model, that.model) && Objects.equals(this.stream, that.stream)
				&& Objects.equals(this.temperature, that.temperature) && Objects.equals(this.seed, that.seed)
				&& Objects.equals(this.topP, that.topP) && Objects.equals(this.topK, that.topK)
				&& Objects.equals(this.stop, that.stop) && Objects.equals(this.enableSearch, that.enableSearch)
				&& Objects.equals(this.maxTokens, that.maxTokens)
				&& Objects.equals(this.incrementalOutput, that.incrementalOutput)
				&& Objects.equals(this.repetitionPenalty, that.repetitionPenalty)
				&& Objects.equals(this.toolChoice, that.toolChoice) && Objects.equals(this.httpHeaders, that.httpHeaders)
				&& Objects.equals(this.toolCallbacks, that.toolCallbacks)
				&& Objects.equals(this.toolContext, that.toolContext) && Objects.equals(this.extraBody, that.extraBody)
				&& this.cacheStrategy == that.cacheStrategy;
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.model, this.stream, this.temperature, this.seed, this.topP, this.topK, this.stop,
				this.enableSearch, this.maxTokens, this.incrementalOutput, this.repetitionPenalty, this.toolChoice,
				this.httpHeaders, this.toolCallbacks, this.toolContext, this.extraBody, this.cacheStrategy);
	}

	@Override
	public String toString() {
		return "DashScopeSdkChatOptions{" + "model='" + this.model + '\'' + ", stream=" + this.stream
				+ ", temperature=" + this.temperature + ", seed=" + this.seed + ", topP=" + this.topP + ", topK="
				+ this.topK + ", stop=" + this.stop + ", enableSearch=" + this.enableSearch + ", maxTokens="
				+ this.maxTokens + ", incrementalOutput=" + this.incrementalOutput + ", repetitionPenalty="
				+ this.repetitionPenalty + ", toolChoice=" + this.toolChoice + ", httpHeaders=" + this.httpHeaders
				+ ", extraBody=" + this.extraBody + '}';
	}

	public static class Builder extends AbstractBuilder<Builder> {

	}

	protected abstract static class AbstractBuilder<B extends AbstractBuilder<B>>
			extends DefaultToolCallingChatOptions.Builder<B> {

		protected @Nullable Boolean stream;

		protected @Nullable Integer seed;

		protected @Nullable Object stop;

		protected @Nullable Boolean enableSearch;

		protected @Nullable Boolean incrementalOutput;

		protected @Nullable Double repetitionPenalty;

		protected @Nullable Object toolChoice;

		protected @Nullable Map<String, String> httpHeaders;

		protected @Nullable Map<String, Object> extraBody;

		protected @Nullable DashScopeCacheStrategy cacheStrategy;

		public B cacheStrategy(@Nullable DashScopeCacheStrategy cacheStrategy) {
			this.cacheStrategy = cacheStrategy;
			return self();
		}

		@Override
		public B clone() {
			B copy = super.clone();
			copy.stop = copyStop(this.stop);
            copy.httpHeaders = this.httpHeaders != null ? new HashMap<>(this.httpHeaders) : null;
            copy.extraBody = this.extraBody != null ? new HashMap<>(this.extraBody) : null;
			return copy;
		}

		public B stream(@Nullable Boolean stream) {
			this.stream = stream;
			return self();
		}

		public B seed(@Nullable Integer seed) {
			this.seed = seed;
			return self();
		}

		public B stop(@Nullable Object stop) {
			this.stop = stop;
			return self();
		}

		public B enableSearch(@Nullable Boolean enableSearch) {
            this.enableSearch = enableSearch;
			return self();
		}

		public B maxTokens(@Nullable Integer maxTokens) {
			this.maxTokens = maxTokens;
			return self();
		}

		public B incrementalOutput(@Nullable Boolean incrementalOutput) {
            this.incrementalOutput = incrementalOutput;
			return self();
		}

		public B repetitionPenalty(@Nullable Double repetitionPenalty) {
			this.repetitionPenalty = repetitionPenalty;
			return self();
		}

		public B toolChoice(@Nullable Object toolChoice) {
			this.toolChoice = toolChoice;
			return self();
		}

		public B httpHeaders(@Nullable Map<String, String> httpHeaders) {
			this.httpHeaders = httpHeaders;
			return self();
		}

		public B multiModel(boolean enabled) {
			return parameter("multi_model", enabled);
		}

		public B enableThinking(boolean enabled) {
			return parameter("enable_thinking", enabled);
		}

		public B preserveThinking(boolean enabled) {
			return parameter("preserve_thinking", enabled);
		}

		public B clearThinking(boolean enabled) {
			return parameter("clear_thinking", enabled);
		}

		public B thinkingDisplay(String display) {
			return parameter("thinking_display", display);
		}

		public B thinkingBudget(int budget) {
			return parameter("thinking_budget", budget);
		}

		public B maxCompletionTokens(int limit) {
			return parameter("max_completion_tokens", limit);
		}

		public B reasoningEffort(String effort) {
			return parameter("reasoning_effort", effort);
		}

		public B toolStream(boolean enabled) {
			return parameter("tool_stream", enabled);
		}

		private B parameter(String name, Object value) {
			Map<String, Object> parameters = this.extraBody != null ? new HashMap<>(this.extraBody) : new HashMap<>();
			parameters.put(name, value);
			return extraBody(parameters);
		}

		public B extraBody(@Nullable Map<String, Object> extraBody) {
			this.extraBody = extraBody;
			return self();
		}

		@Override
		public B combineWith(ChatOptions.Builder<?> other) {
			super.combineWith(other);
			if (other instanceof AbstractBuilder<?> that) {
				if (that.cacheStrategy != null) {
					this.cacheStrategy = that.cacheStrategy;
				}
				if (that.stream != null) {
					this.stream = that.stream;
				}
				if (that.seed != null) {
					this.seed = that.seed;
				}
				if (that.stop != null) {
					this.stop = that.stop;
				}
				if (that.enableSearch != null) {
					this.enableSearch = that.enableSearch;
				}
				if (that.incrementalOutput != null) {
					this.incrementalOutput = that.incrementalOutput;
				}
				if (that.repetitionPenalty != null) {
					this.repetitionPenalty = that.repetitionPenalty;
				}
				if (that.toolChoice != null) {
					this.toolChoice = that.toolChoice;
				}
				if (that.httpHeaders != null) {
                    if (this.httpHeaders == null) {
                        this.httpHeaders = new HashMap<>(that.httpHeaders);
                    }
                    else {
                        Map<String, String> merged = new HashMap<>(this.httpHeaders);
                        merged.putAll(that.httpHeaders);
                        this.httpHeaders = merged;
                    }
				}
				if (that.extraBody != null) {
                    if (this.extraBody == null) {
                        this.extraBody = new HashMap<>(that.extraBody);
                    }
                    else {
                        Map<String, Object> merged = new HashMap<>(this.extraBody);
                        merged.putAll(that.extraBody);
                        this.extraBody = merged;
                    }
				}
			}
			return self();
		}

		@SuppressWarnings("unchecked")
		private @Nullable Object effectiveStop() {
			if (this.stopSequences == null) {
				return this.stop;
			}
			if (this.stop instanceof List<?> stopList && stopList.stream().allMatch(String.class::isInstance)) {
				List<String> merged = new ArrayList<>((List<String>) stopList);
				merged.addAll(this.stopSequences);
				return merged;
			}
			return new ArrayList<>(this.stopSequences);
		}

		@Override
		public DashScopeSdkChatOptions build() {
			return new DashScopeSdkChatOptions(this.model, this.stream, this.temperature, this.seed, this.topP,
					this.topK, effectiveStop(), this.enableSearch, this.maxTokens, this.incrementalOutput,
					this.repetitionPenalty, this.toolChoice, this.httpHeaders, this.toolCallbacks, this.toolContext,
					this.extraBody, this.cacheStrategy);
		}

	}

}
